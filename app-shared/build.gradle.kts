// Build file only for now: the application root and skeleton window come with the app part.
plugins {
    id("photopher.kotlin-jvm")
    id("photopher.compose")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":services"))
    implementation(project(":data"))
    implementation(project(":media"))
    implementation(project(":platform"))
    implementation(project(":ui"))
    implementation(libs.compose.desktop)
    implementation(libs.coroutines.swing)
}

// The notes beside the sample photos describe them for people; they are not part of the app.
tasks.processResources { exclude("**/SOURCES.md") }
