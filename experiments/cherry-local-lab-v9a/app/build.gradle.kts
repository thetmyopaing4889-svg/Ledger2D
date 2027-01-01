plugins { id("com.android.application") version "9.3.0" }
android {
    namespace = "com.cherryai.pilot"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.cherryai.pilot.offline.v9a"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "9-lab.1"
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
