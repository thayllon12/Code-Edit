#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if ! command -v cloudflared >/dev/null 2>&1; then
  printf '%s\n' "cloudflared is not installed."     "Install it from https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/"     "Then run this script again."
  exit 1
fi

if ! command -v cargo >/dev/null 2>&1; then
  echo "Rust/Cargo is required. Install Rust stable first."
  exit 1
fi

cargo build --release -p code-edit-mcp
export CODE_EDIT_WORKSPACE="${CODE_EDIT_WORKSPACE:-$ROOT}"
./target/release/code-edit-mcp &
MCP_PID=$!

cleanup() {
  kill "$MCP_PID" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

for attempt in $(seq 1 40); do
  if curl -fsS http://127.0.0.1:8787/health >/dev/null 2>&1; then
    break
  fi
  sleep 0.25
done

echo
echo "Starting a free random Cloudflare Quick Tunnel..."
echo "Copy the https://....trycloudflare.com URL printed below."
echo "MCP endpoint: append /mcp"
echo "Authentication: Authorization: Bearer <CODE_EDIT_MCP_TOKEN>"
echo "Do not share the token publicly."
echo

cloudflared tunnel --no-autoupdate --url http://127.0.0.1:8787
