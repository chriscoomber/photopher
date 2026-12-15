package photopher.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The patterns behind the source rules, and the scan that applies them to a file. */
final class Rules {
    /** Network types and calls: first-party code must have none (the app is offline). */
    static final List<Pattern> NETWORK = List.of(
            Pattern.compile("\\b(Socket|ServerSocket|DatagramSocket|MulticastSocket|SocketImpl|URLConnection"
                    + "|HttpURLConnection|HttpsURLConnection|JarURLConnection|HttpClient|SocketChannel"
                    + "|ServerSocketChannel|DatagramChannel|AsynchronousSocketChannel"
                    + "|AsynchronousServerSocketChannel)\\b"),
            Pattern.compile("\\bjava\\.net\\.http\\b"),
            Pattern.compile("\\.openConnection\\s*\\("));

    /** Requirement, UX and feature IDs: they belong in documents, never in code. */
    static final List<Pattern> TRACEABILITY_IDS = List.of(
            Pattern.compile("\\bREQ-[A-Z]+(-[A-Z]+)*-\\d{2}\\b"),
            Pattern.compile("\\bOQ-\\d{2}\\b"),
            Pattern.compile("\\bUX-\\d{2}\\b"),
            Pattern.compile("\\b[SDMTQ]-\\d{2}\\b"),
            Pattern.compile("\\bV-[DTU]\\d{2}\\b"),
            Pattern.compile("(?<![\\w.#])F\\d{2}\\b"));

    private Rules() {}

    /** True when any of [patterns] matches somewhere in [line]. */
    static boolean matchesAny(List<Pattern> patterns, String line) {
        return patterns.stream().anyMatch(pattern -> pattern.matcher(line).find());
    }

    /** Each match in [file] as {@code path:line: matched text}. */
    static List<String> findMatches(Path root, Path file, List<Pattern> patterns) {
        List<String> found = new ArrayList<>();
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (int i = 0; i < lines.size(); i++) {
            for (Pattern pattern : patterns) {
                Matcher matcher = pattern.matcher(lines.get(i));
                while (matcher.find()) {
                    found.add(root.relativize(file).toString().replace('\\', '/') + ":" + (i + 1) + ": " + matcher.group());
                }
            }
        }
        return found;
    }
}
