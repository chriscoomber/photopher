package photopher.platform.files

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowsFileAttributesTest {
    @Test
    fun `every cloud tag variant is a cloud tag`() {
        for (variant in 0..0xF) {
            assertTrue(WindowsFileAttributes.isCloudTag(0x9000001A.toInt() or (variant shl 12)), "variant $variant")
        }
    }

    @Test
    fun `link tags and ordinary tags are not cloud tags`() {
        listOf(WindowsFileAttributes.TAG_SYMLINK, WindowsFileAttributes.TAG_MOUNT_POINT, 0, 0x80000017.toInt(), 0x9000001B.toInt())
            .forEach { assertFalse(WindowsFileAttributes.isCloudTag(it), it.toString()) }
    }
}
