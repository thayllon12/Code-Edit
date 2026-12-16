# Code Edit

Mobile-first Android code editor with a native Kotlin interface and Rust-powered runtimes.

## Included

- Native Android editor with multiple tabs, line numbers and syntax colors.
- Luau execution through the embedded Luau VM.
- JavaScript execution through Rhino.
- Python 3.11 execution through Chaquopy.
- OpenAI and Anthropic chat providers with API keys encrypted using Android Keystore.
- AI completion notifications.
- Original Code Edit logo used by the launcher and editor header.
- Authenticated MCP server with workspace file tools.

## Start MCP from the Android app

1. Install and open Code Edit.
2. Tap **MCP** in the bottom bar.
3. Tap **START MCP + PUBLIC URL**.
4. Wait for Cloudflare Quick Tunnel to assign a random HTTPS hostname.
5. Copy the MCP URL and the bearer token into your MCP client.
6. Tap **TEST PUBLIC CONNECTION** to check the public endpoint.

The Android build bundles the MCP server and Cloudflare Quick Tunnel for arm64-v8a. Quick Tunnel is free and does not require a Cloudflare account or paid plan. The URL is temporary and changes when the tunnel restarts. Keep the bearer token private. The tunnel and MCP server run only while the app process remains alive.

MCP endpoint: `https://<random-host>.trycloudflare.com/mcp`

Header: `Authorization: Bearer <token>`

## MCP tools

- `project.list_files`
- `project.read_file`
- `project.write_file`
- `project.search_text`

The server restricts paths to its configured workspace, skips symlinks during listing/search, limits file reads/writes to 2 MiB and rejects traversal outside the workspace.

## Code execution

Currently bundled runtimes:

| Language | Runtime |
|---|---|
| Luau / Lua | Embedded Luau VM |
| JavaScript | Rhino |
| Python 3.11 | Chaquopy |

Other language extensions are not reported as executable until their compiler/runtime is bundled.

## Build

GitHub Actions builds the arm64 Android app, Rust JNI core, Android MCP executable and Android Cloudflare tunnel, then uploads the debug APK as an artifact.

Requirements for local builds: JDK 17, Android SDK 35, Android NDK 27.2.12479018, Rust stable and Go stable.
