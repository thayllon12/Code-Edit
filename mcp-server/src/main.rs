use axum::{
    extract::State,
    http::{header, HeaderMap, StatusCode},
    response::IntoResponse,
    routing::{get, post},
    Json, Router,
};
use rand::{rngs::OsRng, RngCore};
use serde_json::{json, Value};
use std::{
    env, fs,
    path::{Component, Path, PathBuf},
    sync::Arc,
};
use tokio::net::TcpListener;

#[derive(Clone)]
struct AppState {
    token: Arc<String>,
    root: Arc<PathBuf>,
}

fn workspace() -> PathBuf {
    env::var_os("CODE_EDIT_WORKSPACE")
        .map(PathBuf::from)
        .or_else(|| env::current_dir().ok())
        .unwrap_or_else(|| PathBuf::from("."))
        .canonicalize()
        .unwrap_or_else(|_| PathBuf::from("."))
}

fn safe_path(root: &Path, relative: &str, must_exist: bool) -> Result<PathBuf, String> {
    let rel = Path::new(relative);
    if rel.as_os_str().is_empty()
        || rel.is_absolute()
        || rel.components().any(|part| matches!(
            part,
            Component::ParentDir | Component::RootDir | Component::Prefix(_)
        ))
    {
        return Err("Use a non-empty workspace-relative path without '..'.".into());
    }
    let candidate = root.join(rel);
    if must_exist {
        let resolved = candidate.canonicalize().map_err(|e| e.to_string())?;
        if !resolved.starts_with(root) {
            return Err("Path escapes the configured workspace.".into());
        }
        Ok(resolved)
    } else {
        let parent = candidate.parent().ok_or("Invalid path")?;
        let resolved_parent = parent.canonicalize().map_err(|e| e.to_string())?;
        if !resolved_parent.starts_with(root) {
            return Err("Parent directory escapes the configured workspace.".into());
        }
        if candidate.exists() {
            let resolved = candidate.canonicalize().map_err(|e| e.to_string())?;
            if !resolved.starts_with(root) {
                return Err("Path escapes the configured workspace.".into());
            }
        }
        Ok(candidate)
    }
}

fn list_files(root: &Path, dir: &Path, depth: usize, out: &mut Vec<String>) -> std::io::Result<()> {
    if depth > 6 || out.len() >= 500 {
        return Ok(());
    }
    for entry in fs::read_dir(dir)? {
        let entry = entry?;
        let name = entry.file_name().to_string_lossy().to_string();
        if name.starts_with('.')
            || matches!(name.as_str(), "target" | "node_modules" | "build" | ".gradle")
        {
            continue;
        }
        let kind = entry.file_type()?;
        if kind.is_symlink() {
            continue;
        }
        let path = entry.path();
        if kind.is_dir() {
            list_files(root, &path, depth + 1, out)?;
        } else if let Ok(relative) = path.strip_prefix(root) {
            out.push(relative.to_string_lossy().replace('\\', "/"));
        }
        if out.len() >= 500 {
            break;
        }
    }
    Ok(())
}

fn tools() -> Value {
    json!([
        {
            "name": "project.list_files",
            "description": "List files in the Code Edit workspace. Hidden folders and build outputs are skipped.",
            "inputSchema": { "type": "object", "properties": {} }
        },
        {
            "name": "project.read_file",
            "description": "Read a UTF-8 text file in the Code Edit workspace. Paths cannot escape the workspace; files are limited to 2 MiB.",
            "inputSchema": { "type": "object", "properties": { "path": { "type": "string" } }, "required": ["path"] }
        },
        {
            "name": "project.write_file",
            "description": "Create or replace a UTF-8 text file in the Code Edit workspace. Obtain user approval before writing project files.",
            "inputSchema": { "type": "object", "properties": { "path": { "type": "string" }, "content": { "type": "string" } }, "required": ["path", "content"] }
        },
        {
            "name": "project.search_text",
            "description": "Search literal text in workspace files and return matching paths, line numbers and previews.",
            "inputSchema": { "type": "object", "properties": { "query": { "type": "string", "minLength": 1 } }, "required": ["query"] }
        }
    ])
}

