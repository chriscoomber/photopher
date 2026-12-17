package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The theme rules on made-up source files placed at made-up paths in a temp folder. The example colours are
 * written so that this file does not match the other source rules itself.
 */
class ThemeRulesTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    private static final String THEME = "ui/src/main/kotlin/photopher/ui/theme/Example.kt";
    private static final String KIT = "ui/src/main/kotlin/photopher/ui/kit/Example.kt";
    private static final String SCREEN = "ui/src/main/kotlin/photopher/ui/welcome/Example.kt";

    @TempDir
    Path temp;

    /** What the theme rules find in a file with [source] at [relativePath] under the temp folder. */
    private List<String> matchesIn(String relativePath, String source) throws IOException {
        Path file = temp.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
        return ThemeRule.findMatches(temp, file);
    }

    @Test
    @DisplayName("flags a colour written outside the theme package")
    void flagsAColourWrittenOutsideTheThemePackage() throws IOException {
        assertFalse(matchesIn(SCREEN, "val c = Color(0xFF1A56B8)\n").isEmpty());
        assertFalse(matchesIn(SCREEN, "val c = Color(red = 10, green = 20, blue = 30)\n").isEmpty());
        assertFalse(matchesIn(SCREEN, "val c = Color(255)\n").isEmpty());
    }

    @Test
    @DisplayName("allows colours inside the theme package")
    void allowsColoursInsideTheThemePackage() throws IOException {
        assertEquals(List.of(), matchesIn(THEME, "val c = Color(0xFF1A56B8)\nval d = Color.White\n"));
    }

    @Test
    @DisplayName("flags a colour written inside the kit package")
    void flagsAColourWrittenInsideTheKitPackage() throws IOException {
        assertFalse(matchesIn(KIT, "val c = Color(0xFF1A56B8)\n").isEmpty());
    }

    @Test
    @DisplayName("flags a theme folder outside the ui module as not exempt")
    void flagsAThemeFolderOutsideTheUiModuleAsNotExempt() throws IOException {
        assertFalse(matchesIn("core/src/main/kotlin/photopher/core/theme/Example.kt", "val c = Color(0xFF1A56B8)\n").isEmpty());
    }

    @Test
    @DisplayName("flags a named colour constant outside the theme package")
    void flagsANamedColourConstantOutsideTheThemePackage() throws IOException {
        for (String name : List.of("Red", "Blue", "Black", "White", "Gray")) {
            assertFalse(matchesIn(SCREEN, "val c = Color." + name + "\n").isEmpty(), name);
        }
    }

    @Test
    @DisplayName("flags a font size outside the theme package")
    void flagsAFontSizeOutsideTheThemePackage() throws IOException {
        assertFalse(matchesIn(SCREEN, "Text(\"x\", fontSize = 16.sp)\n").isEmpty());
        assertEquals(List.of(), matchesIn(THEME, "val size = 16.sp\n"));
    }

    @Test
    @DisplayName("flags a text style built outside the theme package")
    void flagsATextStyleBuiltOutsideTheThemePackage() throws IOException {
        assertFalse(matchesIn(SCREEN, "val s = TextStyle(fontWeight = FontWeight.Bold)\n").isEmpty());
        assertEquals(List.of(), matchesIn(THEME, "val s = TextStyle(fontWeight = FontWeight.Bold)\n"));
    }

    @Test
    @DisplayName("allows naming the text style type outside the theme package")
    void allowsNamingTheTextStyleTypeOutsideTheThemePackage() throws IOException {
        assertEquals(List.of(), matchesIn(SCREEN, "fun draw(style: TextStyle) = Unit\n"));
    }

    @Test
    @DisplayName("flags a literal size outside the theme and kit packages")
    void flagsALiteralSizeOutsideTheThemeAndKitPackages() throws IOException {
        assertFalse(matchesIn(SCREEN, "Modifier.padding(16.dp)\n").isEmpty());
        assertFalse(matchesIn(SCREEN, "Modifier.width(100.dp)\n").isEmpty());
    }

    @Test
    @DisplayName("allows literal sizes in the theme and kit packages")
    void allowsLiteralSizesInTheThemeAndKitPackages() throws IOException {
        assertEquals(List.of(), matchesIn(THEME, "val tile = 180.dp\n"));
        assertEquals(List.of(), matchesIn(KIT, "Modifier.size(44.dp)\n"));
    }

    @Test
    @DisplayName("allows a zero size anywhere")
    void allowsAZeroSizeAnywhere() throws IOException {
        assertEquals(List.of(), matchesIn(SCREEN, "Modifier.padding(0.dp)\n"));
    }

    @Test
    @DisplayName("matches a pattern written in a comment, as it does on any other line")
    void matchesAPatternWrittenInACommentAsItDoesOnAnyOtherLine() throws IOException {
        assertFalse(matchesIn(SCREEN, "// the tile is 16.dp wide\n").isEmpty());
        assertFalse(matchesIn(SCREEN, "/** Draws Color(0xFF1A56B8) behind it. */\n").isEmpty());
        assertFalse(matchesIn(SCREEN, " * A TextStyle( goes here\n").isEmpty());
    }

    @Test
    @DisplayName("takes prose sizes without the code form")
    void takesProseSizesWithoutTheCodeForm() throws IOException {
        assertEquals(List.of(), matchesIn(SCREEN, "// the tile is 16 dp wide\n"));
    }

    @Test
    @DisplayName("is in scope for a shipped module's main Kotlin and Java source only")
    void isInScopeForAShippedModulesMainKotlinAndJavaSourceOnly() {
        assertTrue(ThemeRule.inScope(Path.of(SCREEN)));
        assertTrue(ThemeRule.inScope(Path.of("app-shared/src/main/kotlin/photopher/app/Example.kt")));
        assertTrue(ThemeRule.inScope(Path.of("platform/src/main/java/photopher/platform/Example.java")));
        assertFalse(ThemeRule.inScope(Path.of("ui/src/test/kotlin/photopher/ui/welcome/Example.kt")));
        assertFalse(ThemeRule.inScope(Path.of("ui/src/main/composeResources/values/strings.xml")));
        assertFalse(ThemeRule.inScope(Path.of("tools/perf-report/src/main/kotlin/photopher/tools/Example.kt")));
    }

    @Test
    @DisplayName("reports each match with its file and line")
    void reportsEachMatchWithItsFileAndLine() throws IOException {
        List<String> found = matchesIn(SCREEN, "val ok = 1\nModifier.padding(16.dp)\n");
        assertEquals(1, found.size());
        assertTrue(found.get(0).startsWith(SCREEN + ":2:"), found.get(0));
    }

    @Test
    @DisplayName("passes on the shipped source")
    void passesOnTheShippedSource() {
        List<String> problems = new ArrayList<>();
        for (Path file : FirstPartyFiles.under(ROOT)) {
            if (ThemeRule.inScope(ROOT.relativize(file))) problems.addAll(ThemeRule.findMatches(ROOT, file));
        }
        assertEquals(List.of(), problems, "colours, text styles or sizes written outside the theme");
    }
}
