// Development tool: draws photo-like pictures for the generated large test library and the HEIC template.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(libs.skiko.awt)
    testRuntimeOnly(libs.skiko.awt.runtime.windows.x64)
    testImplementation(libs.skiko.awt.runtime.windows.x64)
}
