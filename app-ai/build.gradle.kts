// The AI edition: the shared app plus the CLIP image encoder, and its installer.
plugins {
    id("photopher.kotlin-jvm")
    id("photopher.edition")
}

dependencies {
    implementation(project(":app-shared"))
    implementation(project(":ai"))
}

photopherEdition {
    edition = "ai"
    mainClass = "photopher.app.ai.MainKt"
    packageName = "Photopher with AI"
    upgradeUuid = "b2d94e17-3a6c-4c18-8f0e-71a5c9e3d264"
    maxHeap = "2g"
    // Two backslashes: Compose writes this into a jpackage argument file, where one would be an escape.
    installFolder = "Programs\\\\Photopher with AI"
    // The output of suggestRuntimeModules, written out.
    runtimeModules = listOf("java.instrument", "java.sql", "jdk.unsupported")
}

// The skeleton's end-to-end tests are the same for both editions; this edition adds its own beside them.
kotlin.sourceSets.named("endToEndTest") { kotlin.srcDir("../app-standard/src/endToEndTest/kotlin") }
