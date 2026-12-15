import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.21"
}

android {
    namespace = "com.myanmar.cherry.aicloudprobe"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.myanmar.cherry.aicloudprobe.c2"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "gate-c2-receipt-sidecar"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    testImplementation("junit:junit:4.13.2")
}
