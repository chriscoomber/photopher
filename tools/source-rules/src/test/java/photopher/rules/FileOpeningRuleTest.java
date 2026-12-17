package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The named owners of the file-opening rule. */
class FileOpeningRuleTest {
    private static final String SYSTEM_LIBRARIES = "platform/src/main/kotlin/photopher/platform/windows/SystemLibraries.kt";

    @Test
    @DisplayName("allows system library lookups in the Windows system libraries file")
    void allowsSystemLibraryLookupsInTheWindowsSystemLibrariesFile() {
        assertTrue(FileOpeningRule.isAllowedOwner(Path.of(SYSTEM_LIBRARIES)));
        // The lookup is what the rule's pattern finds there, which is why the file is a named owner.
        assertTrue(Rules.matchesAny(Rules.FILE_OPENING, "SymbolLookup.libraryLookup(\"kernel32\", arena)"));
    }

    @Test
    @DisplayName("gives the Windows system libraries file its reason")
    void givesTheWindowsSystemLibrariesFileItsReason() {
        assertEquals(
                "loads Windows system libraries for drive details and known folders; neither call opens a user file",
                FileOpeningRule.ALLOWED_OWNERS.get(SYSTEM_LIBRARIES));
    }

    @Test
    @DisplayName("does not allow other files beside it to look up system libraries")
    void doesNotAllowOtherFilesBesideItToLookUpSystemLibraries() {
        assertFalse(FileOpeningRule.isAllowedOwner(Path.of("platform/src/main/kotlin/photopher/platform/windows/WindowsDrives.kt")));
        assertFalse(FileOpeningRule.isAllowedOwner(Path.of("platform/src/main/kotlin/photopher/platform/windows/WindowsKnownFolders.kt")));
    }

    @Test
    @DisplayName("allows the user32 lookup and the instance files, and nothing else in the platform's other folders")
    void allowsTheUser32LookupAndTheInstanceFiles() {
        assertTrue(FileOpeningRule.isAllowedOwner(Path.of("platform/src/main/kotlin/photopher/platform/windows/User32.kt")));
        assertTrue(FileOpeningRule.isAllowedOwner(Path.of("platform/src/main/kotlin/photopher/platform/instance/SingleInstance.kt")));
        assertFalse(FileOpeningRule.isAllowedOwner(Path.of("platform/src/main/kotlin/photopher/platform/PlatformPorts.kt")));
        assertFalse(FileOpeningRule.isAllowedOwner(Path.of("platform/src/main/kotlin/photopher/platform/clipboard/AwtClipboard.kt")));
    }
}
