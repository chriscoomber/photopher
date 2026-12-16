package photopher.platform.files.windows

import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.platform.files.EntryRule
import photopher.platform.files.FindErrors
import photopher.platform.files.FolderState
import photopher.platform.files.ListedEntry
import photopher.platform.files.Lister
import photopher.platform.files.RawAttributes
import photopher.platform.files.RawEntry
import photopher.platform.files.RawListResult
import photopher.platform.files.WindowsFileAttributes
import photopher.platform.files.WindowsPaths
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.nio.charset.StandardCharsets
import java.nio.file.Path

/**
 * Lists and reads entries through FindFirstFileExW, so the size, time, attributes and reparse tag come
 * from the listing itself and no file is ever opened. Each call has its own confined arena and always
 * calls FindClose.
 */
internal class WindowsLister(private val kernel: Kernel32 = Kernel32()) : Lister {

    override fun list(dir: Path): RawListResult =
        Arena.ofConfined().use { arena ->
            val state = arena.allocate(kernel.stateLayout)
            val data = arena.allocate(Kernel32.FIND_DATA_BYTES, 8)
            val pattern = arena.allocateFrom(WindowsPaths.listingPattern(dir), StandardCharsets.UTF_16LE)
            val search = kernel.findFirstFile(state, pattern, data)
            if (search == null) {
                val code = kernel.lastError(state)
                val folder = if (code == FindErrors.FILE_NOT_FOUND) folderState(dir) else FolderState.UNKNOWN
                val problem = FindErrors.listResultFor(code, folder)
                return@use if (problem is ListResult.Listed) RawListResult.Listed(emptyList()) else RawListResult.NotListed(problem)
            }
            try {
                val entries = mutableListOf<ListedEntry>()
                do {
                    listedEntryOf(data)?.let { entries += it }
                } while (kernel.findNextFile(state, search, data))
                val code = kernel.lastError(state)
                if (code != FindErrors.NO_MORE_FILES) {
                    return@use RawListResult.NotListed(ListResult.Failed("listing stopped (code $code)"))
                }
                RawListResult.Listed(entries)
            } finally {
                kernel.findClose(search)
            }
        }

    override fun entry(path: Path): FileResult<ListedEntry> {
        WindowsPaths.requireAbsoluteAndNormalised(path)
        return Arena.ofConfined().use { arena ->
            val state = arena.allocate(kernel.stateLayout)
            val data = arena.allocate(Kernel32.FIND_DATA_BYTES, 8)
            if (path.nameCount == 0) return@use driveRoot(arena, state, data, path)
            val name = arena.allocateFrom(WindowsPaths.longPath(path), StandardCharsets.UTF_16LE)
            val search = kernel.findFirstFile(state, name, data) ?: return@use failure(kernel.lastError(state))
            try {
                // Found data of the exact path: the entry's own, never what a link points to.
                listedEntryOf(data)?.let { FileResult.Ok(it) } ?: FileResult.Failed("unexpected dot entry")
            } finally {
                kernel.findClose(search)
            }
        }
    }

    /** A drive root has no directory entry of its own: GetFileAttributesExW, always a directory. */
    private fun driveRoot(arena: Arena, state: MemorySegment, data: MemorySegment, path: Path): FileResult<ListedEntry> {
        val name = arena.allocateFrom(WindowsPaths.longPath(path), StandardCharsets.UTF_16LE)
        if (!kernel.getFileAttributes(state, name, data)) return failure(kernel.lastError(state))
        // WIN32_FILE_ATTRIBUTE_DATA has the same leading fields as the find data up to the size.
        val attributes = data.get(ValueLayout.JAVA_INT, 0) or WindowsFileAttributes.DIRECTORY
        val raw = RawEntry(
            name = path.toString(), attributes = attributes, reparseTag = 0, sizeHigh = 0, sizeLow = 0,
            lastWriteFileTime = data.get(ValueLayout.JAVA_LONG_UNALIGNED, 20),
        )
        val entry = EntryRule.entryOf(raw)!!.copy(sizeBytes = 0)
        return FileResult.Ok(ListedEntry(entry, RawAttributes(attributes, 0)))
    }

    private fun failure(code: Int): FileResult<Nothing> = when (code) {
        FindErrors.FILE_NOT_FOUND, FindErrors.PATH_NOT_FOUND -> FileResult.Absent
        FindErrors.ACCESS_DENIED -> FileResult.NotAllowed
        else -> FileResult.Failed("could not read attributes (code $code)")
    }

    private fun folderState(dir: Path): FolderState = when (val result = entry(dir)) {
        is FileResult.Ok -> if (result.value.entry.kind == photopher.core.files.EntryKind.DIRECTORY) FolderState.IS_FOLDER else FolderState.NOT_A_FOLDER
        FileResult.Absent -> FolderState.MISSING
        else -> FolderState.UNKNOWN
    }

    /** Reads one WIN32_FIND_DATAW (offsets in the design); null for the dot entries. */
    private fun listedEntryOf(data: MemorySegment): ListedEntry? {
        val attributes = data.get(ValueLayout.JAVA_INT, 0)
        val isReparse = attributes and WindowsFileAttributes.REPARSE_POINT != 0
        val tag = if (isReparse) data.get(ValueLayout.JAVA_INT, 36) else 0
        val raw = RawEntry(
            name = data.getString(44, StandardCharsets.UTF_16LE),
            attributes = attributes,
            reparseTag = tag,
            sizeHigh = data.get(ValueLayout.JAVA_INT, 28),
            sizeLow = data.get(ValueLayout.JAVA_INT, 32),
            lastWriteFileTime = data.get(ValueLayout.JAVA_LONG_UNALIGNED, 20),
        )
        val entry = EntryRule.entryOf(raw) ?: return null
        return ListedEntry(entry, RawAttributes(attributes, tag))
    }
}
