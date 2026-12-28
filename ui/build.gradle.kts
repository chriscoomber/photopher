import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import photopher.build.GeneratePseudoStringsTask

plugins {
    id("photopher.kotlin-jvm")
    id("photopher.compose")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":services"))
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.components.resources)
    // Skia's Windows library: SkiaPreviewDecoderTest and the theme tests (which ask the system for fonts) load it.
    testImplementation(libs.skiko.awt.runtime.windows.x64)
}

// The pseudo-language (en-XA) is generated from values/strings.xml. It is compiled into the main
// resources, because the generated resource accessors list every language folder at build time.
val generatePseudoStrings = tasks.register<GeneratePseudoStringsTask>("generatePseudoStrings") {
    group = "build"
    description = "Writes the pseudo-language strings (en-XA) next to the real ones."
    sourceResources = layout.projectDirectory.dir("src/main/composeResources")
    outputResources = layout.buildDirectory.dir("generated/pseudoComposeResources")
}

compose.resources {
    publicResClass = true
    packageOfResClass = "photopher.ui.strings"
    customDirectory("main", generatePseudoStrings.flatMap { it.outputResources })
}

// Screen-level tests run composables in a real (offscreen) Compose scene, so they sit in their own suite
// beside `test` (plain state-holder and rule tests) and `integrationTest`. Entry point: the v2
// `runDesktopComposeUiTest(width, height)` of ui-test, which needs no JUnit rule and gives density 1.
testing {
    suites {
        register<JvmTestSuite>("uiTest") {
            dependencies {
                implementation(project())
                implementation(libs.compose.ui.test)
                implementation(libs.compose.desktop)
                implementation(libs.coroutines.swing)
                // Skia's Windows library, which the offscreen scene draws with.
                implementation(libs.skiko.awt.runtime.windows.x64)
            }
            targets.all {
                testTask.configure {
                    shouldRunAfter(tasks.named("test"))
                    useJUnitPlatform { excludeTags("screen-sheets") }
                }
            }
        }
    }
}
// Same test libraries as the unit tests, and the module's internal members.
configurations.named("uiTestImplementation") { extendsFrom(configurations.getByName("testImplementation")) }
configurations.named("uiTestRuntimeOnly") { extendsFrom(configurations.getByName("testRuntimeOnly")) }
extensions.getByType<KotlinJvmProjectExtension>().target.compilations.named("uiTest") {
    associateWith(extensions.getByType<KotlinJvmProjectExtension>().target.compilations.getByName("main"))
}

// Pictures of screen states to look at, on demand and never part of `check`: see ScreenSheets.
tasks.register<Test>("screenSheets") {
    group = "verification"
    description = "Draws screen states in the four appearances into build/screen-sheets. Choose with -Pstates=\"part of a name,another\"."
    val uiTest = sourceSets["uiTest"]
    testClassesDirs = uiTest.output.classesDirs
    classpath = uiTest.runtimeClasspath
    useJUnitPlatform { includeTags("screen-sheets") }
    systemProperty("photopher.sheets", layout.buildDirectory.dir("screen-sheets").get().asFile.path)
    systemProperty("photopher.states", providers.gradleProperty("states").getOrElse(""))
    outputs.upToDateWhen { false }
    // A name no state has fails with the list of names.
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
tasks.named("check") { dependsOn(testing.suites.named("uiTest")) }
