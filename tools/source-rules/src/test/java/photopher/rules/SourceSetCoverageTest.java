package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SourceSetCoverageTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    @Test
    @DisplayName("every source set in the repository is named in the rules' coverage")
    void everySourceSetInTheRepositoryIsNamedInTheRulesCoverage() {
        List<String> unknown = new ArrayList<>();
        for (Path set : SourceSetCoverage.sourceSetsUnder(ROOT)) {
            if (SourceSetCoverage.coverageOf(set).isEmpty()) unknown.add(set.toString().replace('\\', '/'));
        }
        assertEquals(List.of(), unknown, "source sets the rules do not know");
    }

    @Test
    @DisplayName("shipped main sources get every rule and other source sets get the ID and networking rules")
    void shippedMainSourcesGetEveryRuleAndOtherSourceSetsGetTheIdAndNetworkingRules() {
        Set<SourceSetCoverage.Rule> all = Set.of(
                SourceSetCoverage.Rule.NETWORKING, SourceSetCoverage.Rule.IDS, SourceSetCoverage.Rule.FILE_OPENING, SourceSetCoverage.Rule.THEME);
        Set<SourceSetCoverage.Rule> others = Set.of(
                SourceSetCoverage.Rule.NETWORKING, SourceSetCoverage.Rule.IDS, SourceSetCoverage.Rule.TEST_RETURNS);
        assertEquals(Optional.of(all), SourceSetCoverage.coverageOf(Path.of("core/src/main")));
        assertEquals(Optional.of(all), SourceSetCoverage.coverageOf(Path.of("app-ai/src/main")));
        assertEquals(Optional.of(others), SourceSetCoverage.coverageOf(Path.of("core/src/test")));
        assertEquals(Optional.of(others), SourceSetCoverage.coverageOf(Path.of("media/src/fixtureMaker")));
        assertEquals(Optional.of(others), SourceSetCoverage.coverageOf(Path.of("app-standard/src/perfReport")));
        assertEquals(Optional.of(others), SourceSetCoverage.coverageOf(Path.of("tools/two-cores/src/main")));
        assertEquals(Optional.of(others), SourceSetCoverage.coverageOf(Path.of("build-logic/src/main")));
    }

    @Test
    @DisplayName("an unknown module or source set has no coverage")
    void anUnknownModuleOrSourceSetHasNoCoverage() {
        assertTrue(SourceSetCoverage.coverageOf(Path.of("newmodule/src/main")).isEmpty());
        assertTrue(SourceSetCoverage.coverageOf(Path.of("core/src/surprise")).isEmpty());
        assertTrue(SourceSetCoverage.coverageOf(Path.of("tools/unknown-tool/src/main")).isEmpty());
    }

    @Test
    @DisplayName("covers the ui test source set")
    void coversTheUiTestSourceSet() {
        Set<SourceSetCoverage.Rule> others = Set.of(
                SourceSetCoverage.Rule.NETWORKING, SourceSetCoverage.Rule.IDS, SourceSetCoverage.Rule.TEST_RETURNS);
        assertEquals(Optional.of(others), SourceSetCoverage.coverageOf(Path.of("ui/src/uiTest")));
    }

    @Test
    @DisplayName("applies the theme rules to every shipped main source set")
    void appliesTheThemeRulesToEveryShippedMainSourceSet() {
        for (String module : FileOpeningRule.SHIPPED_MODULES) {
            Optional<Set<SourceSetCoverage.Rule>> main = SourceSetCoverage.coverageOf(Path.of(module + "/src/main"));
            assertTrue(main.orElseThrow().contains(SourceSetCoverage.Rule.THEME), module + " main");
            Optional<Set<SourceSetCoverage.Rule>> test = SourceSetCoverage.coverageOf(Path.of(module + "/src/test"));
            assertFalse(test.orElseThrow().contains(SourceSetCoverage.Rule.THEME), module + " test");
        }
    }
}
