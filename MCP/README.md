# Code Edit MCP Dev

A standalone Rust MCP server for local coding workflows. It speaks JSON-RPC over stdio and can be launched by Claude Desktop and other local MCP-compatible clients.

## Build

\`\`\`bash
cargo build --release -p code-edit-mcp
\`\`\`

## Claude Desktop configuration

Set the executable path and the project directory. The server only reads and writes files under \`CODE_EDIT_WORKSPACE\`.

\`\`\`json
{
  "mcpServers": {
    "code-edit-dev": {
      "command": "/absolute/path/to/code-edit-mcp",
      "env": {
        "CODE_EDIT_WORKSPACE": "/absolute/path/to/project"
      }
    }
  }
}
\`\`\`

## Available tools

- \`project.list_files\`: list project files, excluding hidden folders and build outputs.
- \`project.read_file\`: read a UTF-8 file up to 2 MiB.
- \`project.write_file\`: create or replace a UTF-8 file up to 2 MiB.
- \`project.search_text\`: search literal text and return file/line matches.

Paths are constrained to the configured workspace. Symlinks are skipped during listing, and path traversal is rejected. Keep the workspace scoped to the project you intend the AI to access. The MCP client should ask for confirmation before writing files.

## GPT / remote MCP

This build uses local stdio transport, which is suitable for local desktop clients. A cloud-hosted GPT connection requires a separately deployed HTTPS Streamable HTTP endpoint or authenticated relay. The Android app does not expose its API keys or local files to the network.
