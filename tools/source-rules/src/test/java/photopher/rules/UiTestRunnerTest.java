package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UiTestRunnerTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    @Test
    @DisplayName("UI tests use the runner that keeps the app on one thread")
    void uiTestsUseTheRunnerThatKeepsTheAppOnOneThread() {
        List<String> problems = new ArrayList<>();
        for (Path file : FirstPartyFiles.under(ROOT)) {
            // This module's own tests write sample imports as text in order to check the rule.
            boolean thisModule = ROOT.relativize(file).toString().replace('\\', '/').startsWith("tools/source-rules/");
            if (!thisModule) problems.addAll(Rules.findMatches(ROOT, file, Rules.OLD_UI_TEST_RUNNER));
        }
        assertEquals(List.of(), problems, "import the runner from androidx.compose.ui.test.v2 instead");
    }
}
