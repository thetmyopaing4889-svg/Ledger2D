plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.21"
}
android {
    namespace = "com.myanmar.cherry.aiprobe"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.myanmar.cherry.aiprobe"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "gate-a-compile"
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes { release { isMinifyEnabled = false } }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.0")
}
