package photopher.platform.files

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.nio.charset.StandardCharsets
import java.nio.file.Path

/** Test-only kernel32 calls: holding a file open exclusively and giving an entry a third-party reparse tag. */
object TestWindowsCalls {
    private val linker = Linker.nativeLinker()
    private val lookup = SymbolLookup.libraryLookup("kernel32", Arena.global())
    private val capture = Linker.Option.captureCallState("GetLastError")
    private val errorOffset = Linker.Option.captureStateLayout().byteOffset(MemoryLayout.PathElement.groupElement("GetLastError"))

    private val createFile = linker.downcallHandle(
        lookup.find("CreateFileW").get(),
        FunctionDescriptor.of(
            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
        ),
        capture,
    )
    private val closeHandle = linker.downcallHandle(lookup.find("CloseHandle").get(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS))
    private val deviceIoControl = linker.downcallHandle(
        lookup.find("DeviceIoControl").get(),
        FunctionDescriptor.of(
            ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
            ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
        ),
        capture,
    )

    /** An open handle to close. */
    class Held(private val handle: MemorySegment) : AutoCloseable {
        override fun close() {
            closeHandle.invoke(handle) as Int
        }
    }

    /** Opens [file] for reading with no sharing: nobody else can open it until the result is closed. */
    fun holdExclusively(file: Path): Held {
        Arena.ofConfined().use { arena ->
            val state = arena.allocate(Linker.Option.captureStateLayout())
            val name = arena.allocateFrom("\\\\?\\" + file, StandardCharsets.UTF_16LE)
            val handle = createFile.invoke(state, name, 0x80000000.toInt(), 0, MemorySegment.NULL, 3, 0x80, MemorySegment.NULL) as MemorySegment
            check(handle.address() != -1L) { "could not hold the file (code ${state.get(ValueLayout.JAVA_INT, errorOffset)})" }
            return Held(handle)
        }
    }

    /**
     * Gives the existing file or folder at [path] the reparse tag [tag] (a third-party tag no filter handles).
     * Returns null on success, or the Windows error code that refused it.
     */
    fun setReparseTag(path: Path, tag: Int): Int? {
        Arena.ofConfined().use { arena ->
            val state = arena.allocate(Linker.Option.captureStateLayout())
            val name = arena.allocateFrom("\\\\?\\" + path, StandardCharsets.UTF_16LE)
            // GENERIC_WRITE, no sharing, OPEN_EXISTING, OPEN_REPARSE_POINT | BACKUP_SEMANTICS
            val handle = createFile.invoke(state, name, 0x40000000, 0, MemorySegment.NULL, 3, 0x00200000 or 0x02000000, MemorySegment.NULL) as MemorySegment
            if (handle.address() == -1L) return state.get(ValueLayout.JAVA_INT, errorOffset)
            try {
                // REPARSE_GUID_DATA_BUFFER: tag (4), data length (2), reserved (2), then the data, which starts
                // with the tag's GUID (16 bytes). The data length counts the GUID, not the 8-byte header.
                val buffer = arena.allocate(24)
                buffer.set(ValueLayout.JAVA_INT, 0, tag)
                buffer.set(ValueLayout.JAVA_SHORT, 4, 16)
                for (i in 8 until 24) buffer.set(ValueLayout.JAVA_BYTE, i.toLong(), (0x40 + i).toByte())
                val returned = arena.allocate(4)
                val ok = deviceIoControl.invoke(state, handle, 0x000900A4, buffer, 24, MemorySegment.NULL, 0, returned, MemorySegment.NULL) as Int
                return if (ok != 0) null else state.get(ValueLayout.JAVA_INT, errorOffset)
            } finally {
                closeHandle.invoke(handle) as Int
            }
        }
    }
}
