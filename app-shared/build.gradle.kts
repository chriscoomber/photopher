// C-Root and C-Skeleton: start-up wiring and the temporary skeleton window shared by both editions.
plugins {
    id("photopher.kotlin-jvm")
    id("photopher.compose")
}

dependencies {
    // Part of the public surface: editions build EditionFeatures and read EditionContext.
    api(project(":core"))
    implementation(project(":services"))
    api(project(":data"))
    implementation(project(":media"))
    implementation(project(":platform"))
    implementation(project(":ui"))
    implementation(libs.compose.desktop)
    implementation(libs.compose.components.resources)
    implementation(libs.coroutines.swing)
    // Skia's Windows library: the window draws with it, and tests make real bitmaps with it.
    implementation(libs.skiko.awt.runtime.windows.x64)
}

// The notes beside the sample photos describe them for people; they are not part of the app.
tasks.processResources { exclude("**/SOURCES.md") }
