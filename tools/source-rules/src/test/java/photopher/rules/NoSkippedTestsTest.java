package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoSkippedTestsTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    @Test
    @DisplayName("every test function in the repository's test source sets returns Unit, so JUnit runs it")
    void everyTestFunctionInTheRepositorysTestSourceSetsReturnsUnitSoJUnitRunsIt() {
        List<String> problems = new ArrayList<>();
        for (Path file : FirstPartyFiles.under(ROOT)) {
            Path relative = ROOT.relativize(file);
            // This module's own tests write sample tests as text in order to check the rule.
            boolean thisModule = relative.toString().replace('\\', '/').startsWith("tools/source-rules/");
            if (TestReturnsRule.inScope(relative) && !thisModule) problems.addAll(TestReturnsRule.findProblems(ROOT, file));
        }
        assertEquals(List.of(), problems, "tests JUnit would skip without saying so");
    }
}
