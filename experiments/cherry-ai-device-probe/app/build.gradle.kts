import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.21"
}
android {
    namespace = "com.myanmar.cherry.aideviceprobe"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.myanmar.cherry.aideviceprobe.verify"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "gate-b1-verify"
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
