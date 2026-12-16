package photopher.core.place

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PathKeyCoversTest {
    private val backslash = '\\'

    @Test
    fun `a place covers itself`() {
        assertTrue(PathKey("C:\\PHOTOS").covers(PathKey("C:\\PHOTOS"), backslash))
    }

    @Test
    fun `a place covers a folder below it after a separator`() {
        assertTrue(PathKey("C:\\PHOTOS").covers(PathKey("C:\\PHOTOS\\2020\\TRIP"), backslash))
        assertTrue(PathKey("/PHOTOS").covers(PathKey("/PHOTOS/2020"), '/'))
    }

    @Test
    fun `a place does not cover a sibling that only shares its first letters`() {
        assertFalse(PathKey("C:\\PHOTOS").covers(PathKey("C:\\PHOTOS2"), backslash))
        assertFalse(PathKey("C:\\PHOTOS").covers(PathKey("C:\\PHOTOS-OLD\\A"), backslash))
    }

    @Test
    fun `a place does not cover its parent`() {
        assertFalse(PathKey("C:\\PHOTOS\\2020").covers(PathKey("C:\\PHOTOS"), backslash))
        assertFalse(PathKey("C:\\PHOTOS").covers(PathKey("C:\\"), backslash))
    }

    @Test
    fun `a drive top covers everything on it`() {
        assertTrue(PathKey("C:\\").covers(PathKey("C:\\PHOTOS\\A"), backslash))
        assertTrue(PathKey("C:\\").covers(PathKey("C:\\"), backslash))
        assertFalse(PathKey("C:\\").covers(PathKey("D:\\PHOTOS"), backslash))
    }

    @Test
    fun `a place uses the platform separator when none is given`() {
        val sep = File.separatorChar
        assertTrue(PathKey("${sep}PHOTOS").covers(PathKey("${sep}PHOTOS${sep}A")))
        assertFalse(PathKey("${sep}PHOTOS").covers(PathKey("${sep}PHOTOS2")))
    }
}
