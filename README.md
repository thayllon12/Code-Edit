# Code Edit

Mobile-first code and text editor for Android, with a Rust-powered core.

## Modules

- `app/`: native Android application (Kotlin platform UI, no WebView)
- `rust-core/`: Rust JNI core and embedded Luau runtime
- `mcp-server/`: authenticated HTTP MCP server for project tools
- `scripts/start-mcp-tunnel.sh`: starts MCP and creates a free random Cloudflare Quick Tunnel

## MCP quick start

Install Rust and `cloudflared`, then run:

```bash
chmod +x scripts/start-mcp-tunnel.sh
./scripts/start-mcp-tunnel.sh
```

The script creates a temporary random HTTPS `trycloudflare.com` URL and the MCP endpoint is `/mcp`. The MCP server generates a fresh bearer token at startup. Keep that token secret. The tunnel is free but temporary and intended for development.

## Android build

Requirements: JDK 17, Android SDK 35, Android NDK 27.2.12479018, Rust stable and cargo-ndk.

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk
gradle :app:assembleDebug
```

The current Android runtime embeds Luau only. Other languages need their own runtimes/compilers and are not falsely reported as supported yet.
