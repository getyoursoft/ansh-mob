import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("rust")
}

val tauriProperties = Properties().apply {
    val propFile = file("tauri.properties")
    if (propFile.exists()) {
        propFile.inputStream().use { load(it) }
    }
}

android {
    compileSdk = 36
    namespace = "com.ansh.ai"
    defaultConfig {
        manifestPlaceholders["usesCleartextTraffic"] = "false"
        applicationId = "com.ansh.ai"
        minSdk = 24
        targetSdk = 36
        versionCode = tauriProperties.getProperty("tauri.android.versionCode", "1").toInt()
        versionName = tauriProperties.getProperty("tauri.android.versionName", "1.0")

        // Supplied at build time via Gradle property or environment variable; never hardcoded.
        val authBaseUrl = (project.findProperty("ANSH_AUTH_BASE_URL") as? String)
            ?: System.getenv("ANSH_AUTH_BASE_URL")
            ?: ""
        val googleWebClientId = (project.findProperty("ANSH_GOOGLE_WEB_CLIENT_ID") as? String)
            ?: System.getenv("ANSH_GOOGLE_WEB_CLIENT_ID")
            ?: ""
        val supportEmail = (project.findProperty("ANSH_SUPPORT_EMAIL") as? String)
            ?: System.getenv("ANSH_SUPPORT_EMAIL")
            ?: "mastgamerz37@gmail.com"
        buildConfigField("String", "ANSH_AUTH_BASE_URL", "\"${authBaseUrl.replace("\"", "")}\"")
        buildConfigField("String", "ANSH_GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId.replace("\"", "")}\"")
        buildConfigField("String", "ANSH_SUPPORT_EMAIL", "\"${supportEmail.replace("\"", "")}\"")
    }
    // The signing key stays out of the repo and out of synced folders: CI writes
    // keystore.properties into gen/android, a dev machine keeps it in ~/.jarvis-signing.
    val keystorePropertiesFile = rootProject.file("keystore.properties").takeIf { it.exists() }
        ?: File(System.getProperty("user.home"), ".jarvis-signing/keystore.properties")
    val releaseKeystoreProperties = Properties()
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { releaseKeystoreProperties.load(it) }
    }
    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                keyAlias = releaseKeystoreProperties.getProperty("keyAlias")
                keyPassword = releaseKeystoreProperties.getProperty("password")
                storeFile = file(releaseKeystoreProperties.getProperty("storeFile"))
                storePassword = releaseKeystoreProperties.getProperty("password")
            }
        }
    }
    buildTypes {
        getByName("debug") {
            manifestPlaceholders["usesCleartextTraffic"] = "true"
            isDebuggable = true
            isJniDebuggable = true
            isMinifyEnabled = false
            packaging {                jniLibs.keepDebugSymbols.add("*/arm64-v8a/*.so")
                jniLibs.keepDebugSymbols.add("*/armeabi-v7a/*.so")
                jniLibs.keepDebugSymbols.add("*/x86/*.so")
                jniLibs.keepDebugSymbols.add("*/x86_64/*.so")
            }
        }
        getByName("release") {
            // Remote-PC pairing connects to the desktop over plain ws:// inside the
            // Tailscale WireGuard tunnel (no TLS cert is provisioned — WireGuard is
            // the confidentiality layer, the ECDSA device handshake is the auth
            // layer). With cleartext forbidden (the defaultConfig default), Chromium
            // in the release WebView blocks that ws:// before it opens, so the phone
            // sits on "offline" forever. Debug already permits it; release must too.
            manifestPlaceholders["usesCleartextTraffic"] = "true"
            isMinifyEnabled = true
            proguardFiles(
                *fileTree(".") { include("**/*.pro") }
                    .plus(getDefaultProguardFile("proguard-android-optimize.txt"))
                    .toList().toTypedArray()
            )
            // Never fall back to the debug keystore: Android makes a new one silently, and
            // installed copies reject an update signed with it. No key -> an unsigned APK,
            // which can't be installed at all.
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                null
            }
        }
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

rust {
    rootDirRel = "../../../"
}

dependencies {
    implementation("androidx.webkit:webkit:1.14.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("com.google.android.material:material:1.12.0")

    // Jetpack Compose + Material 3 (uses org.jetbrains.kotlin.plugin.compose 2.0.21)
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Navigation & Lifecycle StateFlow integration
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Device Intelligence: BiometricPrompt, CameraX visual assistant, unbundled ML Kit OCR
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    // Required on :app compile classpath because CameraX returns Guava ListenableFuture
    // (MediaPipe in :tauri-plugin-phone switches the standalone listenablefuture artifact to empty).
    implementation("com.google.guava:guava:33.0.0-android")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")

    // Official Google OAuth 2.0 via Android Credential Manager (no Firebase, no OTP)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // OkHttp WebSocket for low-latency bidirectional Gemini Live native audio
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.4")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.0")
}

apply(from = "tauri.build.gradle.kts")
