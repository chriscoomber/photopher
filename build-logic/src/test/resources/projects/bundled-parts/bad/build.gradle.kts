plugins { id("photopher.edition-checks") }

editionChecks {
    edition.set("standard")
    partsFile.set(file("parts.json"))
    allowedSpdxFile.set(file("allowed.txt"))
    bundledFilesDir.set(layout.projectDirectory.dir("bundled-files"))
}
