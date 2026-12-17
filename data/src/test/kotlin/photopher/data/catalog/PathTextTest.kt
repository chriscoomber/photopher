package photopher.data.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** How the catalog splits path text into folder chains. Pure: no file system. */
class PathTextTest {
    @Test
    fun `the separator is taken from the path itself`() {
        assertEquals('\\', PathText.separatorOf("C:\\Fotos"))
        assertEquals('/', PathText.separatorOf("/home/mum/photos"))
    }

    @Test
    fun `a chain runs from the start folder down to the folder, each step a folder`() {
        assertEquals(
            listOf("C:\\Fotos", "C:\\Fotos\\2020", "C:\\Fotos\\2020\\Trip"),
            PathText.chain("C:\\Fotos", "C:\\Fotos\\2020\\Trip", '\\'),
        )
    }

    @Test
    fun `a chain of the start folder alone is that folder`() {
        assertEquals(listOf("C:\\Fotos"), PathText.chain("C:\\Fotos", "C:\\Fotos", '\\'))
    }

    @Test
    fun `a chain from a drive top starts at the top and keeps its trailing separator`() {
        assertEquals(listOf("C:\\", "C:\\A", "C:\\A\\B"), PathText.chain("C:\\", "C:\\A\\B", '\\'))
    }

    @Test
    fun `a chain keeps the capitals of the folder's own text below the start`() {
        assertEquals(listOf("/Photos", "/Photos/Trip"), PathText.chain("/Photos", "/Photos/Trip", '/'))
    }

    @Test
    fun `the parent of a folder is the text before its last part`() {
        assertEquals("C:\\Fotos", PathText.parentOf("C:\\Fotos\\2020", '\\'))
        assertEquals("/home/mum", PathText.parentOf("/home/mum/photos", '/'))
    }

    @Test
    fun `the parent of a folder at the top of a drive is the drive top`() {
        assertEquals("C:\\", PathText.parentOf("C:\\Fotos", '\\'))
        assertEquals("/", PathText.parentOf("/photos", '/'))
    }

    @Test
    fun `a drive top has no parent`() {
        assertNull(PathText.parentOf("C:\\", '\\'))
        assertNull(PathText.parentOf("/", '/'))
    }
}
