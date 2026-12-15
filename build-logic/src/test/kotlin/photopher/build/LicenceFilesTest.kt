package photopher.build

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class LicenceFilesTest {
    @Test
    fun `reads the licence report in both its single and list forms`() {
        val json = """
            {"dependencies": [
              {"moduleName": "a:b", "moduleVersion": "1", "moduleLicense": "MIT", "moduleLicenseUrl": "https://x/mit"},
              {"moduleName": "c:d", "moduleVersion": "2", "moduleLicenses": [
                 {"moduleLicense": "EPL-2.0", "moduleLicenseUrl": null}, {"moduleLicense": null, "moduleLicenseUrl": "https://x/gpl"}]},
              {"moduleName": "e:f", "moduleVersion": "3"}
            ]}
        """.trimIndent()
        val result = LicenceFiles.licenceReport(json)
        assertEquals(ReportedDependency("a:b", "1", listOf("MIT"), listOf("https://x/mit")), result[0])
        assertEquals(ReportedDependency("c:d", "2", listOf("EPL-2.0"), listOf("https://x/gpl")), result[1])
        assertEquals(ReportedDependency("e:f", "3", emptyList(), emptyList()), result[2])
    }

    @Test
    fun `reads the curated parts and the allowed ids`() {
        val parts = LicenceFiles.bundledParts(
            """[{"path": "natives/a.dll", "editions": ["ai"], "name": "A", "licence": "MIT", "source": "s", "sha256": "ab"}]""",
        )
        assertEquals(BundledPart("natives/a.dll", setOf("ai"), "A", null, "MIT", "s", "ab"), parts.single())
        assertEquals(setOf("MIT", "ISC"), LicenceFiles.allowedSpdx("# comment\nMIT\n\n ISC \n"))
    }

    @Test
    fun `the real curated files parse and every curated licence is allowed`() {
        val root = java.io.File(System.getProperty("photopher.repoRoot"))
        val parts = LicenceFiles.bundledParts(root.resolve("licences/bundled-parts.json").readText())
        val allowed = LicenceFiles.allowedSpdx(root.resolve("licences/allowed-spdx.txt").readText())
        assertEquals(emptyList(), BundledPartsRules.disallowed(parts, "standard", allowed) + BundledPartsRules.disallowed(parts, "ai", allowed))
        LicenceFiles.normalizer(root.resolve("licences/licence-normalizer.json").readText())
    }

    @Test
    fun `the third-party notice lists the dependencies and the edition's parts`() {
        val parts = listOf(
            BundledPart("natives/a.dll", setOf("standard"), "Alpha", "1.2", "MIT", "somewhere", null),
            BundledPart("natives/b.dll", setOf("ai"), "Beta", null, "MIT", "elsewhere", null),
        )
        val text = ThirdPartyNotice.render(listOf(ReportedDependency("x:y", "9", listOf("Apache-2.0"), listOf("https://u"))), parts, "standard")
        kotlin.test.assertTrue("x:y 9" in text && "https://u" in text && "Alpha 1.2" in text)
        kotlin.test.assertFalse("Beta" in text)
    }
}
