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

    /**
     * Every prefix in the ID register of {@code CLAUDE.md}, one pattern per kind: IDs belong in
     * documents, never in code. All case-sensitive (IDs are written in upper case).
     */
    static final List<Pattern> TRACEABILITY_IDS = List.of(
            Pattern.compile("\\bREQ-[A-Z]+(-[A-Z]+)*-\\d{2,}\\b"),
            Pattern.compile("\\bOQ-\\d{2,}\\b"),
            Pattern.compile("\\bUX-\\d{2,}\\b"),
            Pattern.compile("\\b[SDMTQ]-\\d{2,}\\b"),
            Pattern.compile("\\bV-[DTU]\\d{2,}\\b"),
            Pattern.compile("\\bC-[A-Z][A-Za-z]+\\b"),
            Pattern.compile("\\bHQ-\\d{2,}\\b"),
            Pattern.compile("\\bCHG-\\d{2,}\\b"),
            Pattern.compile("(?<![\\w.#])F\\d{2,}\\b"),
            Pattern.compile("\\bADR[ -]?\\d{4}\\b"));

    /**
     * Calls that open, read, write or list a file or folder. Shipped main code may use them only inside the
     * file gateway and the owners named in {@code FileOpeningRule}. Existence checks and folder creation open nothing.
     */
    static final List<Pattern> FILE_OPENING = List.of(
            Pattern.compile("\\bFiles\\s*\\.\\s*(newInputStream|newOutputStream|newByteChannel|newBufferedReader|newBufferedWriter"
                    + "|readAllBytes|readAllLines|readString|lines|write|writeString|list|walk|walkFileTree|find"
                    + "|newDirectoryStream|copy)\\b"),
            Pattern.compile("\\b(FileInputStream|FileOutputStream|FileReader|FileWriter|RandomAccessFile)\\b"),
            Pattern.compile("\\b(FileChannel|AsynchronousFileChannel)\\s*\\.\\s*open\\b"),
            Pattern.compile("\\.listFiles\\s*\\("),
            Pattern.compile("\\bData\\s*\\.\\s*makeFromFileName\\b"),
            Pattern.compile("\\bImageIO\\s*\\.\\s*(read|createImageInputStream)\\b"),
            Pattern.compile("\\bImageMetadataReader\\s*\\.\\s*readMetadata\\s*\\((?!\\s*ByteArrayInputStream)"),
            Pattern.compile("\\.createSession\\s*\\("),
            Pattern.compile("\\bSystem\\s*(\\.|::)\\s*load(Library)?\\b"),
            Pattern.compile("\\bSymbolLookup\\s*\\.\\s*libraryLookup\\b"),
            Pattern.compile("\\bJdbcSqliteDriver\\s*\\("),
            Pattern.compile("jdbc:sqlite:"),
            Pattern.compile("\\b(CreateFile[AW]?|FindFirstFile(Ex)?[AW]?|FindNextFile[AW]?|ReadFile(Ex)?)\\b"));

    /**
     * Kotlin's own file extension calls. They share names with stream and collection calls, so they are
     * applied only to a file that imports {@code java.io.File} or anything from {@code kotlin.io.path},
     * or that contains the text {@code java.io.File}.
     */
    static final List<Pattern> KOTLIN_IO_ON_FILES = List.of(
            Pattern.compile("\\.(readBytes|readText|readLines|forEachLine|useLines|reader|bufferedReader|inputStream|outputStream"
                    + "|writeBytes|writeText|appendText|appendBytes|bufferedWriter|printWriter|walk|walkTopDown|walkBottomUp"
                    + "|list|listDirectoryEntries|useDirectoryEntries|forEachDirectoryEntry)\\s*\\("));

    /**
     * Colours written as values: hex or channel constructors and named constants. Only the theme package may
     * write them; everything else asks the theme. Transparent and Unspecified are not design values.
     */
    static final List<Pattern> THEME_COLOURS = List.of(
            Pattern.compile("\\bColor\\s*\\(\\s*(0x|red\\b|\\d)"),
            Pattern.compile("\\bColor\\s*\\.\\s*(Red|Blue|Black|White|Gray|Grey|Green|Yellow|Cyan|Magenta|DarkGray|LightGray)\\b"));

    /** A font size written as a number followed by the scalable-pixel unit. Only the theme package may. */
    static final List<Pattern> THEME_FONT_SIZES =
            List.of(Pattern.compile("(?<![\\w.])\\d[\\d_]*(\\.\\d+)?f?\\.sp\\b"));

    /** A text style built from scratch (naming the type is fine). Only the theme package may. */
    static final List<Pattern> THEME_TEXT_STYLES = List.of(Pattern.compile("\\bTextStyle\\s*\\("));

    /** A size written as a non-zero number followed by the density-independent-pixel unit. Only the theme and kit packages may. */
    static final List<Pattern> THEME_LITERAL_SIZES =
            List.of(Pattern.compile("(?<![\\w.])(?!0+(\\.0+)?f?\\.dp\\b)\\d[\\d_]*(\\.\\d+)?f?\\.dp\\b"));

    /**
     * The first version of Compose's UI test runner. It carries on a coroutine on whatever thread its background work ended
     * on, so the app's window code can run on two threads at once and a test fails now and then. The runner in the
     * {@code v2} package keeps it all on the test's thread, as the app does on the window's. A wildcard import would hide which is used.
     */
    static final List<Pattern> OLD_UI_TEST_RUNNER =
            List.of(Pattern.compile("\\bandroidx\\.compose\\.ui\\.test\\.(run\\w*ComposeUiTest\\b|\\*)"));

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
