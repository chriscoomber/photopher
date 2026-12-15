// Build file only for now: the edition plugin, main class and installer come with the app part.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    implementation(project(":app-shared"))
    implementation(project(":ai"))
}
