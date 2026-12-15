package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoNetworkingTest {
    private static final Path ROOT = Path.of(System.getProperty("photopher.repoRoot"));

    @Test
    @DisplayName("first-party code uses no network socket, URL connection or HTTP client type")
    void firstPartyCodeUsesNoNetworkSocketUrlConnectionOrHttpClientType() {
        List<String> problems = new ArrayList<>();
        for (Path file : FirstPartyFiles.under(ROOT)) {
            String name = file.getFileName().toString();
            boolean code = name.endsWith(".kt") || name.endsWith(".java");
            // This module has to name the types in order to look for them.
            boolean thisModule = ROOT.relativize(file).toString().replace('\\', '/').startsWith("tools/source-rules/");
            if (code && !thisModule) problems.addAll(Rules.findMatches(ROOT, file, Rules.NETWORK));
        }
        assertEquals(List.of(), problems, "network types found in first-party code");
    }
}
