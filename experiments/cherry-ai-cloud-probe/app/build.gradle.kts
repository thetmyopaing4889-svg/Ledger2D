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
        versionCode = 6
        versionName = "gate-c2-personality-v2"
    }
    if (providers.gradleProperty("agentSidecar").orNull == "true") {
        defaultConfig.applicationId = "com.myanmar.cherry.aicloudprobe.c2.agent"
        defaultConfig.manifestPlaceholders["probeLabel"] = "Cherry AI Agent"
        defaultConfig.versionCode = 7
        defaultConfig.versionName = "agent-knowledge-1"
    } else if (providers.gradleProperty("knowledgeSidecar").orNull == "true") {
        defaultConfig.applicationId = "com.myanmar.cherry.aicloudprobe.c2.knowledge.v2"
        defaultConfig.manifestPlaceholders["probeLabel"] = "Cherry AI Knowledge v2"
    } else {
        defaultConfig.manifestPlaceholders["probeLabel"] = "Cherry AI C2 Receipt Probe"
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

// Share the isolated retrieval implementation, not fixture or curated/source assets.
val knowledgeProject = rootProject.projectDir.resolve("../cherry-knowledge-android")
val generatedKnowledgeAssets = layout.buildDirectory.dir("generated/cherryKnowledgeAssets")
val generateContextKnowledgeAssets = tasks.register<Exec>("generateContextKnowledgeAssets") {
    workingDir(knowledgeProject)
    commandLine("node", "generate-corpus-assets.mjs", "--probe")
    outputs.dir(generatedKnowledgeAssets.map { it.dir("d2a-corpus") })
    outputs.upToDateWhen { false }
}
android.sourceSets.getByName("main").java.srcDir(knowledgeProject.resolve("library/src/main/java"))
android.sourceSets.getByName("main").assets.srcDir(generatedKnowledgeAssets)
tasks.matching { it.name == "preBuild" || it.name == "testDebugUnitTest" }.configureEach {
    dependsOn(generateContextKnowledgeAssets)
}
