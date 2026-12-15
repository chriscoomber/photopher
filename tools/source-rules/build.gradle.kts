// The source rules: tests that scan the repository's own code (no networking, no traceability IDs).
plugins { java }

group = "photopher"

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    val repoRoot = rootProject.layout.projectDirectory
    systemProperty("photopher.repoRoot", repoRoot.asFile.absolutePath)
    // Re-run whenever any scanned file changes (the same selection the tests make, a little wider).
    inputs.files(
        repoRoot.asFileTree.matching {
            include("*/src/**", "tools/*/**", "build-logic/**", "native/**", "licences/**", "*.kts", "gradle/libs.versions.toml")
            exclude("**/build/**", "**/.gradle/**", "**/.idea/**", "**/.kotlin/**", "docs/**", "**/*.md")
        },
    ).withPropertyName("scannedFiles").withPathSensitivity(PathSensitivity.RELATIVE)
}
