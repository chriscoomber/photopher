pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "photopher"

include(
    ":core", ":services", ":data", ":media", ":platform", ":ui", ":ai",
    ":app-shared", ":app-standard", ":app-ai",
    ":tools:perf-dataset", ":tools:source-rules", ":tools:photo-texture", ":tools:two-cores", ":tools:perf-report",
)
