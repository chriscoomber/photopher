// Development tool: generates the large test library (and puts files back after changing some) for the timing harness.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(project(":core"))
    api(project(":platform"))
    implementation(project(":tools:photo-texture"))
    implementation(libs.skiko.awt)
    implementation(libs.commons.imaging)
    implementation(libs.coroutines.core)
    runtimeOnly(libs.skiko.awt.runtime.windows.x64)

    // The integration tests read the generated files back through the app's own reader and decoder.
    "integrationTestImplementation"(project(":media"))
    "integrationTestImplementation"(libs.metadata.extractor)
    // The integration tests reuse the unit tests' small-library helpers.
    "integrationTestImplementation"(sourceSets.test.get().output)
    "integrationTestImplementation"(libs.skiko.awt.runtime.windows.x64)
    testRuntimeOnly(libs.skiko.awt.runtime.windows.x64)
}

// The HEIC template is a main resource; the note beside it describes it for people and is not part of the tool.
tasks.processResources { exclude("**/SOURCES.md") }

// Hands the generator's own properties on, and starts it without the two-core limit (generation is not timed).
tasks.register<JavaExec>("generatePerfLibrary") {
    description = "Development only: makes (or reuses) the large generated test library. -PperfTarget=<folder> is required."
    group = "performance"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("photopher.tools.perfdata.GeneratorMainKt")
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    systemProperty("photopher.repoRoot", rootProject.layout.projectDirectory.asFile.absolutePath)
    val target = providers.gradleProperty("perfTarget")
    val count = providers.gradleProperty("perfCount").orElse("10000")
    val seed = providers.gradleProperty("perfSeed").orElse("1")
    val mutate = providers.gradleProperty("perfMutate")
    doFirst {
        require(target.isPresent) { "Pass the folder for the library: -PperfTarget=<folder> (outside the repository, not in a synced folder)." }
        val arguments = mutableListOf("--target", target.get(), "--count", count.get(), "--seed", seed.get())
        if (mutate.isPresent) arguments += listOf("--mutate", mutate.get())
        args = arguments
    }
}
