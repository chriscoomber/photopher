package photopher.platform.files

import java.nio.file.Path

/** Windows attribute bits and reparse tags as the listing gives them. For the file gateway and development tools only. */
data class RawAttributes(val attributeBits: Int, val reparseTag: Int)

/** What reading one path's raw attributes gave. */
sealed interface RawAttributesResult {
    /** The path's raw attributes. */
    data class Found(val raw: RawAttributes) : RawAttributesResult

    /** There is nothing at the path. */
    data object Absent : RawAttributesResult

    /** The read failed; [reason] is for a developer. */
    data class Failed(val reason: String) : RawAttributesResult

    /** This system has no such attributes (anything but Windows). */
    data object NotSupported : RawAttributesResult
}

/** Reads one path's raw attributes without opening or following it. Blocking. */
fun interface RawAttributeReader {
    /** [path] must be absolute and normalised. */
    fun read(path: Path): RawAttributesResult
}

/** The Windows constants the entry rule and the tools use (values from winnt.h). */
object WindowsFileAttributes {
    const val HIDDEN = 0x2
    const val SYSTEM = 0x4
    const val DIRECTORY = 0x10
    const val REPARSE_POINT = 0x400
    const val OFFLINE = 0x1000
    const val NOT_CONTENT_INDEXED = 0x2000
    const val RECALL_ON_OPEN = 0x40000
    const val RECALL_ON_DATA_ACCESS = 0x400000
    val TAG_SYMLINK: Int = 0xA000000C.toInt()
    val TAG_MOUNT_POINT: Int = 0xA0000003.toInt()

    /** True for the cloud-files tag and its sixteen variants: `(tag and 0xFFFF0FFF) == 0x9000001A`. */
    fun isCloudTag(tag: Int): Boolean = (tag and 0xFFFF0FFF.toInt()) == 0x9000001A.toInt()
}
