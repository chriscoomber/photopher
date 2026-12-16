package photopher.tools.perfdata.files

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class MarkerFileTest {
    @TempDir
    lateinit var folder: Path

    @Test
    fun `a marker written is read back the same`() {
        val marker = LibraryMarker(1, -42, 10_000, finished = true, rounds = listOf(RoundRecord(1, 5.0), RoundRecord(2, 0.5)))
        MarkerFile.write(folder, marker)
        assertEquals(MarkerRead.Found(marker), MarkerFile.read(folder))
        val none = marker.copy(finished = false, rounds = emptyList())
        MarkerFile.write(folder, none)
        assertEquals(MarkerRead.Found(none), MarkerFile.read(folder))
    }

    @Test
    fun `a missing marker reads as missing`() {
        assertEquals(MarkerRead.Missing, MarkerFile.read(folder))
    }

    @Test
    fun `a marker that does not parse reads as unreadable`() {
        Files.writeString(folder.resolve(MarkerFile.NAME), "generatorVersion=one\nseed=1\n")
        assertIs<MarkerRead.Unreadable>(MarkerFile.read(folder))
    }

    @Test
    fun `writing leaves no temporary file behind`() {
        MarkerFile.write(folder, LibraryMarker(1, 1, 1, true, emptyList()))
        assertEquals(listOf(MarkerFile.NAME), Files.list(folder).use { s -> s.map { it.fileName.toString() }.toList() })
    }
}
