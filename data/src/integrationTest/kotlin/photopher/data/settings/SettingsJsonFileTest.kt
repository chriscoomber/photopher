package photopher.data.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.grouping.ShowBy
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsLoad
import photopher.core.settings.Settings
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** The real settings file in a temp folder. */
class SettingsJsonFileTest {
    @TempDir
    lateinit var folder: Path

    private val path by lazy { folder.resolve("settings.json") }
    private val file by lazy { SettingsJsonFile(path, Dispatchers.IO) }

    private fun filesThere(): List<String> = Files.list(folder).use { all -> all.map { it.fileName.toString() }.sorted().toList() }

    @ParameterizedTest
    @EnumSource(ShowBy::class)
    fun `what is saved is what a later start loads`(showBy: ShowBy) = runBlocking<Unit> {
        assertEquals(SaveResult.Ok(Unit), file.save(Settings(showBy)))
        assertEquals(SettingsLoad.Ok(Settings(showBy)), SettingsJsonFile(path, Dispatchers.IO).load())
        assertEquals(listOf("settings.json"), filesThere(), "a temporary file was left behind")
    }

    @Test
    fun `the names in the file are fixed, so older files stay readable`() = runBlocking<Unit> {
        for ((name, showBy) in listOf("folder" to ShowBy.FOLDER, "dateTaken" to ShowBy.DATE_TAKEN, "camera" to ShowBy.CAMERA, "allPhotos" to ShowBy.ALL_PHOTOS)) {
            Files.writeString(path, """{"showBy":"$name"}""")
            assertEquals(SettingsLoad.Ok(Settings(showBy)), file.load())
        }
    }

    @Test
    fun `whether full window mode is explained is kept, and a file from before that choice explains it`() = runBlocking<Unit> {
        file.save(Settings(ShowBy.CAMERA, explainFullWindow = false))
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.CAMERA, explainFullWindow = false)), SettingsJsonFile(path, Dispatchers.IO).load())
        Files.writeString(path, """{"showBy":"camera","explainFullWindow":false}""")
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.CAMERA, explainFullWindow = false)), file.load())
        Files.writeString(path, """{"showBy":"camera"}""")
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.CAMERA, explainFullWindow = true)), file.load())
    }

    @Test
    fun `no file is missing, not damaged, and reading makes none`() = runBlocking<Unit> {
        assertEquals(SettingsLoad.Missing, file.load())
        assertEquals(emptyList(), filesThere())
    }

    @Test
    fun `a setting the file doesn't have gets its default, and one this version doesn't know is ignored`() = runBlocking<Unit> {
        Files.writeString(path, "{}")
        assertEquals(SettingsLoad.Ok(Settings()), file.load())
        Files.writeString(path, """{"showBy":"camera","fromALaterVersion":{"a":[1]}}""")
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.CAMERA)), file.load())
    }

    @ParameterizedTest
    @ValueSource(strings = ["\"moon\"", "null"])
    fun `a choice this version doesn't know gets its default, and the other settings are kept`(choice: String) = runBlocking<Unit> {
        Files.writeString(path, """{"showBy":$choice,"explainFullWindow":false}""")
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.FOLDER, explainFullWindow = false)), file.load())
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   ", "{", "null", "[]", "not json", """{"showBy":"cam""", "\u0000\u0000\u0000\u0000"])
    fun `a file that can't be understood is damaged, is left as it is, and the next save replaces it`(content: String) = runBlocking<Unit> {
        Files.writeString(path, content)
        assertIs<SettingsLoad.Damaged>(file.load())
        assertEquals(content, Files.readString(path))
        assertEquals(SaveResult.Ok(Unit), file.save(Settings(ShowBy.DATE_TAKEN)))
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.DATE_TAKEN)), file.load())
    }

    @Test
    fun `a file that can't be read is damaged, not an exception`() = runBlocking<Unit> {
        // A folder in the file's place: opening it as a file is refused.
        Files.createDirectory(path)
        assertIs<SettingsLoad.Damaged>(file.load())
    }

    @Test
    fun `a save that can't replace the file throws and leaves the old file and no temporary one`() = runBlocking<Unit> {
        file.save(Settings(ShowBy.CAMERA))
        path.toFile().setReadOnly() // Windows refuses to move another file over a read-only one
        try {
            assertFailsWith<IOException> { file.save(Settings(ShowBy.DATE_TAKEN)) }
            assertEquals(SettingsLoad.Ok(Settings(ShowBy.CAMERA)), file.load())
            assertEquals(listOf("settings.json"), filesThere())
        } finally {
            path.toFile().setWritable(true)
        }
    }

    @Test
    fun `a disk with no room gives disk full and leaves the old file`() = runBlocking<Unit> {
        file.save(Settings(ShowBy.CAMERA))
        val full = SettingsJsonFile(
            path, Dispatchers.IO,
            write = { target, bytes -> Files.write(target, bytes.copyOf(3)); throw IOException("no room") },
            freeBytes = { 0 },
        )
        assertEquals(SaveResult.DiskFull, full.save(Settings(ShowBy.DATE_TAKEN)))
        assertEquals(SettingsLoad.Ok(Settings(ShowBy.CAMERA)), file.load())
        assertEquals(listOf("settings.json"), filesThere())
    }

    @Test
    fun `a temporary file left by a run that stopped part-way doesn't matter`() = runBlocking<Unit> {
        Files.writeString(folder.resolve("settings.json.tmp"), "{\"sho")
        assertEquals(SettingsLoad.Missing, file.load())
        assertEquals(SaveResult.Ok(Unit), file.save(Settings(ShowBy.CAMERA)))
        assertEquals(listOf("settings.json"), filesThere())
    }
}
