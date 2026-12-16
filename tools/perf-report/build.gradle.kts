// Development tool: the timing harness. It runs the app's real scan against a generated library and prints the report.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(project(":app-shared"))
    api(project(":core"))
    api(project(":data"))
    api(project(":media"))
    api(project(":services"))
    api(project(":platform"))
    api(project(":tools:perf-dataset"))
    api(project(":tools:two-cores"))
    api(project(":tools:photo-texture"))
    implementation(libs.skiko.awt)
    implementation(libs.coroutines.core)
    testRuntimeOnly(libs.skiko.awt.runtime.windows.x64)
}
