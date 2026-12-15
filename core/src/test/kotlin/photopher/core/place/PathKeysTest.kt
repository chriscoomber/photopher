package photopher.core.place

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PathKeysTest {
    private val windows = UpperCaseUtf16PathKeys
    private val drive = DriveIdentity("vol-1")

    @Test
    fun `upper-cases every UTF-16 unit on Windows`() {
        assertEquals(PathKey("C:\\FOTOS\\ÄB"), windows.keyOf("c:\\Fotos\\äb"))
    }

    @Test
    fun `gives non-ASCII case pairs the same key on Windows`() {
        assertEquals(windows.keyOf("Ärger.jpg"), windows.keyOf("ärger.jpg"))
        assertEquals(windows.keyOf("Ωmega"), windows.keyOf("ωmega"))
    }

    @Test
    fun `does not normalise composed and decomposed forms to the same key`() {
        assertNotEquals(windows.keyOf("\u00E9"), windows.keyOf("e\u0301"))
    }

    @Test
    fun `keeps the path unchanged on case-sensitive platforms`() {
        assertEquals(PathKey("/home/Me/Äb"), UnchangedPathKeys.keyOf("/home/Me/Äb"))
    }

    @Test
    fun `builds the location key from drive identity, folder key and file name key`() {
        val location = ImageLocation(drive, "c:\\Fotos", "a.jpg")
        assertEquals(LocationKey("vol-1|C:\\FOTOS/A.JPG"), windows.locationKeyOf(location))
    }

    @Test
    fun `gives the same path on another drive a different location key`() {
        val here = ImageLocation(drive, "c:\\Fotos", "a.jpg")
        val there = here.copy(drive = DriveIdentity("vol-2"))
        assertNotEquals(windows.locationKeyOf(here), windows.locationKeyOf(there))
    }
}
