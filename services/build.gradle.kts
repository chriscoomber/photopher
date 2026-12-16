// The scanner's walk-and-process pipeline and, later, the other services.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(project(":core"))
    implementation(libs.coroutines.core)
}
