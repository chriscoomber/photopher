package photopher.rules;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The rule that keeps design values in the theme: colours, font sizes and text styles are written only in the
 * theme package, and literal sizes only in the theme and kit packages. Everything else asks the theme.
 *
 * Like every other rule it matches raw lines, comments included, so prose must write "16 dp", not the code form.
 */
final class ThemeRule {
    private static final String THEME_PACKAGE = "ui/src/main/kotlin/photopher/ui/theme/";
    private static final String KIT_PACKAGE = "ui/src/main/kotlin/photopher/ui/kit/";

    private ThemeRule() {}

    /** True when [relative] (to the repository root) is a shipped module's main Kotlin or Java source. */
    static boolean inScope(Path relative) {
        return FileOpeningRule.inScope(relative);
    }

    /**
     * Each theme-rule match in [file] as {@code path:line: matched text}, after the exemptions for the file's
     * path relative to [root].
     */
    static List<String> findMatches(Path root, Path file) {
        String relative = root.relativize(file).toString().replace('\\', '/');
        if (relative.startsWith(THEME_PACKAGE)) return List.of();
        List<Pattern> patterns = new ArrayList<>();
        patterns.addAll(Rules.THEME_COLOURS);
        patterns.addAll(Rules.THEME_FONT_SIZES);
        patterns.addAll(Rules.THEME_TEXT_STYLES);
        if (!relative.startsWith(KIT_PACKAGE)) patterns.addAll(Rules.THEME_LITERAL_SIZES);
        return Rules.findMatches(root, file, patterns);
    }
}
