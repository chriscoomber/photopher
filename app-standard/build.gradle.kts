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
    // Two backslashes: Compose writes this into a jpackage argument file, where one would be an escape.
    installFolder = "Programs\\\\Photopher"
    // The output of suggestRuntimeModules, written out.
    runtimeModules = listOf("java.instrument", "java.sql", "jdk.unsupported")
}
