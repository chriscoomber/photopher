package photopher.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rule that keeps tests from being silently skipped. JUnit 5 does not run a {@code @Test} function whose
 * return type is not Unit (void in Java), and it says nothing about it.
 *
 * <p>Kotlin tests must therefore have a block body, or an expression body that is known to be Unit: {@code = runTest { }}, {@code = runDesktopComposeUiTest(...) { }},
 * {@code = runBlocking<Unit> { }}, or any body after an explicit {@code : Unit}. A bare {@code = runBlocking { }} is flagged
 * even though many end in an assertion, because its type is whatever the last line returns and nothing here can see
 * types. Any other expression body, and any other declared return type, is flagged. Java tests must be {@code void}.
 *
 * <p>The scan reads the text, not the syntax tree, so it looks at the {@code @Test} annotation and the declaration that
 * follows it. Only {@code @Test} is looked at: the other test annotations are not used in the repository.
 */
final class TestReturnsRule {
    /** {@code @Test}, then any other annotations (with simple arguments), up to the start of the declaration. */
    private static final String ANNOTATIONS = "@(?:[\\w.]+\\.)?Test\\b(?:\\s*@[\\w.]+(?:\\([^)]*\\))?)*\\s*";

    private static final Pattern KOTLIN_FUNCTION = Pattern.compile(
            ANNOTATIONS + "(?:(?:public|internal|private|protected)\\s+)?fun\\s+(?:<[^>]*>\\s*)?(`[^`]*`|\\w+)\\s*\\(");

    private static final Pattern JAVA_METHOD = Pattern.compile(
            ANNOTATIONS + "(?:(?:public|protected|private|static|final|synchronized)\\s+)*([\\w<>\\[\\].?, ]+?)\\s+(\\w+)\\s*\\(");

    /** Expression bodies that are Unit: a test run (Unit on the JVM) or a blocking run that says so. */
    private static final Pattern UNIT_EXPRESSION_BODY = Pattern.compile("^(runTest\\b|runDesktopComposeUiTest\\b|runBlocking\\s*<\\s*Unit\\s*>)");

    private TestReturnsRule() {}

    /** True when [relative] (to the repository root) is Kotlin or Java in a source set that is not a shipped main set. */
    static boolean inScope(Path relative) {
        String name = relative.getFileName().toString();
        if (!(name.endsWith(".kt") || name.endsWith(".java"))) return false;
        for (int i = 0; i < relative.getNameCount(); i++) {
            if (!relative.getName(i).toString().equals("src") || i + 1 >= relative.getNameCount()) continue;
            Optional<Set<SourceSetCoverage.Rule>> coverage = SourceSetCoverage.coverageOf(relative.subpath(0, i + 2));
            return coverage.isPresent() && coverage.get().contains(SourceSetCoverage.Rule.TEST_RETURNS);
        }
        return false;
    }

    /** Each test in [file] that JUnit would skip, as {@code path:line: test name and why}. */
    static List<String> findProblems(Path root, Path file) {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String shown = root.relativize(file).toString().replace('\\', '/');
        List<String> found = new ArrayList<>();
        if (file.getFileName().toString().endsWith(".kt")) {
            Matcher matcher = KOTLIN_FUNCTION.matcher(text);
            while (matcher.find()) {
                String problem = kotlinProblem(text, matcher.end());
                if (problem != null) found.add(shown + ":" + lineOf(text, matcher.start(1)) + ": " + matcher.group(1) + " " + problem);
            }
        } else {
            Matcher matcher = JAVA_METHOD.matcher(text);
            while (matcher.find()) {
                if (!matcher.group(1).trim().equals("void")) {
                    found.add(shown + ":" + lineOf(text, matcher.start(2)) + ": " + matcher.group(2) + " returns "
                            + matcher.group(1).trim() + " instead of void");
                }
            }
        }
        return found;
    }

    /** Why the Kotlin test whose parameter list starts at [afterOpenParen] is skipped, or null when it runs. */
    private static String kotlinProblem(String text, int afterOpenParen) {
        int i = afterOpenParen;
        for (int depth = 1; depth > 0 && i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') depth++;
            if (c == ')') depth--;
        }
        String rest = text.substring(i).stripLeading();
        boolean declaredUnit = false;
        if (rest.startsWith(":")) {
            int end = firstOf(rest, '{', '=');
            String type = rest.substring(1, end).trim();
            if (!type.equals("Unit")) return "declares the return type " + type + " instead of Unit";
            declaredUnit = true;
            rest = rest.substring(end);
        }
        if (!rest.startsWith("=")) return null;
        if (declaredUnit) return null;
        String body = rest.substring(1).stripLeading();
        if (UNIT_EXPRESSION_BODY.matcher(body).find()) return null;
        return "has an expression body whose type is not known to be Unit; use a block body or runBlocking<Unit>";
    }

    private static int firstOf(String s, char a, char b) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == a || s.charAt(i) == b) return i;
        return s.length();
    }

    private static int lineOf(String text, int index) {
        int line = 1;
        for (int i = 0; i < index; i++) if (text.charAt(i) == '\n') line++;
        return line;
    }
}
