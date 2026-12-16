package photopher.platform.files

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Windows path syntax is parsed by the Windows file system provider, so these run on Windows only. */
@org.junit.jupiter.api.condition.EnabledOnOs(org.junit.jupiter.api.condition.OS.WINDOWS)
class WindowsPathsTest {
    @Test
    fun `a drive path gets the long-path prefix`() {
        assertEquals("\\\\?\\C:\\a\\b", WindowsPaths.longPath(Paths.get("C:\\a\\b")))
    }

    @Test
    fun `a network path gets the UNC long-path prefix`() {
        assertEquals("\\\\?\\UNC\\server\\share\\a", WindowsPaths.longPath(Paths.get("\\\\server\\share\\a")))
    }

    @Test
    fun `an already prefixed path is kept`() {
        assertEquals("\\\\?\\C:\\a", WindowsPaths.longPath(Paths.get("\\\\?\\C:\\a")))
    }

    @Test
    fun `a relative path is refused`() {
        assertFailsWith<IllegalArgumentException> { WindowsPaths.longPath(Paths.get("a\\b")) }
    }

    @Test
    fun `a path with dot segments is refused`() {
        assertFailsWith<IllegalArgumentException> { WindowsPaths.longPath(Paths.get("C:\\a\\..\\b")) }
    }

    @Test
    fun `the listing pattern ends with a backslash and a star`() {
        assertEquals("\\\\?\\C:\\a\\*", WindowsPaths.listingPattern(Paths.get("C:\\a")))
    }

    @Test
    fun `a drive root's listing pattern has one backslash`() {
        assertEquals("\\\\?\\C:\\*", WindowsPaths.listingPattern(Paths.get("C:\\")))
    }
}
