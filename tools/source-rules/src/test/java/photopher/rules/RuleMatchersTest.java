package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The matchers and the file selection, on made-up text. Example IDs are built by concatenation so this file does not match itself. */
class RuleMatchersTest {
    @Test
    void theNetworkRuleMatchesSocketUrlConnectionAndHttpClientTypes() {
        for (String text : List.of("val s = Socket()", "HttpURLConnection c", "import java.net.http.HttpClient",
                "url.openConnection()", "ServerSocketChannel.open()")) {
            assertTrue(Rules.matchesAny(Rules.NETWORK, text), text);
        }
    }

    @Test
    void theNetworkRuleIgnoresUriAndFilePaths() {
        for (String text : List.of("val u = URI.create(\"file:///x\")", "Paths.get(\"C:/net/http\")",
                "val socketLikeName = 1", "Files.newInputStream(path)")) {
            assertFalse(Rules.matchesAny(Rules.NETWORK, text), text);
        }
    }

    @Test
    void theIdRuleMatchesEachKindOfId() {
        for (String text : List.of("REQ" + "-SCAN-01", "REQ" + "-NFR-PERF-12", "OQ" + "-03", "UX" + "-07", "S" + "-12",
                "D" + "-01", "M" + "-04", "T" + "-02", "Q" + "-09", "V" + "-D14", "V" + "-T01", "V" + "-U02", "F" + "00",
                "see F" + "17 for more")) {
            assertTrue(Rules.matchesAny(Rules.TRACEABILITY_IDS, text), text);
        }
    }

    @Test
    void theIdRuleIgnoresKeyNamesHexNumbersAndDates() {
        for (String text : List.of("Key.F11", "0xFF00", "2026-12-15", "val x = 0xF1", "ISO-8601", "UTF-16", "SHA-256", "x.F11")) {
            assertFalse(Rules.matchesAny(Rules.TRACEABILITY_IDS, text), text);
        }
    }

    @Test
    void theFileSelectionTakesModuleSourcesAndBuildFilesButNotBuildOutputOrDocs() {
        assertTrue(FirstPartyFiles.isFirstParty(Path.of("core/src/main/kotlin/A.kt")));
        assertTrue(FirstPartyFiles.isFirstParty(Path.of("build.gradle.kts")));
        assertTrue(FirstPartyFiles.isFirstParty(Path.of("gradle/libs.versions.toml")));
        assertTrue(FirstPartyFiles.isFirstParty(Path.of("licences/bundled-parts.json")));
        assertTrue(FirstPartyFiles.isFirstParty(Path.of("tools/clip-export/export.py")));
        assertFalse(FirstPartyFiles.isFirstParty(Path.of("core/build/generated/A.kt")));
        assertFalse(FirstPartyFiles.isFirstParty(Path.of("build-logic/build/classes/A.kt")));
        assertFalse(FirstPartyFiles.isFirstParty(Path.of("docs/example.json")));
        assertFalse(FirstPartyFiles.isFirstParty(Path.of("README.md")));
        assertFalse(FirstPartyFiles.isFirstParty(Path.of("core/build.gradle.kts")));
    }

    @Test
    void theScanOfTheRealRepositoryFindsItsSourceFiles() {
        Path root = Path.of(System.getProperty("photopher.repoRoot"));
        List<Path> files = FirstPartyFiles.under(root);
        assertTrue(files.contains(root.resolve("licences").resolve("bundled-parts.json")), "bundled-parts.json is scanned");
        assertTrue(files.stream().anyMatch(file -> file.endsWith("CatalogDb.kt")), "module sources are scanned");
    }
}
