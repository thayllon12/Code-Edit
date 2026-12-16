# Code Edit

A lightweight Android code and text editor with a native Android interface and a Rust-powered core.

## Current foundation

- Native Android UI (no WebView)
- Rust JNI library
- Monospaced editing surface
- Line number gutter
- Save text files through Android's document picker
- Whitespace normalization
- ARM64 Android build configuration

## Stack

- Rust core: `rust-core/`
- Android application: `app/`
- Kotlin is used only as the Android platform/UI bridge; editor utilities and core logic live in Rust.

## Build requirements

- JDK 17
- Android SDK 35
- Rust stable
- Android NDK
- `cargo-ndk`

Install the Rust target and cargo-ndk:

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk
```

Build the APK:

```bash
gradle :app:assembleDebug
```

The Rust build task produces the ARM64 JNI library before Android packaging.
