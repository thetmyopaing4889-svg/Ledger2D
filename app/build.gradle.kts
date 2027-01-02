import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.*
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.math.roundToInt

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Android updates need a monotonically increasing versionCode.
// CI uses this workflow's run number; a local release builder can supply
// a higher version explicitly. Local development without either stays at 1.
val cherryAiPreview = providers.gradleProperty("cherryAiPreview").orNull == "true"
val sidePreview = cherryAiPreview && providers.gradleProperty("cherryAiSideBySide").orNull == "true"
// Never package the private model, fixture file, or standalone lab Activity.
val cherryStopV2 = providers.gradleProperty("cherryStopV2").orNull == "true"
require(!cherryStopV2 || cherryAiPreview)
val cherryRuntime = rootProject.file("native-repo/preview")
if (cherryAiPreview) {
    require(cherryRuntime.resolve("revision").readText().trim() == "a38b9962f8f24a65b23d2d870770e43d7da2c8f6")
    require(cherryRuntime.resolve("mode").readText().trim() == (if (cherryStopV2) "v2" else "stock"))
    require(cherryRuntime.resolve("jniLibs/arm64-v8a/liblitertlm_jni.so").isFile)
}
val pilotRoot = rootProject.file("experiments/cherry-hybrid-collaboration")
val cherryPilotSources = tasks.register<Sync>("collectCherryPilotSources") {
    from(pilotRoot.resolve("v9b-lab/app/src/main/java")) {
        include(listOf("Suite","V9Decision","LabProtocol","TaskFlow","DecodeStream","DecodeBudget")
            .map { "com/cherryai/pilot/$it.java" })
    }
    if (cherryStopV2) from(pilotRoot.resolve("native-finish/StopReceiver.java")) {
        into("com/cherryai/pilot")
    }
    into(layout.buildDirectory.dir("generated/cherryPilot"))
}
if (cherryAiPreview) {
    tasks.matching { it.name == "preDebugBuild" }.configureEach { dependsOn(cherryPilotSources) }
}
// Test the exact selected package. Both IDs must remain isolated from the ledger.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    systemProperty("cherry.test.sideBySide", sidePreview.toString())
}
val ciVersionCode = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.let { raw ->
    requireNotNull(raw.toIntOrNull()) { "Invalid CI build number." }
}
val requestedVersionCode = providers.environmentVariable("CHERRY_VERSION_CODE").orNull?.let { raw ->
    requireNotNull(raw.toIntOrNull()) { "Invalid Cherry version code." }
}
require(ciVersionCode == null || requestedVersionCode == null || requestedVersionCode >= ciVersionCode) {
    "Cherry version code must not be lower than the CI build number."
}
val cherryVersionCode = requestedVersionCode ?: ciVersionCode ?: 1
require(cherryVersionCode in 1..2100000000) { "Cherry version code is out of range." }

