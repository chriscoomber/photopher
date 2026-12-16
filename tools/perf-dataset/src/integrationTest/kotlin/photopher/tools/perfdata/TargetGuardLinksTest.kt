package photopher.tools.perfdata

import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import photopher.tools.perfdata.guard.Refusal
import photopher.tools.perfdata.guard.TargetGuard
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Real junctions (no special rights needed), a fake repository root and fake OneDrive folders. */
@EnabledOnOs(OS.WINDOWS)
class TargetGuardLinksTest {
    @TempDir
    lateinit var temp: Path

    private val noAttributes = RawAttributeReader { RawAttributesResult.Absent }

    private fun junction(link: Path, to: Path) {
        val exit = ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), to.toString()).redirectErrorStream(true).start().also { it.inputStream.readAllBytes() }.waitFor()
        check(exit == 0) { "could not make a junction" }
    }

    @Test
    fun `a target reached through a junction into the repository is refused`() {
        val repo = Files.createDirectories(temp.resolve("repo"))
        val link = temp.resolve("shortcut").also { junction(it, repo) }
        assertIs<Refusal.InsideRepository>(TargetGuard(repo, noAttributes) { null }.check(link.resolve("perf")))
        assertIs<Refusal.InsideRepository>(TargetGuard(repo, noAttributes) { null }.check(link))
    }

    @Test
    fun `a target reached through a junction into a OneDrive folder is refused`() {
        val repo = Files.createDirectories(temp.resolve("repo"))
        val oneDrive = Files.createDirectories(temp.resolve("OneDrive"))
        val link = temp.resolve("shortcut").also { junction(it, oneDrive) }
        val guard = TargetGuard(repo, noAttributes) { if (it == "OneDrive") oneDrive.toString() else null }
        assertIs<Refusal.SyncedFolder>(guard.check(link.resolve("perf")))
        assertNull(TargetGuard(repo, noAttributes) { null }.check(link.resolve("perf")))
    }

    @Test
    fun `a target whose missing folders lie under a junction into the repository is refused`() {
        val repo = Files.createDirectories(temp.resolve("repo"))
        val link = temp.resolve("shortcut").also { junction(it, repo) }
        assertIs<Refusal.InsideRepository>(TargetGuard(repo, noAttributes) { null }.check(link.resolve("a/b/c/perf")))
    }
}
