package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoFileOpeningOutsideFilesTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    @Test
    @DisplayName("no shipped main source opens a file outside the file gateway and the named owners")
    void noShippedMainSourceOpensAFileOutsideTheFileGatewayAndTheNamedOwners() {
        List<String> problems = new ArrayList<>();
        for (Path file : FirstPartyFiles.under(ROOT)) {
            Path relative = ROOT.relativize(file);
            if (FileOpeningRule.inScope(relative) && !FileOpeningRule.isAllowedOwner(relative)) {
                problems.addAll(FileOpeningRule.findMatches(ROOT, file));
            }
        }
        assertEquals(List.of(), problems, "files opened outside the file gateway");
    }

    @Test
    @DisplayName("every named owner still exists and has a reason")
    void everyNamedOwnerStillExistsAndHasAReason() {
        FileOpeningRule.ALLOWED_OWNERS.forEach((prefix, reason) -> {
            assertFalse(reason.isBlank(), prefix);
            assertTrue(Files.exists(ROOT.resolve(prefix)), prefix + " no longer exists");
        });
    }
}
