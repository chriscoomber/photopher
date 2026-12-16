package photopher.core.files

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SupportedFilesTest {
    @Test
    fun `takes jpg, jpeg, png, heic, heif and webp names`() {
        listOf("a.jpg", "a.jpeg", "a.png", "a.heic", "a.heif", "a.webp").forEach {
            assertTrue(SupportedFiles.isCandidate(it), it)
        }
    }

    @Test
    fun `takes extensions whatever their case`() {
        listOf("A.JPG", "a.JpEg", "IMG_1.HEIC", "x.WebP").forEach { assertTrue(SupportedFiles.isCandidate(it), it) }
    }

    @Test
    fun `passes by other extensions and names without an extension`() {
        listOf("a.gif", "a.tiff", "a.txt", "jpg", "a.", "readme", ".jpgx").forEach {
            assertFalse(SupportedFiles.isCandidate(it), it)
        }
    }

    @Test
    fun `uses only the last extension of the name`() {
        assertTrue(SupportedFiles.isCandidate("holiday.txt.jpg"))
        assertFalse(SupportedFiles.isCandidate("holiday.jpg.txt"))
    }
}
