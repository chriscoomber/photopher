plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(project(":core"))
    implementation(libs.coroutines.core)
    implementation(libs.filekit.dialogs)
    // The picker test finds the open dialog through user32, as the picker's own JNA does.
    "integrationTestImplementation"(libs.jna.platform)
}
