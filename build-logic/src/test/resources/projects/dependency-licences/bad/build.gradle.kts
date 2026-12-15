plugins { id("photopher.edition-checks") }

editionChecks {
    edition.set("standard")
    allowedSpdxFile.set(file("allowed.txt"))
    normalizerFile.set(file("normalizer.json"))
    licenceReportFile.set(file("report.json"))
}
