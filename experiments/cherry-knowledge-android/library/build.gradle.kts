import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins {
    id("com.android.library") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.21"
}
android {
    namespace = "com.myanmar.cherry.knowledgeprobe"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
dependencies { testImplementation("junit:junit:4.13.2") }

// No network or source mutation; generate the already pinned local review excerpts.
val generatedKnowledgeAssets = layout.buildDirectory.dir("generated/cherryKnowledgeAssets")
val generateLocalKnowledgeAssets = tasks.register<Exec>("generateLocalKnowledgeAssets") {
    workingDir(rootProject.projectDir)
    commandLine("node", "generate-local-review-assets.mjs")
    outputs.dir(generatedKnowledgeAssets.map { it.dir("d2a-curated") })
    outputs.upToDateWhen { false }
}
val generateFullKnowledgeAssets = tasks.register<Exec>("generateFullKnowledgeAssets") {
    workingDir(rootProject.projectDir)
    commandLine("node", "generate-corpus-assets.mjs")
    outputs.dir(generatedKnowledgeAssets.map { it.dir("d2a-corpus") })
    outputs.upToDateWhen { false }
}
android.sourceSets.getByName("main").assets.srcDir(generatedKnowledgeAssets)
tasks.matching { it.name == "preBuild" || it.name == "testDebugUnitTest" }.configureEach {
    dependsOn(generateLocalKnowledgeAssets,generateFullKnowledgeAssets)
}
