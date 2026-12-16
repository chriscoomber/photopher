plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(project(":core"))
    implementation(libs.coroutines.core)
}
