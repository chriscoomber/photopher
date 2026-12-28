import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/*
 * The base of every Kotlin module: JDK 25, JUnit 5 style tests (JUnit Platform), MockK,
 * and a second test suite, `integrationTest`, that runs after `test` as part of `check`.
 */
plugins {
    kotlin("jvm")
    `jvm-test-suite`
}

val libs = the<VersionCatalogsExtension>().named("libs")

group = "photopher"

kotlin { jvmToolchain(25) }

dependencies {
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testImplementation(libs.findLibrary("kotlin-test-junit5").get())
    testImplementation(libs.findLibrary("mockk").get())
    testImplementation(libs.findLibrary("coroutines-test").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

testing {
    suites {
        register<JvmTestSuite>("integrationTest") {
            dependencies { implementation(project()) }
            targets.all { testTask.configure { shouldRunAfter(tasks.named("test")) } }
        }
    }
}

// The integration tests see everything the unit tests see, and the module's internal members.
configurations.named("integrationTestImplementation") { extendsFrom(configurations.getByName("testImplementation")) }
configurations.named("integrationTestRuntimeOnly") { extendsFrom(configurations.getByName("testRuntimeOnly")) }
extensions.getByType<KotlinJvmProjectExtension>().target.compilations.named("integrationTest") {
    associateWith(extensions.getByType<KotlinJvmProjectExtension>().target.compilations.getByName("main"))
}
tasks.named("check") { dependsOn(testing.suites.named("integrationTest")) }

// Native libraries are loaded from the prepared folder, never unpacked into the temporary folder.
val nativesStandard = rootProject.layout.buildDirectory.dir("natives/standard")
tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    dependsOn(":prepareNativesStandard")
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    val nativeDir = nativesStandard.get().asFile.absolutePath
    systemProperty("org.sqlite.lib.path", nativeDir)
    systemProperty("org.sqlite.lib.name", "sqlitejdbc.dll")
    systemProperty("photopher.nativeDir", nativeDir)
    systemProperty("jna.boot.library.path", nativeDir)
    systemProperty("jna.nounpack", "true")
}
