// Build file only for now: the media code, its native bindings and fixtures come with the HEIC part.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    implementation(project(":core"))
    implementation(libs.metadata.extractor)
    implementation(libs.skiko.awt)
    implementation(libs.coroutines.core)
    testImplementation(libs.skiko.awt.runtime.windows.x64)
}
