package photopher.tools.perfdata

import org.junit.jupiter.api.io.TempDir
import photopher.tools.perfdata.files.ManifestFile
import photopher.tools.perfdata.files.MarkerFile
import photopher.tools.perfdata.files.MarkerRead
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LibraryMutatorTest {
    @TempDir
    lateinit var temp: Path

    private val support by lazy { LibraryTestSupport(temp) }
    private fun mutator() = LibraryMutator(2, {}, support.photoSize)

    @Test
    fun `mutating applies a round and records it in the marker`() {
        val library = support.ready().library
        val summary = mutator().mutate(library, 25.0)
        assertEquals(1, summary.round)
        assertEquals(10, summary.changed + summary.replaced + summary.deleted + summary.restored)
        val marker = assertIs<MarkerRead.Found>(MarkerFile.read(support.target)).marker
        assertEquals(listOf(1), marker.rounds.map { it.round })
        assertEquals(25.0, marker.rounds.single().sharePercent)
    }

    @Test
    fun `changed and replaced files get new bytes and times, deleted files are gone`() {
        val library = support.ready().library
        val before = support.snapshot(library)
        val beforeBytes = support.bytes(library)
        val summary = mutator().mutate(library, 25.0)
        val after = support.snapshot(library)
        assertEquals(summary.deleted, before.keys.count { it !in after })
        val changed = after.keys.filter { after[it]!!.second != before[it]!!.second }
        assertEquals(summary.changed + summary.replaced, changed.size)
        val afterBytes = support.bytes(library)
        assertTrue(changed.all { afterBytes[it] != beforeBytes[it] }, "changed files have new bytes")
    }

    @Test
    fun `a second round puts back files the first round deleted`() {
        val library = support.ready().library
        val first = mutator().mutate(library, 25.0)
        val second = mutator().mutate(library, 25.0)
        assertEquals(2, second.round)
        assertEquals(minOf(first.deleted, 10 / 4), second.restored)
        assertEquals(40 - first.deleted - second.deleted + second.restored, support.snapshot(library).size)
    }

    @Test
    fun `mutating leaves the manifest unchanged`() {
        val library = support.ready().library
        val manifest = Files.readAllBytes(support.target.resolve(ManifestFile.NAME)).toList()
        mutator().mutate(library, 25.0)
        assertEquals(manifest, Files.readAllBytes(support.target.resolve(ManifestFile.NAME)).toList())
    }
}
