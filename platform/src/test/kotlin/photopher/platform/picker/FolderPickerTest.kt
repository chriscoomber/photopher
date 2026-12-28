package photopher.platform.picker

import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FolderPickerTest {
    private val here: Path = Paths.get("").toAbsolutePath()

    @Test
    fun `an absolute path from the picker is the folder, normalised`() {
        val text = here.resolve("Pictures").resolve(".").resolve("Holidays").toString()
        assertEquals(here.resolve("Pictures").resolve("Holidays"), FileKitFolderPicker.folderFrom(text))
    }

    @Test
    fun `a relative path from the picker is no folder`() {
        assertNull(FileKitFolderPicker.folderFrom("Pictures"))
    }

    @Test
    fun `a shell place that is not on a drive is no folder`() {
        assertNull(FileKitFolderPicker.folderFrom("::{20D04FE0-3AEA-1069-A2D8-08002B30309D}"))
    }

    @Test
    fun `an empty answer from the picker is no folder`() {
        assertNull(FileKitFolderPicker.folderFrom(""))
    }

    @Test
    fun `the stand-in picker picks nothing`() {
        assertNull(runBlocking { NoFolderPicker.pickFolder() })
    }
}