fn call_tool(root: &Path, name: &str, args: &Value) -> Result<String, String> {
    match name {
        "project.list_files" => {
            let mut files = Vec::new();
            list_files(root, root, 0, &mut files).map_err(|e| e.to_string())?;
            files.sort();
            Ok(files.join("\n"))
        }
        "project.read_file" => {
            let path = args.get("path").and_then(Value::as_str).ok_or("Missing path")?;
            let full = safe_path(root, path, true)?;
            let metadata = fs::metadata(&full).map_err(|e| e.to_string())?;
            if metadata.len() > 2 * 1024 * 1024 {
                return Err("File exceeds the 2 MiB read limit.".into());
            }
            fs::read_to_string(full).map_err(|e| e.to_string())
        }
        "project.write_file" => {
            let path = args.get("path").and_then(Value::as_str).ok_or("Missing path")?;
            let content = args.get("content").and_then(Value::as_str).ok_or("Missing content")?;
            if content.len() > 2 * 1024 * 1024 {
                return Err("File exceeds the 2 MiB write limit.".into());
            }
            let full = safe_path(root, path, false)?;
            fs::write(full, content).map_err(|e| e.to_string())?;
            Ok(format!("Saved {path}"))
        }
        "project.search_text" => {
            let query = args.get("query").and_then(Value::as_str).ok_or("Missing query")?;
            if query.trim().is_empty() {
                return Err("Search query cannot be empty.".into());
            }
            let mut files = Vec::new();
            list_files(root, root, 0, &mut files).map_err(|e| e.to_string())?;
            let mut matches = Vec::new();
            for relative in files {
                if matches.len() >= 100 { break; }
                let Ok(content) = fs::read_to_string(root.join(&relative)) else { continue };
                for (line_no, line) in content.lines().enumerate() {
                    if line.contains(query) {
                        let preview = line.trim().chars().take(240).collect::<String>();
                        matches.push(format!("{relative}:{}: {preview}", line_no + 1));
                        if matches.len() >= 100 { break; }
                    }
                }
            }
            if matches.is_empty() { Ok("No matches found.".into()) } else { Ok(matches.join("\n")) }
        }
        _ => Err(format!("Unknown tool: {name}")),
    }
}

fn rpc_error(id: Value, code: i64, message: impl Into<String>) -> Value {
    json!({ "jsonrpc": "2.0", "id": id, "error": { "code": code, "message": message.into() } })
}

async fn health() -> impl IntoResponse {
    Json(json!({ "status": "ok", "service": "Code Edit MCP" }))
}

async fn mcp(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(message): Json<Value>,
) -> impl IntoResponse {
    let supplied = headers
        .get(header::AUTHORIZATION)
        .and_then(|value| value.to_str().ok())
        .and_then(|value| value.strip_prefix("Bearer "));
    if supplied != Some(state.token.as_str()) {
        return (StatusCode::UNAUTHORIZED, Json(json!({
            "jsonrpc": "2.0",
            "id": message.get("id").cloned().unwrap_or(Value::Null),
            "error": { "code": -32001, "message": "Unauthorized: provide the MCP bearer token." }
        }))).into_response();
    }

    let Some(method) = message.get("method").and_then(Value::as_str) else {
        return (StatusCode::BAD_REQUEST, Json(rpc_error(Value::Null, -32600, "Invalid JSON-RPC request"))).into_response();
    };
    let id = message.get("id").cloned();
    if method.starts_with("notifications/") {
        return StatusCode::ACCEPTED.into_response();
    }
    let Some(id) = id else {
        return (StatusCode::BAD_REQUEST, Json(rpc_error(Value::Null, -32600, "Request id is required"))).into_response();
    };

    let result = match method {
        "initialize" => json!({
            "protocolVersion": "2025-03-26",
            "capabilities": { "tools": { "listChanged": false } },
            "serverInfo": { "name": "code-edit-mcp", "version": env!("CARGO_PKG_VERSION") },
            "instructions": "Tools are restricted to the configured Code Edit workspace. Ask the user before modifying files."
        }),
        "ping" => json!({}),
        "tools/list" => json!({ "tools": tools() }),
        "tools/call" => {
            let params = message.get("params").cloned().unwrap_or(Value::Null);
            let name = params.get("name").and_then(Value::as_str).unwrap_or("");
            let empty_arguments = Value::Null;
            let args = params.get("arguments").unwrap_or(&empty_arguments);
            match call_tool(&state.root, name, args) {
                Ok(text) => json!({ "content": [{ "type": "text", "text": text }], "isError": false }),
                Err(error) => json!({ "content": [{ "type": "text", "text": error }], "isError": true })
            }
        }
        _ => return (StatusCode::OK, Json(rpc_error(id, -32601, format!("Method not found: {method}")))).into_response(),
    };
    (StatusCode::OK, Json(json!({ "jsonrpc": "2.0", "id": id, "result": result }))).into_response()
}

#[tokio::main]
async fn main() {
    let mut bytes = [0u8; 32];
    OsRng.fill_bytes(&mut bytes);
    let token = bytes.iter().map(|byte| format!("{byte:02x}")).collect::<String>();
    let root = workspace();
    let state = AppState { token: Arc::new(token.clone()), root: Arc::new(root.clone()) };

    println!("CODE_EDIT_MCP_TOKEN={token}");
    println!("CODE_EDIT_MCP_WORKSPACE={}", root.display());
    println!("MCP endpoint: https://<random>.trycloudflare.com/mcp");
    println!("Keep the bearer token private. Press Ctrl+C to stop.");

    let app = Router::new()
        .route("/health", get(health))
        .route("/mcp", post(mcp))
        .with_state(state);
    let listener = TcpListener::bind("127.0.0.1:8787").await.expect("Could not bind MCP port 8787");
    axum::serve(listener, app).await.expect("MCP server stopped");
}
