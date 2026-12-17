package photopher.platform.files

import photopher.core.files.EntryKind
import photopher.core.ports.OnlineOnlyProbe
import photopher.core.ports.RawAttributeBits
import java.nio.file.Path

/**
 * Windows: an entry is stored only online when its attribute bits say reading it would download it. A file
 * is when any of the recall-on-data-access, recall-on-open or offline bits is set; a folder only when the
 * recall-on-data-access bit is set (the other two do not mean "not here" for a folder). Links never are.
 * Reads no file and calls nothing: it looks at bits the lister already has.
 */
internal object WindowsOnlineOnlyProbe : OnlineOnlyProbe {
    private const val FILE_BITS =
        WindowsFileAttributes.RECALL_ON_DATA_ACCESS or WindowsFileAttributes.RECALL_ON_OPEN or WindowsFileAttributes.OFFLINE

    override fun isOnlineOnly(path: Path, kind: EntryKind, bits: RawAttributeBits?): Boolean {
        if (bits == null) return false
        return when (kind) {
            EntryKind.FILE -> bits.value and FILE_BITS != 0
            EntryKind.DIRECTORY -> bits.value and WindowsFileAttributes.RECALL_ON_DATA_ACCESS != 0
            EntryKind.LINK -> false
        }
    }
}

/** Other systems: nothing is stored only online. */
internal object PortableOnlineOnlyProbe : OnlineOnlyProbe {
    override fun isOnlineOnly(path: Path, kind: EntryKind, bits: RawAttributeBits?): Boolean = false
}
