package photopher.platform.files

import photopher.core.files.DirEntry
import photopher.core.files.EntryKind

/** One raw entry as FindFirstFileExW gives it. */
internal data class RawEntry(
    val name: String,
    val attributes: Int,
    val reparseTag: Int,
    val sizeHigh: Int,
    val sizeLow: Int,
    val lastWriteFileTime: Long,
)

/** The pure rule from raw listing data to the core entry. */
internal object EntryRule {
    private const val EPOCH_DIFFERENCE_100NS = 116_444_736_000_000_000L

    /** The entry for [raw], or null for "." and "..". */
    fun entryOf(raw: RawEntry): DirEntry? {
        if (raw.name == "." || raw.name == "..") return null
        return DirEntry(
            name = raw.name,
            kind = kindOf(raw.attributes, raw.reparseTag),
            sizeBytes = (raw.sizeHigh.toLong() and 0xFFFFFFFFL shl 32) or (raw.sizeLow.toLong() and 0xFFFFFFFFL),
            modifiedAtMillis = fileTimeToMillis(raw.lastWriteFileTime),
            hidden = raw.attributes and WindowsFileAttributes.HIDDEN != 0,
            system = raw.attributes and WindowsFileAttributes.SYSTEM != 0,
        )
    }

    /**
     * Only symbolic links and junctions are links. Every other reparse point (cloud files and the like)
     * is an ordinary file or folder. The tag is meaningful only when the reparse-point bit is set.
     */
    fun kindOf(attributes: Int, reparseTag: Int): EntryKind {
        val isReparse = attributes and WindowsFileAttributes.REPARSE_POINT != 0
        if (isReparse && (reparseTag == WindowsFileAttributes.TAG_SYMLINK || reparseTag == WindowsFileAttributes.TAG_MOUNT_POINT)) {
            return EntryKind.LINK
        }
        return if (attributes and WindowsFileAttributes.DIRECTORY != 0) EntryKind.DIRECTORY else EntryKind.FILE
    }

    /** 100 ns intervals since 1601 to epoch milliseconds, rounded down (as NIO's `FileTime.toMillis`). */
    fun fileTimeToMillis(fileTime: Long): Long = Math.floorDiv(fileTime - EPOCH_DIFFERENCE_100NS, 10_000L)
}
