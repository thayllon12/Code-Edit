plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

import org.gradle.api.tasks.Exec

android {
    namespace = "com.codeedit.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.codeedit.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

val buildRust by tasks.registering(Exec::class) {
    workingDir = rootProject.projectDir
    commandLine("cargo", "ndk", "-t", "arm64-v8a", "-o", "app/src/main/jniLibs", "build", "--release", "-p", "code-edit-core")
}

tasks.named("preBuild").configure {
    dependsOn(buildRust)
}
