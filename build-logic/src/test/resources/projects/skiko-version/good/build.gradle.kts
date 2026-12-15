import photopher.build.SkikoRequest

plugins { id("photopher.edition-checks") }

editionChecks {
    pinnedSkikoVersion.set("0.9.1")
    skikoRequests.set(
        listOf(
            SkikoRequest("project :media", "org.jetbrains.skiko:skiko-awt", "0.9.1", "0.9.1"),
            SkikoRequest("compose-desktop:1.0", "org.jetbrains.skiko:skiko-awt", "0.9.1", "0.9.1"),
        ),
    )
}
