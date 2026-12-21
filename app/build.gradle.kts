
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.ultone.assistant"
    compileSdk = 35
    ndkVersion = "25.2.9519653"

    defaultConfig {
        applicationId = "com.ultone.assistant"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                arguments += listOf(
                    "-DANDROID_STL=c++_shared"
                )
            }
        }
    }

    buildFeatures {
        compose = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {

    // Java compatibility
    coreLibraryDesugaring(
        "com.android.tools:desugar_jdk_libs:2.1.4"
    )

    // Android
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(
        "androidx.lifecycle:lifecycle-runtime-compose:2.8.7"
    )

    // Jetpack Compose
    implementation(
        platform("androidx.compose:compose-bom:2024.12.01")
    )
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Images
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Coroutines
    implementation(
        "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1"
    )

    // LiteRT-LM runtime dependency
    implementation(
        "com.google.ai.edge.litertlm:litertlm-android:0.18.1"
    )

    // Kokoro Text-to-Speech - MediaPipe
    implementation(
        "com.google.mediapipe:tasks-audio:latest.release"
    )

    // Firebase Android BoM
    implementation(
        platform("com.google.firebase:firebase-bom:35.3.0")
    )

    // Firebase AI Logic - Gemini Live
    implementation("com.google.firebase:firebase-ai")

    // App Check Debug Provider (debug builds only)
    debugImplementation(
        "com.google.firebase:firebase-appcheck-debug"
    )

    // Debug
    debugImplementation(
        "androidx.compose.ui:ui-tooling"
    )
}
