// Start-up wiring and the temporary skeleton window shared by both editions.
plugins {
    id("photopher.kotlin-jvm")
    id("photopher.compose")
}

dependencies {
    // Part of the public surface: editions build EditionFeatures and read EditionContext.
    api(project(":core"))
    // The scan wiring's public types come from these.
    api(project(":services"))
    api(project(":data"))
    api(project(":media"))
    api(project(":platform"))
    implementation(project(":ui"))
    implementation(libs.compose.desktop)
    implementation(libs.compose.components.resources)
    implementation(libs.coroutines.swing)
    // Skia's Windows library: the window draws with it, and tests make real bitmaps with it.
    implementation(libs.skiko.awt.runtime.windows.x64)
}

// The notes beside the sample photos describe them for people; they are not part of the app.
tasks.processResources { exclude("**/SOURCES.md") }

// The wired-scan integration tests scan the media module's committed fixture images (formats, problems,
// HEIC); they are read from there rather than copied, so each image stays committed once.
sourceSets["integrationTest"].resources.srcDir(rootProject.file("media/src/test/resources"))
