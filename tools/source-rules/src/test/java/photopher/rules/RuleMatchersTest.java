package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    @DisplayName("the file-opening rule matches every listed file API")
    void theFileOpeningRuleMatchesEveryListedFileApi() {
        for (String text : List.of("Files.readAllBytes(p)", "Files . newInputStream(p)", "Files.list(dir)", "Files.walk(dir)",
                "Files.copy(a, b)", "FileInputStream(f)", "RandomAccessFile(f, \"r\")", "FileChannel.open(p)",
                "dir.listFiles()", "Data.makeFromFileName(n)", "ImageIO.read(f)", "ImageMetadataReader.readMetadata(file)",
                "env.createSession(path, o)", "System.load(p)", "System::loadLibrary", "SymbolLookup.libraryLookup(n, a)",
                "JdbcSqliteDriver(url)", "\"jdbc:sqlite:x\"", "CreateFileW(", "FindFirstFileExW", "ReadFile(h)")) {
            assertTrue(Rules.matchesAny(Rules.FILE_OPENING, text), text);
        }
    }

    @Test
    @DisplayName("the file-opening rule ignores existence checks and folder creation")
    void theFileOpeningRuleIgnoresExistenceChecksAndFolderCreation() {
        for (String text : List.of("Files.exists(p)", "Files.isDirectory(p)", "Files.createDirectories(p)", "Files.isRegularFile(p)",
                "Files.deleteIfExists(p)", "Paths.get(\"a\")", "val files = listOf()")) {
            assertFalse(Rules.matchesAny(Rules.FILE_OPENING, text), text);
        }
    }

    @Test
    @DisplayName("the metadata reader on bytes is not file opening")
    void theMetadataReaderOnBytesIsNotFileOpening() {
        assertFalse(Rules.matchesAny(Rules.FILE_OPENING, "ImageMetadataReader.readMetadata(ByteArrayInputStream(bytes))"));
        assertFalse(Rules.matchesAny(Rules.FILE_OPENING, "ImageMetadataReader.readMetadata( ByteArrayInputStream(bytes))"));
    }

    @Test
    @DisplayName("the metadata reader on a file is file opening")
    void theMetadataReaderOnAFileIsFileOpening() {
        assertTrue(Rules.matchesAny(Rules.FILE_OPENING, "ImageMetadataReader.readMetadata(file)"));
    }

    private static List<String> kotlinMatches(String source) throws java.io.IOException {
        Path file = java.nio.file.Files.createTempFile("rule", ".kt");
        try {
            java.nio.file.Files.writeString(file, source);
            return FileOpeningRule.findMatches(file.getParent(), file);
        } finally {
            java.nio.file.Files.deleteIfExists(file);
        }
    }

    @Test
    @DisplayName("Kotlin file calls are matched in a file that imports java.io.File")
    void kotlinFileCallsAreMatchedInAFileThatImportsJavaIoFile() throws Exception {
        assertEquals(1, kotlinMatches("import java.io.File\nval t = f.readText()\n").size());
    }

    @Test
    @DisplayName("Kotlin file calls are matched in a file that imports kotlin.io.path")
    void kotlinFileCallsAreMatchedInAFileThatImportsKotlinIoPath() throws Exception {
        assertEquals(1, kotlinMatches("import kotlin.io.path.readText\nval t = p.readBytes()\n").size());
    }

    @Test
    @DisplayName("stream calls in a file without file imports are not matched")
    void streamCallsInAFileWithoutFileImportsAreNotMatched() throws Exception {
        assertEquals(List.of(), kotlinMatches("val t = stream.reader()\nval l = names.list()\n"));
    }

    @Test
    @DisplayName("only shipped main sources are in the file-opening rule's scope")
    void onlyShippedMainSourcesAreInTheFileOpeningRulesScope() {
        assertTrue(FileOpeningRule.inScope(Path.of("core/src/main/kotlin/A.kt")));
        assertTrue(FileOpeningRule.inScope(Path.of("app-ai/src/main/kotlin/photopher/A.java")));
        assertFalse(FileOpeningRule.inScope(Path.of("core/src/test/kotlin/A.kt")));
        assertFalse(FileOpeningRule.inScope(Path.of("media/src/fixtureMaker/kotlin/A.kt")));
        assertFalse(FileOpeningRule.inScope(Path.of("tools/perf-dataset/src/main/kotlin/A.kt")));
        assertFalse(FileOpeningRule.inScope(Path.of("build-logic/src/main/kotlin/A.kt")));
        assertFalse(FileOpeningRule.inScope(Path.of("core/src/main/resources/a.json")));
    }

    @Test
    @DisplayName("the UI test runner rule matches the first runner and wildcard imports, and not the second runner")
    void theUiTestRunnerRuleMatchesTheFirstRunnerAndWildcardImportsAndNotTheSecondRunner() {
        for (String text : List.of("import androidx.compose.ui.test.runDesktopComposeUiTest", "import androidx.compose.ui.test.runComposeUiTest",
                "androidx.compose.ui.test.runSkikoComposeUiTest {", "import androidx.compose.ui.test.*")) {
            assertTrue(Rules.matchesAny(Rules.OLD_UI_TEST_RUNNER, text), text);
        }
        for (String text : List.of("import androidx.compose.ui.test.v2.runDesktopComposeUiTest", "import androidx.compose.ui.test.DesktopComposeUiTest",
                "import androidx.compose.ui.test.runtimeHelper")) {
            assertFalse(Rules.matchesAny(Rules.OLD_UI_TEST_RUNNER, text), text);
        }
    }
}
