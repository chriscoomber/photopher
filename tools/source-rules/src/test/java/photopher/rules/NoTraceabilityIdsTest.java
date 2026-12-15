package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoTraceabilityIdsTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    @Test
    @DisplayName("first-party code and test names contain no traceability IDs")
    void firstPartyCodeAndTestNamesContainNoTraceabilityIds() {
        List<String> problems = new ArrayList<>();
        for (Path file : FirstPartyFiles.under(ROOT)) {
            problems.addAll(Rules.findMatches(ROOT, file, Rules.TRACEABILITY_IDS));
        }
        assertEquals(List.of(), problems, "traceability IDs found in first-party files");
    }
}
