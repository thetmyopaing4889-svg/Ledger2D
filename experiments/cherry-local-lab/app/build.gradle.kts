plugins { id("com.android.application") version "8.13.2" }
android {
    namespace = "com.cherryai.pilot"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.cherryai.pilot.offline.v7c"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "55-lab.3"
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
