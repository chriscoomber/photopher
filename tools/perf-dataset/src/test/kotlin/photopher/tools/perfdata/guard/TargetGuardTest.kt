package photopher.tools.perfdata.guard

import org.junit.jupiter.api.io.TempDir
import photopher.platform.files.RawAttributes
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import photopher.platform.files.WindowsFileAttributes
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class TargetGuardTest {
    @TempDir
    lateinit var temp: Path

    private val noAttributes = RawAttributeReader { RawAttributesResult.Absent }
    private val noEnvironment: (String) -> String? = { null }
    private val repo get() = temp.resolve("repo").also { Files.createDirectories(it) }

    private fun guard(attributes: RawAttributeReader = noAttributes, environment: (String) -> String? = noEnvironment) =
        TargetGuard(repo, attributes, environment)

    @Test
    fun `a target inside the repository is refused`() {
        assertIs<Refusal.InsideRepository>(guard().check(repo.resolve("build/perf")))
        assertIs<Refusal.InsideRepository>(guard().check(repo))
    }

    @Test
    fun `a target that contains the repository is refused`() {
        assertIs<Refusal.ContainsRepository>(guard().check(temp))
    }

    @Test
    fun `a folder next to the repository with a longer name is not inside it`() {
        assertNull(guard().check(temp.resolve("repo-perf")))
    }

    @Test
    fun `a target holding other files is refused and names them`() {
        val target = Files.createDirectories(temp.resolve("target"))
        Files.writeString(target.resolve("holiday.jpg"), "x")
        Files.writeString(target.resolve("a.txt"), "x")
        assertEquals(Refusal.HoldsOtherFiles(listOf("a.txt", "holiday.jpg")), guard().check(target))
    }

    @Test
    fun `a new or empty folder is accepted`() {
        assertNull(guard().check(temp.resolve("not-yet/deeper")))
        assertNull(guard().check(Files.createDirectories(temp.resolve("empty"))))
    }

    @Test
    fun `a folder holding only the generator's own files is accepted`() {
        val target = Files.createDirectories(temp.resolve("target"))
        for (name in listOf("photopher-perf-library.properties", "photopher-perf-library.properties.tmp", "photopher-perf-manifest.tsv")) Files.writeString(target.resolve(name), "x")
        Files.createDirectories(target.resolve("library/a"))
        Files.createDirectories(target.resolve("runs"))
        assertNull(guard().check(target))
    }

    @Test
    fun `a file given as the target is refused`() {
        val file = temp.resolve("file.txt").also { Files.writeString(it, "x") }
        assertEquals(Refusal.NotAFolder, guard().check(file))
    }

    @Test
    fun `a target inside a OneDrive folder named by the environment is refused`() {
        val oneDrive = Files.createDirectories(temp.resolve("OneDrive"))
        val refusal = guard(environment = { if (it == "OneDrive") oneDrive.toString() else null }).check(oneDrive.resolve("perf"))
        assertIs<Refusal.SyncedFolder>(refusal)
        assertNull(guard(environment = { if (it == "OneDrive") oneDrive.toString() else null }).check(temp.resolve("OneDriveNot/perf")))
    }

    @Test
    fun `the OneDrive check ignores case`() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val oneDrive = Files.createDirectories(temp.resolve("OneDrive"))
        val refusal = guard(environment = { if (it == "OneDriveCommercial") oneDrive.toString().uppercase() else null }).check(oneDrive.resolve("perf"))
        assertIs<Refusal.SyncedFolder>(refusal)
    }

    private fun attributesFor(folder: Path, bits: Int, tag: Int) = RawAttributeReader { path ->
        if (path == folder.toAbsolutePath().normalize()) RawAttributesResult.Found(RawAttributes(bits, tag)) else RawAttributesResult.Absent
    }

    @Test
    fun `a target under a cloud-tagged folder is refused`() {
        val synced = Files.createDirectories(temp.resolve("synced"))
        val refusal = guard(attributesFor(synced, WindowsFileAttributes.REPARSE_POINT, 0x9000601A.toInt())).check(synced.resolve("perf"))
        assertIs<Refusal.SyncedFolder>(refusal)
    }

    @Test
    fun `a target under a folder with recall attributes is refused`() {
        val synced = Files.createDirectories(temp.resolve("synced"))
        assertIs<Refusal.SyncedFolder>(guard(attributesFor(synced, WindowsFileAttributes.RECALL_ON_DATA_ACCESS, 0)).check(synced.resolve("perf")))
        assertIs<Refusal.SyncedFolder>(guard(attributesFor(synced, WindowsFileAttributes.RECALL_ON_OPEN, 0)).check(synced.resolve("perf")))
    }

    @Test
    fun `an ancestor whose attributes can't be read is passed over`() {
        val unreadable = RawAttributeReader { RawAttributesResult.Failed("access denied") }
        assertNull(guard(unreadable).check(temp.resolve("target")))
        assertNull(guard(RawAttributeReader { RawAttributesResult.NotSupported }).check(temp.resolve("target")))
    }

    @Test
    fun `a target folder that cannot be listed is refused plainly`() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val locked = Files.createDirectories(temp.resolve("locked"))
        val user = System.getProperty("user.name")
        val denied = ProcessBuilder("icacls", locked.toString(), "/deny", "$user:(RD)").redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        org.junit.jupiter.api.Assumptions.assumeTrue(denied == 0, "this machine does not allow changing a folder's permissions")
        try {
            assertIs<Refusal.Unreadable>(guard().check(locked))
        } finally {
            ProcessBuilder("icacls", locked.toString(), "/remove:d", user).redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        }
    }
}
