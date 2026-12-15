import photopher.build.*

/*
 * The build checks that guard what an edition ships (licences, bundled parts, native file set,
 * edition contents). The edition plugin applies this one and points the extension at the real
 * build; each task is a thin wrapper over a rule class with unit tests.
 */
plugins {
    id("lifecycle-base")
}

val checks = extensions.create<EditionChecksExtension>("editionChecks")
val licencesDir = rootProject.layout.projectDirectory.dir("licences")
checks.partsFile.convention(licencesDir.file("bundled-parts.json"))
checks.allowedSpdxFile.convention(licencesDir.file("allowed-spdx.txt"))
checks.normalizerFile.convention(licencesDir.file("licence-normalizer.json"))
checks.noticeFile.convention(layout.buildDirectory.file("third-party/THIRD-PARTY-NOTICES.txt"))

val checkDependencyLicences = tasks.register<CheckDependencyLicencesTask>("checkDependencyLicences") {
    reportFile.set(checks.licenceReportFile)
    normalizerFile.set(checks.normalizerFile)
    allowedSpdxFile.set(checks.allowedSpdxFile)
}
val checkBundledParts = tasks.register<CheckBundledPartsTask>("checkBundledParts") {
    edition.set(checks.edition)
    partsFile.set(checks.partsFile)
    allowedSpdxFile.set(checks.allowedSpdxFile)
    bundledFilesDir.set(checks.bundledFilesDir)
    ownClasspath.from(checks.ownClasspath)
}
val checkNativeFileSet = tasks.register<CheckNativeFileSetTask>("checkNativeFileSet") {
    edition.set(checks.edition)
    partsFile.set(checks.partsFile)
    nativesDir.set(checks.bundledFilesDir.dir("windows/natives"))
}
val checkEditionContents = tasks.register<CheckEditionContentsTask>("checkEditionContents") {
    projectPaths.set(checks.classpathProjectPaths)
    artifactGroups.set(checks.classpathArtifactGroups)
    runtimeClasspath.from(checks.runtimeClasspath)
    bundledFilesDir.set(checks.bundledFilesDir)
}
val checkSkikoVersion = tasks.register<CheckSkikoVersionTask>("checkSkikoVersion") {
    requests.set(checks.skikoRequests)
    pinnedVersion.set(checks.pinnedSkikoVersion)
}
tasks.register<WriteThirdPartyNoticeTask>("writeThirdPartyNotice") {
    edition.set(checks.edition)
    reportFile.set(checks.licenceReportFile)
    partsFile.set(checks.partsFile)
    noticeFile.set(checks.noticeFile)
}

tasks.named("check") {
    dependsOn(checkDependencyLicences, checkBundledParts, checkNativeFileSet, checkSkikoVersion)
    // Only the standard edition must be free of AI parts; the AI edition has them on purpose.
    dependsOn(checks.edition.map { if (it == "standard") listOf(checkEditionContents) else emptyList() })
}
