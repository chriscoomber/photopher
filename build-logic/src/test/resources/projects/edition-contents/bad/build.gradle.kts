plugins { id("photopher.edition-checks") }

editionChecks {
    edition.set("standard")
    bundledFilesDir.set(layout.projectDirectory.dir("bundled-files"))
}
