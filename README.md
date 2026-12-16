# Code Edit

A mobile-first Android code and text editor with a Rust core and a native Android interface.

## Current implementation

- Native Android interface (no WebView)
- Rust JNI core for line counting and whitespace cleanup
- Multi-document tabs in the editor
- Open and save files through Android's Storage Access Framework
- Basic syntax coloring for Lua/Luau, Rust, Python, JavaScript/TypeScript and JSON
- Embedded Luau execution through the Rust core
- OpenAI and Anthropic chat providers with user-selected model IDs
- API keys encrypted with Android Keystore (AES-GCM)
- AI response notifications
- AI requests can include the selected text or active editor content as context
- Code Edit MCP Dev stdio server in `mcp-server/`

## Build the Android app

Requirements: JDK 17, Android SDK 35, Android NDK 27.2.12479018, Rust stable, and cargo-ndk.

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk
gradle :app:assembleDebug
```

The Android APK currently targets ARM64.

## MCP Dev server

See [MCP/README.md](MCP/README.md). The standalone Rust server provides local MCP tools for listing, reading, and writing project files over stdio.

## Runtime support

Luau is currently embedded and runnable in the app. Other language names receive syntax coloring, but they are not yet executable runtimes. Each additional runtime needs its own Android-compatible engine or compiler integration; the editor will not falsely report unsupported languages as executed.
