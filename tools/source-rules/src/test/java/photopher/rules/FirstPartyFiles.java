package photopher.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Finds the repository's own source files: the ones the source rules scan. Generated code, build
 * output, tool settings, documents and anything under {@code docs/} or {@code .claude/} are never first-party.
 */
final class FirstPartyFiles {
    private static final Set<String> EXTENSIONS =
            Set.of("kt", "kts", "java", "sq", "xml", "py", "json", "cmake", "toml", "properties");
    private static final Set<String> NEVER_FOLDERS = Set.of(".gradle", ".idea", ".git", ".kotlin");
    private static final Set<String> TOP_LEVEL_SOURCE_ROOTS = Set.of("build-logic", "tools", "native", "licences");

    private FirstPartyFiles() {}

    /** Every first-party file under {@code repoRoot}. */
    static List<Path> under(Path repoRoot) {
        try (Stream<Path> all = Files.walk(repoRoot)) {
            return all.filter(Files::isRegularFile)
                    .filter(file -> isFirstParty(repoRoot.relativize(file)))
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Decides by the path relative to the repository root, with no file access, so it can be tested.
     * A folder named {@code build} is Gradle output unless a {@code src} folder is above it (the
     * package {@code photopher.build} in build-logic is source).
     */
    static boolean isFirstParty(Path relative) {
        String name = relative.getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot < 0 || !EXTENSIONS.contains(name.substring(dot + 1))) return false;
        String first = relative.getName(0).toString();
        if (relative.getNameCount() > 1 && (first.equals("docs") || first.equals(".claude"))) return false;
        boolean underSrc = false;
        for (int i = 0; i < relative.getNameCount() - 1; i++) {
            String folder = relative.getName(i).toString();
            if (NEVER_FOLDERS.contains(folder)) return false;
            if (folder.equals("build") && !underSrc) return false;
            if (folder.equals("src")) underSrc = true;
        }
        if (relative.getNameCount() == 1) return true;
        if (first.equals("gradle")) return relative.toString().replace('\\', '/').equals("gradle/libs.versions.toml");
        if (TOP_LEVEL_SOURCE_ROOTS.contains(first)) return true;
        // A module: its own build file or anything under its source folder.
        return relative.getName(1).toString().equals("src")
                || (relative.getNameCount() == 2 && name.equals("build.gradle.kts"));
    }
}
