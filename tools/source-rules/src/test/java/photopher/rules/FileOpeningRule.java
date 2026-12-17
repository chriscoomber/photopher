package photopher.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The rule that keeps file opening inside the file gateway: shipped main code opens, reads and lists files
 * only through the gateway, apart from the few named owners.
 */
final class FileOpeningRule {
    /** The shipped modules, whose main sources are in scope. */
    static final Set<String> SHIPPED_MODULES =
            Set.of("core", "services", "data", "media", "platform", "ui", "ai", "app-shared", "app-standard", "app-ai");

    /** Path prefix (relative to the repository, with slashes) mapped to why it may open files. The complete list. */
    static final Map<String, String> ALLOWED_OWNERS = allowedOwners();

    private static final Pattern KOTLIN_FILE_IMPORT =
            Pattern.compile("^\\s*import\\s+(java\\.io\\.File\\b|kotlin\\.io\\.path\\b)", Pattern.MULTILINE);

    private FileOpeningRule() {}

    private static Map<String, String> allowedOwners() {
        Map<String, String> owners = new LinkedHashMap<>();
        owners.put("platform/src/main/kotlin/photopher/platform/files/", "the file gateway itself");
        owners.put("platform/src/main/kotlin/photopher/platform/windows/SystemLibraries.kt",
                "loads Windows system libraries for drive details and known folders; neither call opens a user file");
        owners.put("platform/src/main/kotlin/photopher/platform/windows/User32.kt",
                "loads Windows' user32 to hand over the right to come to the front; opens no file");
        owners.put("platform/src/main/kotlin/photopher/platform/instance/",
                "the instance lock and wake files in the app data folder");
        owners.put("data/src/main/", "Photopher's own stores and files in its app data folder");
        owners.put("media/src/main/kotlin/photopher/media/heif/LibheifLoader.kt", "loads the bundled native libraries");
        owners.put("ai/src/main/kotlin/photopher/ai/clip/ClipModel.kt", "opens the bundled model file");
        return Map.copyOf(owners);
    }

    /** True when [relative] (to the repository root) is a shipped module's main Kotlin or Java source. */
    static boolean inScope(Path relative) {
        String text = relative.toString().replace('\\', '/');
        String[] parts = text.split("/");
        if (parts.length < 4 || !SHIPPED_MODULES.contains(parts[0]) || !parts[1].equals("src") || !parts[2].equals("main")) {
            return false;
        }
        return text.endsWith(".kt") || text.endsWith(".java");
    }

    /** True when [relative] is inside one of the named owners. */
    static boolean isAllowedOwner(Path relative) {
        String text = relative.toString().replace('\\', '/');
        return ALLOWED_OWNERS.keySet().stream().anyMatch(text::startsWith);
    }

    /** Each file-opening match in [file] as {@code path:line: matched text}; Kotlin's own calls only where they are about files. */
    static List<String> findMatches(Path root, Path file) {
        List<String> found = new ArrayList<>(Rules.findMatches(root, file, Rules.FILE_OPENING));
        if (usesJavaFiles(file)) found.addAll(Rules.findMatches(root, file, Rules.KOTLIN_IO_ON_FILES));
        return found;
    }

    private static boolean usesJavaFiles(Path file) {
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            return KOTLIN_FILE_IMPORT.matcher(text).find() || text.contains("java.io.File");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
