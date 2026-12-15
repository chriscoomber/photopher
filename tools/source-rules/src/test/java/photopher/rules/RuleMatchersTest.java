package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The matchers and the file selection, on made-up text. Example IDs are built by concatenation so this file does not match itself. */
class RuleMatchersTest {
    @Test
    @DisplayName("the network rule matches socket, URL connection and HTTP client types")
    void theNetworkRuleMatchesSocketUrlConnectionAndHttpClientTypes() {
        for (String text : List.of("val s = Socket()", "HttpURLConnection c", "import java.net.http.HttpClient",
                "url.openConnection()", "ServerSocketChannel.open()")) {
            assertTrue(Rules.matchesAny(Rules.NETWORK, text), text);
        }
    }

    @Test
    @DisplayName("the network rule ignores URI and file paths")
    void theNetworkRuleIgnoresUriAndFilePaths() {
        for (String text : List.of("val u = URI.create(\"file:///x\")", "Paths.get(\"C:/net/http\")",
                "val socketLikeName = 1", "Files.newInputStream(path)")) {
            assertFalse(Rules.matchesAny(Rules.NETWORK, text), text);
        }
    }

    @Test
    @DisplayName("the ID rule matches every prefix in the ID register")
    void theIdRuleMatchesEveryPrefixInTheIdRegister() {
        for (String text : List.of("REQ" + "-SCAN-01", "REQ" + "-NFR-PERF-12", "OQ" + "-03", "UX" + "-07", "S" + "-12",
                "D" + "-01", "M" + "-04", "T" + "-02", "Q" + "-09", "V" + "-D14", "V" + "-T01", "V" + "-U02",
                "C" + "-Metadata", "HQ" + "-05", "CHG" + "-12", "F" + "00", "see F" + "17 for more",
                "ADR" + " 0016", "ADR" + "-0016", "ADR" + "0016", "REQ" + "-SCAN-123")) {
            assertTrue(Rules.matchesAny(Rules.TRACEABILITY_IDS, text), text);
        }
    }

    @Test
    @DisplayName("the ID rule ignores key names, hex numbers and dates")
    void theIdRuleIgnoresKeyNamesHexNumbersAndDates() {
        for (String text : List.of("Key.F11", "x.F11", "VK_F11", "0xFF00", "0xF1", "2026-12-15", "ISO-8601", "UTF-16",
                "SHA-256", "ABC-" + "Def", "the C runtime", "ADR" + " alone", "an ADR", "HLD 3.6")) {
            assertFalse(Rules.matchesAny(Rules.TRACEABILITY_IDS, text), text);
        }
    }

    @Test
    @DisplayName("the file selection takes module sources and build files but not build output or docs")
    void theFileSelectionTakesModuleSourcesAndBuildFilesButNotBuildOutputOrDocs() {
        for (String path : List.of("core/src/main/kotlin/A.kt", "core/build.gradle.kts", "build.gradle.kts",
                "gradle/libs.versions.toml", "licences/bundled-parts.json", "tools/clip-export/export.py",
                "build-logic/src/main/kotlin/photopher/build/CacheKey.kt")) {
            assertTrue(FirstPartyFiles.isFirstParty(Path.of(path)), path);
        }
        for (String path : List.of("core/build/generated/A.kt", "build-logic/build/classes/A.kt", "build/tmp/A.kt",
                "docs/example.json", "README.md", "gradle/wrapper/gradle-wrapper.properties",
                ".claude/settings.local.json")) {
            assertFalse(FirstPartyFiles.isFirstParty(Path.of(path)), path);
        }
    }

    @Test
    @DisplayName("the scan of the real repository finds its source files")
    void theScanOfTheRealRepositoryFindsItsSourceFiles() {
        Path root = Path.of(System.getProperty("photopher.repoRoot"));
        List<Path> files = FirstPartyFiles.under(root);
        assertTrue(files.contains(root.resolve("licences").resolve("bundled-parts.json")), "bundled-parts.json is scanned");
        assertTrue(files.stream().anyMatch(file -> file.endsWith("CatalogDb.kt")), "module sources are scanned");
        assertTrue(files.contains(root.resolve("core").resolve("build.gradle.kts")), "module build files are scanned");
        assertTrue(files.contains(root.resolve("build-logic/src/main/kotlin/photopher/build/CacheKey.kt")),
                "build-logic classes in photopher/build are scanned");
    }
}
