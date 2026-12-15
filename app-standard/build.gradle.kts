// The standard edition: the shared app with no AI parts, and its installer.
plugins {
    id("photopher.kotlin-jvm")
    id("photopher.edition")
}

dependencies {
    implementation(project(":app-shared"))
}

photopherEdition {
    edition = "standard"
    mainClass = "photopher.app.standard.MainKt"
    packageName = "Photopher"
    upgradeUuid = "6f1c2a4e-8d3b-4f7a-9c55-2e8b1d4a7f30"
    maxHeap = "1g"
    // One folder name directly under %LOCALAPPDATA% (jpackage's per-user installer takes no path).
    installFolder = "Photopher App"
    // The output of suggestRuntimeModules, written out.
    runtimeModules = listOf("java.instrument", "java.sql", "jdk.unsupported")
}
