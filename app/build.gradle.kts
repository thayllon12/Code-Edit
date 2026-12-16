import org.gradle.api.tasks.Exec

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python") version "17.2.0"
}

android {
    namespace = "com.codeedit.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.codeedit.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } }
}

chaquopy {
    defaultConfig { version = "3.11" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.mozilla:rhino:1.7.15")
}

val buildRust by tasks.registering(Exec::class) {
    workingDir = rootProject.projectDir
    commandLine("bash", "-lc", """
        set -e
        export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="${'$'}ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang"
        export CC_aarch64_linux_android="${' --release --target aarch64-linux-android -p code-edit-core
        mkdir -p app/src/main/jniLibs/arm64-v8a
        cp target/aarch64-linux-android/release/libcode_edit_core.so app/src/main/jniLibs/arm64-v8a/libcode_edit_core.so
    """.trimIndent())
}
tasks.named("preBuild").configure { dependsOn(buildRust) }
}ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang"
        export CXX_aarch64_linux_android="${' --release --target aarch64-linux-android -p code-edit-core
        mkdir -p app/src/main/jniLibs/arm64-v8a
        cp target/aarch64-linux-android/release/libcode_edit_core.so app/src/main/jniLibs/arm64-v8a/libcode_edit_core.so
    """.trimIndent())
}
tasks.named("preBuild").configure { dependsOn(buildRust) }
}ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang++"
        export CXX="${' --release --target aarch64-linux-android -p code-edit-core
        mkdir -p app/src/main/jniLibs/arm64-v8a
        cp target/aarch64-linux-android/release/libcode_edit_core.so app/src/main/jniLibs/arm64-v8a/libcode_edit_core.so
    """.trimIndent())
}
tasks.named("preBuild").configure { dependsOn(buildRust) }
}ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang++"
        cargo build --release --target aarch64-linux-android -p code-edit-core
        mkdir -p app/src/main/jniLibs/arm64-v8a
        cp target/aarch64-linux-android/release/libcode_edit_core.so app/src/main/jniLibs/arm64-v8a/libcode_edit_core.so
    """.trimIndent())
}
tasks.named("preBuild").configure { dependsOn(buildRust) }
