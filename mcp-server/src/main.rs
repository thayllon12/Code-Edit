use serde_json::{json, Value};
use std::env;
use std::fs;
use std::io::{self, BufRead, Write};
use std::path::{Path, PathBuf};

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
    if rel.is_absolute() || rel.components().any(|part| matches!(part,
        std::path::Component::ParentDir |
        std::path::Component::RootDir |
        std::path::Component::Prefix(_))) {
        return Err("Path must stay inside the configured workspace.".into());
    }
    let candidate = root.join(rel);
    if must_exist {
        let resolved = candidate.canonicalize().map_err(|e| e.to_string())?;
        if !resolved.starts_with(root) { return Err("Path escapes the workspace.".into()); }
        Ok(resolved)
    } else {
        let parent = candidate.parent().ok_or("Invalid path")?;
        fs::create_dir_all(parent).map_err(|e| e.to_string())?;
        let resolved_parent = parent.canonicalize().map_err(|e| e.to_string())?;
        if !resolved_parent.starts_with(root) { return Err("Path escapes the workspace.".into()); }
        Ok(candidate)
    }
}

fn list_files(root: &Path, dir: &Path, depth: usize, out: &mut Vec<String>) -> io::Result<()> {
    if depth > 5 || out.len() >= 500 { return Ok(()); }
    for entry in fs::read_dir(dir)? {
        let entry = entry?;
        let name = entry.file_name().to_string_lossy().to_string();
        if name.starts_with('.') || matches!(name.as_str(), "target" | "node_modules" | "build" | ".gradle") { continue; }
        if entry.file_type()?.is_symlink() { continue; }
        let path = entry.path();
        if path.is_dir() {
            list_files(root, &path, depth + 1, out)?;
        } else if let Ok(relative) = path.strip_prefix(root) {
            out.push(relative.to_string_lossy().replace('\\', "/"));
        }
        if out.len() >= 500 { break; }
    }
    Ok(())
}

fn tool_definitions() -> Value {
    json!([
        {
            "name":"project.list_files",
            "description":"List project files in the configured Code Edit workspace. Hidden folders and build outputs are skipped.",
            "inputSchema":{"type":"object","properties":{}}
        },
        {
            "name":"project.read_file",
            "description":"Read a UTF-8 text file from the configured workspace. Paths cannot escape the workspace.",
            "inputSchema":{"type":"object","properties":{"path":{"type":"string","description":"Workspace-relative file path"}},"required":["path"]}
        },
        {
            "name":"project.write_file",
            "description":"Create or replace a UTF-8 text file in the configured workspace. The MCP client should request user approval before invoking this tool.",
            "inputSchema":{"type":"object","properties":{"path":{"type":"string"},"content":{"type":"string"}},"required":["path","content"]}
        },
        {
            "name":"project.search_text",
            "description":"Search for a literal text fragment inside project text files. Returns matching file paths, line numbers and short previews.",
            "inputSchema":{"type":"object","properties":{"query":{"type":"string","minLength":1}},"required":["query"]}
        }
    ])
}

fn tool_call(name: &str, args: &Value) -> Result<String, String> {
    let root = workspace();
    match name {
        "project.list_files" => {
            let mut files = Vec::new();
            list_files(&root, &root, 0, &mut files).map_err(|e| e.to_string())?;
            files.sort();
            Ok(files.join("\n"))
        }
        "project.read_file" => {
            let path = args.get("path").and_then(Value::as_str).ok_or("Missing path")?;
            let full = safe_path(&root, path, true)?;
            let metadata = fs::metadata(&full).map_err(|e| e.to_string())?;
            if metadata.len() > 2 * 1024 * 1024 { return Err("File exceeds the 2 MiB MCP read limit.".into()); }
            fs::read_to_string(full).map_err(|e| e.to_string())
        }
        "project.write_file" => {
            let path = args.get("path").and_then(Value::as_str).ok_or("Missing path")?;
            let content = args.get("content").and_then(Value::as_str).ok_or("Missing content")?;
            if content.len() > 2 * 1024 * 1024 { return Err("File exceeds the 2 MiB MCP write limit.".into()); }
            let full = safe_path(&root, path, false)?;
            fs::write(full, content).map_err(|e| e.to_string())?;
            Ok(format!("Saved {path}"))
        }
        "project.search_text" => {
            let query = args.get("query").and_then(Value::as_str).ok_or("Missing query")?;
            if query.trim().is_empty() { return Err("Search query cannot be empty.".into()); }
            let mut files = Vec::new();
            list_files(&root, &root, 0, &mut files).map_err(|e| e.to_string())?;
            let mut matches = Vec::new();
            for relative in files {
                if matches.len() >= 100 { break; }
                let path = root.join(&relative);
                let Ok(content) = fs::read_to_string(path) else { continue };
                for (index, line) in content.lines().enumerate() {
                    if line.contains(query) {
                        matches.push(format!("{}:{}: {}", relative, index + 1, line.trim().chars().take(240).collect::<String>()));
                        if matches.len() >= 100 { break; }
                    }
                }
            }
            if matches.is_empty() { Ok("No matches found.".into()) } else { Ok(matches.join("\n")) }
        }
        _ => Err(format!("Unknown tool: {name}"))
    }
}

fn response(id: Value, result: Value) -> Value {
    json!({"jsonrpc":"2.0","id":id,"result":result})
}

fn handle(message: Value) -> Option<Value> {
    let method = message.get("method")?.as_str()?;
    let id = message.get("id").cloned();
    match method {
        "notifications/initialized" | "notifications/cancelled" => None,
        "initialize" => Some(response(id.unwrap_or(Value::Null), json!({
            "protocolVersion":"2024-11-05",
            "capabilities":{"tools":{"listChanged":false}},
            "serverInfo":{"name":"code-edit-mcp-dev","version":"0.2.0"}
        }))),
        "ping" => Some(response(id.unwrap_or(Value::Null), json!({}))),
        "tools/list" => Some(response(id.unwrap_or(Value::Null), json!({"tools":tool_definitions()}))),
        "tools/call" => {
            let params = message.get("params").cloned().unwrap_or(Value::Null);
            let name = params.get("name").and_then(Value::as_str).unwrap_or("");
            let args = params.get("arguments").unwrap_or(&Value::Null);
            let result = match tool_call(name, args) {
                Ok(text) => json!({"content":[{"type":"text","text":text}],"isError":false}),
                Err(error) => json!({"content":[{"type":"text","text":error}],"isError":true})
            };
            Some(response(id.unwrap_or(Value::Null), result))
        }
        _ => id.map(|request_id| json!({
            "jsonrpc":"2.0","id":request_id,
            "error":{"code":-32601,"message":format!("Method not found: {method}")}
        }))
    }
}

fn main() {
    let stdin = io::stdin();
    let mut stdout = io::BufWriter::new(io::stdout().lock());
    for line in stdin.lock().lines() {
        let Ok(line) = line else { break };
        if line.trim().is_empty() { continue; }
        let parsed = serde_json::from_str::<Value>(&line);
        let output = match parsed {
            Ok(message) => handle(message),
            Err(error) => Some(json!({"jsonrpc":"2.0","id":Value::Null,"error":{"code":-32700,"message":error.to_string()}}))
        };
        if let Some(value) = output {
            if writeln!(stdout, "{}", value).is_err() { break; }
            if stdout.flush().is_err() { break; }
        }
    }
}
