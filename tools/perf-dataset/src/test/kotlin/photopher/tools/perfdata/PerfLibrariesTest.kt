package photopher.tools.perfdata

import org.junit.jupiter.api.io.TempDir
import photopher.tools.perfdata.files.ManifestFile
import photopher.tools.perfdata.files.MarkerFile
import photopher.tools.perfdata.files.MarkerRead
import photopher.tools.perfdata.guard.Refusal
import photopher.tools.perfdata.plan.LibraryPlan
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PerfLibrariesTest {
    @TempDir
    lateinit var temp: Path

    private val support by lazy { LibraryTestSupport(temp) }
    private fun mutator() = LibraryMutator(2, {}, support.photoSize)

    @Test
    fun `prepares a new library with its marker, manifest and files`() {
        val ready = support.ready()
        assertEquals(40, ready.made)
        assertEquals(0, ready.restored)
        assertEquals(40, ready.library.manifest.size)
        assertEquals(40, support.snapshot(ready.library).size)
        assertTrue(Files.isDirectory(ready.library.runsDir))
        val marker = assertIs<MarkerRead.Found>(MarkerFile.read(support.target)).marker
        assertTrue(marker.finished && marker.count == 40 && marker.seed == 1L && marker.generatorVersion == LibraryPlan.GENERATOR_VERSION)
        assertEquals(ready.library.manifest, ManifestFile.read(support.target.resolve(ManifestFile.NAME)))
        for (entry in ready.library.manifest) {
            assertEquals(entry.sizeBytes, Files.size(ready.library.libraryDir.resolve(entry.relativePath)), entry.relativePath)
            assertEquals(entry.modifiedAtMillis, Files.getLastModifiedTime(ready.library.libraryDir.resolve(entry.relativePath)).toMillis())
        }
        assertTrue(Files.walk(support.target).use { s -> s.noneMatch { it.fileName.toString().endsWith(".part") } })
    }

    @Test
    fun `a second prepare reuses the library and writes nothing`() {
        val first = support.ready()
        val before = support.snapshot(first.library)
        val second = support.ready()
        assertEquals(before, support.snapshot(second.library))
        assertEquals(first.library.manifest, second.library.manifest)
    }

    @Test
    fun `a reuse with no rounds and no damage counts nothing made and nothing restored`() {
        support.ready()
        val second = support.ready()
        assertEquals(0, second.made)
        assertEquals(0, second.restored)
    }

    @Test
    fun `a missing file is made again on reuse`() {
        val first = support.ready()
        val entry = first.library.manifest[5]
        val file = first.library.libraryDir.resolve(entry.relativePath)
        val original = Files.readAllBytes(file)
        Files.delete(file)
        val second = support.ready()
        assertEquals(1, second.made)
        assertContentEquals(original, Files.readAllBytes(file))
    }

    @Test
    fun `a file of the wrong size is made again on reuse`() {
        val first = support.ready()
        val file = first.library.libraryDir.resolve(first.library.manifest[3].relativePath)
        val original = Files.readAllBytes(file)
        Files.write(file, original.copyOf(original.size / 2))
        val second = support.ready()
        assertEquals(1, second.made)
        assertContentEquals(original, Files.readAllBytes(file))
    }

    @Test
    fun `an interrupted generation picks up where it stopped`() {
        val first = support.ready()
        val before = support.bytes(first.library)
        // Looks like a run that stopped: the marker says unfinished, a few files are gone, a part file is left over.
        MarkerFile.write(support.target, (MarkerFile.read(support.target) as MarkerRead.Found).marker.copy(finished = false))
        val gone = first.library.manifest.take(7).map { first.library.libraryDir.resolve(it.relativePath) }
        gone.forEach { Files.delete(it) }
        Files.writeString(first.library.libraryDir.resolve("leftover.part"), "half")
        val second = support.ready()
        assertEquals(7, second.made)
        assertEquals(before, support.bytes(second.library).filterKeys { it != "leftover.part" })
        assertTrue((MarkerFile.read(support.target) as MarkerRead.Found).marker.finished)
    }

    @Test
    fun `a library made with another seed is made again in place and the runs folder is kept`() {
        val first = support.ready(seed = 1)
        val firstNames = support.snapshot(first.library).keys
        val kept = first.library.runsDir.resolve("earlier-run.txt").also { Files.writeString(it, "keep me") }
        val second = support.ready(seed = 2)
        assertEquals(40, second.made)
        assertEquals("keep me", Files.readString(kept))
        assertTrue(support.snapshot(second.library).keys != firstNames)
        assertEquals(2L, (MarkerFile.read(support.target) as MarkerRead.Found).marker.seed)
    }

    @Test
    fun `a refused target is left untouched`() {
        val inside = support.repo.resolve("perf")
        val result = PerfLibraries(support.repo, support.noAttributes, { null }, 2, {}, support.photoSize).prepare(LibraryRequest(inside, 10, 1))
        assertIs<Refusal.InsideRepository>(assertIs<PrepareResult.Refused>(result).refusal)
        assertTrue(!Files.exists(inside))
    }

    @Test
    fun `preparing after a mutation puts every touched file back exactly and clears the rounds`() {
        val first = support.ready()
        val before = support.bytes(first.library)
        val beforeSnapshot = support.snapshot(first.library)
        mutator().mutate(first.library, 25.0)
        mutator().mutate(first.library, 25.0)
        assertTrue(support.bytes(first.library) != before)
        val second = support.ready()
        assertEquals(before, support.bytes(second.library))
        assertEquals(beforeSnapshot, support.snapshot(second.library))
        assertTrue((MarkerFile.read(support.target) as MarkerRead.Found).marker.rounds.isEmpty())
    }

    @Test
    fun `a changed HEIC of the same size is put back on reuse`() {
        val first = support.ready(count = 400)
        val before = support.bytes(first.library)
        val sizesBefore = support.snapshot(first.library)
        mutator().mutate(first.library, 50.0)
        val after = support.bytes(first.library)
        val sizesAfter = support.snapshot(first.library)
        val sameSizeHeic = before.keys.filter { it.endsWith(".HEIC") && after[it] != null && after[it] != before[it] && sizesAfter[it]!!.first == sizesBefore[it]!!.first }
        assertTrue(sameSizeHeic.isNotEmpty(), "the round changed no HEIC")
        support.ready(count = 400)
        assertEquals(before, support.bytes(first.library))
    }

    @Test
    fun `files put back are counted as restored and not as made`() {
        val first = support.ready()
        val summary = mutator().mutate(first.library, 25.0)
        val second = support.ready()
        assertEquals(summary.changed + summary.replaced + summary.deleted, second.restored)
        assertEquals(0, second.made)
    }

    @Test
    fun `a restored file has its old fingerprint`() {
        val first = support.ready()
        val before = support.snapshot(first.library)
        mutator().mutate(first.library, 25.0)
        val second = support.ready()
        assertEquals(before, support.snapshot(second.library))
    }

    @Test
    fun `finding an existing library writes nothing`() {
        val first = support.ready()
        val before = support.bytes(first.library)
        val markerBefore = Files.readAllBytes(support.target.resolve(MarkerFile.NAME)).toList()
        val found = assertIs<ExistingResult.Found>(support.libraries().existing(support.request()))
        assertEquals(first.library.manifest, found.library.manifest)
        assertEquals(before, support.bytes(found.library))
        assertEquals(markerBefore, Files.readAllBytes(support.target.resolve(MarkerFile.NAME)).toList())
    }

    @Test
    fun `finding a library made with another count is not matching and says why`() {
        support.ready()
        val reason = assertIs<ExistingResult.NotMatching>(support.libraries().existing(support.request(count = 41))).reason
        assertTrue("40" in reason && "41" in reason, reason)
        assertTrue("seed" in assertIs<ExistingResult.NotMatching>(support.libraries().existing(support.request(seed = 9))).reason)
    }

    @Test
    fun `hidden folders are made hidden`() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val ready = support.ready(count = 600)
        val hidden = ready.library.manifest.map { it.relativePath }.filter { "/.thumbnails/" in it }.map { it.substringBeforeLast('/') }.toSet()
        assertTrue(hidden.isNotEmpty())
        for (folder in hidden) assertEquals(true, Files.getAttribute(ready.library.libraryDir.resolve(folder), "dos:hidden"), folder)
    }
}
