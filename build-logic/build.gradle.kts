plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.compose.compiler.plugin)
    implementation(libs.kotlin.serialization.compiler.plugin)
    implementation(libs.compose.gradle.plugin)
    implementation(libs.sqldelight.gradle.plugin)
    implementation(libs.license.report.plugin)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(gradleTestKit())
}

tasks.test {
    useJUnitPlatform()
    // The curated files are real repository files, read (never written) by one test.
    systemProperty("photopher.repoRoot", layout.projectDirectory.dir("..").asFile.absolutePath)
    inputs.dir(layout.projectDirectory.dir("../licences"))
}
