package photopher.platform.files

import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import java.nio.file.Path

/**
 * One listed entry with the raw bits it came from. The raw bits stay inside platform so the
 * online-only probe (a later feature) can use them without another system call. Null on the
 * portable stub.
 */
internal data class ListedEntry(val entry: DirEntry, val raw: RawAttributes?)

/** A folder's listed entries with their raw bits, or why not (Absent, NotAllowed or Failed). */
internal sealed interface RawListResult {
    /** The entries, in the order the system gave them. */
    data class Listed(val entries: List<ListedEntry>) : RawListResult

    /** The folder could not be listed; [problem] is never [ListResult.Listed]. */
    data class NotListed(val problem: ListResult) : RawListResult {
        init {
            require(problem !is ListResult.Listed) { "A listed folder is not a problem" }
        }
    }
}

/** The platform part that lists and reads one entry. Blocking. */
internal interface Lister {
    /** Lists [dir] (absolute, normalised) without following links. */
    fun list(dir: Path): RawListResult

    /** The entry for [path] itself, without following it or opening it. */
    fun entry(path: Path): FileResult<ListedEntry>
}
