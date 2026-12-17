package photopher.core.files

import photopher.core.photo.Fingerprint

/** What a listing entry is. A LINK is a symbolic link or junction: never followed or read. */
enum class EntryKind { FILE, DIRECTORY, LINK }

/** One directory entry, from the listing's own data. Times are epoch milliseconds, truncated. */
data class DirEntry(
    val name: String,
    val kind: EntryKind,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
    val hidden: Boolean,
    val system: Boolean,
    /** True when the entry is stored only online and reading it would download it (from the lister's raw bits). */
    val onlineOnly: Boolean = false,
) {
    /** The staleness fingerprint this entry gives: its size and modified time. */
    val fingerprint: Fingerprint get() = Fingerprint(sizeBytes, modifiedAtMillis)
}

/** A folder's entries, or why it could not be listed. */
sealed interface ListResult {
    /** The folder's entries, "." and ".." left out. */
    data class Listed(val entries: List<DirEntry>) : ListResult

    /** There is no such folder. */
    data object Absent : ListResult

    /** The user may not list the folder. */
    data object NotAllowed : ListResult

    /** Listing failed for another reason; [reason] is for a developer. */
    data class Failed(val reason: String) : ListResult

    /** The folder is stored only online; it was not listed, because listing it would download it. */
    data object OnlineOnlyFolder : ListResult

    /** The guard refused: the folder is outside every allowed place. A programming error if it happens in a scan. */
    data object Refused : ListResult
}

/** One path's attributes or bytes, or why not. A [ByteArray] value compares by reference. */
sealed interface FileResult<out T> {
    /** The path gave [value]. */
    data class Ok<out T>(val value: T) : FileResult<T>

    /** There is nothing at the path. */
    data object Absent : FileResult<Nothing>

    /** The user may not read the path. */
    data object NotAllowed : FileResult<Nothing>

    /** The read failed for another reason; [reason] is for a developer. */
    data class Failed(val reason: String) : FileResult<Nothing>

    /** The guard refused: the path is outside every allowed place. A programming error if it happens in a scan. */
    data object Refused : FileResult<Nothing>
}
