# Code Edit MCP Server

A stateless, Streamable-HTTP-style MCP endpoint for compatible MCP clients.

## Free random public URL

The helper script uses Cloudflare Quick Tunnels. Cloudflare assigns a random HTTPS hostname ending in `trycloudflare.com`; no account, domain, API key, or paid plan is required.

Requirements:
- Rust stable + Cargo
- `cloudflared`
- `curl`

Start it:

```bash
chmod +x scripts/start-mcp-tunnel.sh
./scripts/start-mcp-tunnel.sh
```

The server prints a randomly generated 256-bit bearer token. Cloudflare prints the random public hostname. The MCP URL is:

```
https://<random-host>.trycloudflare.com/mcp
```

Use the token as an HTTP header:

```
Authorization: Bearer <CODE_EDIT_MCP_TOKEN>
Content-Type: application/json
Accept: application/json, text/event-stream
```

Quick Tunnel hostnames are temporary. They stop working when the tunnel process stops and change when a new tunnel is started. Anyone who knows the URL can reach the edge, but requests without the bearer token are rejected by the MCP server. Keep the token private. Quick Tunnels are intended for development and testing, not guaranteed production uptime.

## MCP tools

- `project.list_files` — list workspace files
- `project.read_file` — read a UTF-8 text file (2 MiB maximum)
- `project.write_file` — create or replace a UTF-8 text file (2 MiB maximum)
- `project.search_text` — search literal text and return line matches

All paths are restricted to `CODE_EDIT_WORKSPACE` (defaults to the repository root). Hidden folders, symlinks and build outputs are skipped by listing/search. The server binds only to `127.0.0.1:8787`; cloudflared provides the outbound public tunnel.

## Example MCP client settings

For an MCP client that supports remote HTTP servers, add the endpoint URL and configure the bearer token as an Authorization header. Exact UI/configuration varies by client. Do not paste the token into public prompts or commit it to source control.

## Run locally without a tunnel

```bash
cargo run --release -p code-edit-mcp
```

The local endpoint is `http://127.0.0.1:8787/mcp`.