android {
    namespace = "com.myanmar.ledger2d"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.myanmar.ledger2d"
        minSdk = 26
        targetSdk = 35
        versionCode = cherryVersionCode
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        ksp { arg("room.schemaLocation", "$projectDir/schemas") }
    }
    testOptions {
        // Run real Room repository tests on Robolectric without a physical device.
        unitTests.isIncludeAndroidResources = true
        // Robolectric downloads large Android test jars outside Gradle dependency resolution.
        // Shared GitHub CI egress receives HTTP 429 from repo1.maven.org.
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2/")
            it.systemProperty("robolectric.dependency.repo.id","googleMavenCentralMirror")
        }
    }
    // All-or-none environment configuration; never commit or print a signing key/password.
    val releaseSigningValues = listOf("CHERRY_RELEASE_STORE_FILE", "CHERRY_RELEASE_STORE_PASSWORD",
        "CHERRY_RELEASE_KEY_ALIAS", "CHERRY_RELEASE_KEY_PASSWORD").associateWith { System.getenv(it) }
    require(releaseSigningValues.values.all { it.isNullOrBlank() } ||
        releaseSigningValues.values.all { !it.isNullOrBlank() }) {
        "Release signing environment must be completely configured or completely absent."
    }
    if (releaseSigningValues.values.all { !it.isNullOrBlank() }) {
        signingConfigs.create("personalRelease") {
            storeFile = file(releaseSigningValues.getValue("CHERRY_RELEASE_STORE_FILE")!!)
            storePassword = releaseSigningValues.getValue("CHERRY_RELEASE_STORE_PASSWORD")
            keyAlias = releaseSigningValues.getValue("CHERRY_RELEASE_KEY_ALIAS")
            keyPassword = releaseSigningValues.getValue("CHERRY_RELEASE_KEY_PASSWORD")
        }
    }
    buildTypes {
        debug {
            // Preview only: install alongside the existing production Ledger2D app.
            // Never ask testers to uninstall their ledger to compare Rules layouts.
            // Full Cherry LIVE with SET integration in an isolated debug install.
            // Do not overwrite production, rulespreview, 15s or 3s probe APKs.
            // Isolated phone-only evidence APK; keep production and the earlier preview installed.
            applicationIdSuffix = ".messengerevidence"
            // CI debug signers can differ between runs. Keep each side trial
            // separate so no existing preview or ledger needs removal.
            if (cherryAiPreview) applicationIdSuffix = if (sidePreview) ".cherryailite.check" + cherryVersionCode else ".cherryailite"
            manifestPlaceholders["cherryDebugLabel"] = if (sidePreview) "Cherry AI Check " + cherryVersionCode else "@string/app_name"
            buildConfigField("boolean", "CHERRY_AI_PREVIEW", cherryAiPreview.toString())
            versionNameSuffix = if (cherryAiPreview) "-cherry-ai-preview" else "-messenger-evidence-test"
            buildConfigField("String", "SOURCE_REVISION", "\"${System.getenv("GITHUB_SHA") ?: "unknown"}\"")
        }
        release {
            // Keep the distributable release APK complete. R8/resource shrinking
            // reduced the CI artifact from about 17 MiB to about 1.5 MiB.
            isMinifyEnabled = false
            isShrinkResources = false
            // Stable personal release: share only the direct-import source, no debug probes.
            isDebuggable = false
            buildConfigField("boolean", "CHERRY_AI_PREVIEW", "false")
            buildConfigField("String", "SOURCE_REVISION", "\"${System.getenv("GITHUB_SHA") ?: "unknown"}\"")
            if (signingConfigs.findByName("personalRelease") != null) {
                signingConfig = signingConfigs.getByName("personalRelease")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    sourceSets {
        getByName("release").java.srcDir("src/cherryDisabled/java")
        if (cherryAiPreview) {
            getByName("debug").jniLibs.srcDir(cherryRuntime.resolve("jniLibs"))
            getByName("debug").java.srcDir(cherryRuntime.resolve("java"))
        }
        getByName("debug").java.apply {
            if (cherryAiPreview) {
                srcDir("src/cherryCombined/java")
                srcDir(if (cherryStopV2) "src/cherryV2/java" else "src/cherryStock/java")
                srcDir(layout.buildDirectory.dir("generated/cherryPilot"))
            } else srcDir("src/cherryDisabled/java")
        }
        // Share only the direct-import implementation, not src/debug as a whole.
        getByName("release").java.srcDir("src/debug/java/com/myanmar/cherrydirectcapture")
        getByName("testRelease").java.srcDir("src/testDebug/java/com/myanmar/cherrydirectcapture")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true; buildConfig = true }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        resources.merges += setOf("META-INF/LICENSE","META-INF/LICENSE.txt","META-INF/NOTICE","META-INF/NOTICE.txt","META-INF/DEPENDENCIES")
    }
}

 // Robolectric 4.14.1 already supplies desktop conscrypt-openjdk-uber.
 // Android's AAR contains identically named Java classes but Android-only JNI.
 // Keep the verified Build 19 AAR in the APK; exclude it only from host tests.
configurations.configureEach {
    if (name.endsWith("UnitTestRuntimeClasspath", ignoreCase = true) ||
        name.endsWith("UnitTestCompileClasspath", ignoreCase = true)) {
        exclude(group = "org.conscrypt", module = "conscrypt-android")
    }
}

// Separate resolve-only invocation. Never compile the upstream Java 25 classes.
val cherryCollectAars = providers.gradleProperty("cherryCollectAars").orNull == "true"
if (cherryCollectAars) {
    require(!cherryAiPreview)
    val target = layout.buildDirectory.file("cherry-runtime-packages.txt")
    tasks.register("collectCherryRuntimePackages") {
        doLast {
            val files = project.configurations.getByName("debugRuntimeClasspath").resolvedConfiguration.resolvedArtifacts
                .filter { it.file.extension == "aar" && it.moduleVersion.id.group.startsWith("com.google.ai.edge.") }
                .map { it.file.absolutePath }.sorted()
            require(files.isNotEmpty())
            target.get().asFile.apply {
                parentFile.mkdirs()
                writeText(files.joinToString("\n"))
            }
        }
    }
}
dependencies {
    if (cherryCollectAars) debugImplementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    if (cherryAiPreview) {
        debugImplementation(kotlin("reflect"))
        debugImplementation("androidx.annotation:annotation-experimental:1.4.1")
        debugImplementation("com.google.code.gson:gson:2.13.2")
    }
    implementation(libs.androidx.core.ktx)
    // Tolerant HTML5 parser; mirrors the Colab HTMLParser's visible-text extraction.
    implementation("org.jsoup:jsoup:1.17.2")
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // Build 19 setup is restricted to the isolated debug preview.
    debugImplementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    debugImplementation("org.conscrypt:conscrypt-android:2.5.3")
    debugImplementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
    // Shared source compiles against its existing libraries; advanced grant is debug-only.
    releaseImplementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    releaseImplementation("org.conscrypt:conscrypt-android:2.5.3")
    releaseImplementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}


/** Offline color variants from the unchanged Quick Entry glass orb.
 * Preserve green leaf, brown stem, highlights and the original circular silhouette.
 * No image processing or extra allocations on the Android device. */
@CacheableTask
abstract class GenerateCherryRuleOrbs : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceImage: RegularFileProperty
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val src=checkNotNull(ImageIO.read(sourceImage.get().asFile))
        val dir=outputDir.get().asFile.resolve("drawable-nodpi").apply{mkdirs()}
        for(variant in listOf("ruby","rose","pearl")) {
            val out=BufferedImage(src.width,src.height,BufferedImage.TYPE_INT_RGB)
            for(y in 0 until src.height) for(x in 0 until src.width) {
                val rgb=src.getRGB(x,y)
                val r=(rgb shr 16) and 255
                val g=(rgb shr 8) and 255
                val b=rgb and 255
                // Red/pink glass and fruit, but not the green leaf or brown stem.
                val mask=if(r>g && r>=b*0.9 && g<=b+16)
                    ((r-g)/13.0).coerceIn(0.0,1.0) else 0.0
                val light=(0.299*r+0.587*g+0.114*b)
                fun mix(v:Int,t:Double)= (v*(1-mask)+t.coerceIn(0.0,255.0)*mask)
                    .roundToInt().coerceIn(0,255)
                val channels=when(variant) {
                    "rose"->listOf(mix(r,183+light*0.28),mix(g,101+light*0.55),mix(b,134+light*0.44))
                    "pearl"->listOf(mix(r,207+light*0.19),mix(g,185+light*0.27),mix(b,195+light*0.23))
                    else->listOf(r,g,b)
                }
                out.setRGB(x,y,(channels[0] shl 16) or (channels[1] shl 8) or channels[2])
            }
            check(ImageIO.write(out,"png",dir.resolve("cherry_rule_"+variant+".png")))
        }
    }
}

// Keep Kotlin bytecode aligned with the unchanged Java 17 target.
// Kotlin 2.3+ requires the typed compilerOptions DSL; this changes no app logic.
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

androidComponents {
    onVariants { variant ->
        val generate=tasks.register<GenerateCherryRuleOrbs>(
            "generate"+variant.name.replaceFirstChar{it.uppercase()}+"CherryRuleOrbs") {
            sourceImage.set(layout.projectDirectory.file("src/main/res/drawable/btn_cherry_orb.jpg"))
            outputDir.set(layout.buildDirectory.dir("generated/cherryRuleOrbs/"+variant.name))
        }
        variant.sources.res?.addGeneratedSourceDirectory(generate,GenerateCherryRuleOrbs::outputDir)
    }
}
