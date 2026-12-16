import org.gradle.api.tasks.Exec

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python") version "16.1.0"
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
    commandLine("cargo", "ndk", "-t", "arm64-v8a", "-o", "app/src/main/jniLibs", "build", "--release", "-p", "code-edit-core")
}
tasks.named("preBuild").configure { dependsOn(buildRust) }
