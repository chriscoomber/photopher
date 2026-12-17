package photopher.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Which source rules cover which source set. Every source set in the repository must be named here, so a new
 * module or set cannot slip past the rules unnoticed.
 */
final class SourceSetCoverage {
    /** The rules a source set can be covered by. */
    enum Rule { NETWORKING, IDS, FILE_OPENING, THEME, TEST_RETURNS }

    private static final Set<String> TOOLS =
            Set.of("perf-dataset", "perf-report", "source-rules", "two-cores", "photo-texture");
    private static final Set<String> SET_NAMES =
            Set.of("main", "test", "integrationTest", "uiTest", "endToEndTest", "fixtureMaker", "perfReport");

    private SourceSetCoverage() {}

    /**
     * The rules covering the source set at [relativeSourceSet] (for example {@code core/src/main} or
     * {@code tools/two-cores/src/test}); empty when the module or the set name is unknown.
     */
    static Optional<Set<Rule>> coverageOf(Path relativeSourceSet) {
        String[] parts = relativeSourceSet.toString().replace('\\', '/').split("/");
        String module;
        String set;
        if (parts.length == 3 && parts[1].equals("src")) {
            module = parts[0];
            set = parts[2];
        } else if (parts.length == 4 && parts[0].equals("tools") && parts[2].equals("src")) {
            module = "tools/" + parts[1];
            set = parts[3];
        } else {
            return Optional.empty();
        }
        boolean shipped = FileOpeningRule.SHIPPED_MODULES.contains(module);
        boolean tool = module.startsWith("tools/") && TOOLS.contains(module.substring("tools/".length()));
        if (!(shipped || tool || module.equals("build-logic")) || !SET_NAMES.contains(set)) return Optional.empty();
        if (shipped && set.equals("main")) {
            return Optional.of(Set.of(Rule.NETWORKING, Rule.IDS, Rule.FILE_OPENING, Rule.THEME));
        }
        // Tool and build-logic main sets hold no tests, so the skipped-test rule has nothing to find there.
        return Optional.of(Set.of(Rule.NETWORKING, Rule.IDS, Rule.TEST_RETURNS));
    }

    /** Every source set folder (`<module>/src/<set>`, `tools/<module>/src/<set>`) under [repoRoot], relative to it. */
    static List<Path> sourceSetsUnder(Path repoRoot) {
        List<Path> found = new ArrayList<>();
        try (Stream<Path> top = Files.list(repoRoot)) {
            for (Path module : top.filter(Files::isDirectory).toList()) {
                String name = module.getFileName().toString();
                if (name.equals("tools")) {
                    try (Stream<Path> tools = Files.list(module)) {
                        for (Path tool : tools.filter(Files::isDirectory).toList()) addSets(repoRoot, tool, found);
                    }
                } else {
                    addSets(repoRoot, module, found);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return found;
    }

    private static void addSets(Path repoRoot, Path module, List<Path> found) throws IOException {
        Path src = module.resolve("src");
        if (!Files.isDirectory(src)) return;
        try (Stream<Path> sets = Files.list(src)) {
            sets.filter(Files::isDirectory).forEach(set -> found.add(repoRoot.relativize(set)));
        }
    }
}
