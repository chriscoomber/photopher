package photopher.platform.files.windows

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandle

/**
 * The few kernel32 calls the file gateway needs, as hand-written foreign-function downcalls. Each
 * call that can fail captures `GetLastError` straight after the call (the Java runtime may clear it
 * in between), into a caller-supplied state segment of [stateLayout].
 *
 * Stateless after construction; safe to share between threads.
 */
internal class Kernel32 {
    private val linker = Linker.nativeLinker()
    private val lookup = SymbolLookup.libraryLookup("kernel32", Arena.global())
    private val capture = Linker.Option.captureCallState("GetLastError")
    private val lastErrorOffset = Linker.Option.captureStateLayout().byteOffset(MemoryLayout.PathElement.groupElement("GetLastError"))

    private fun handle(name: String, descriptor: FunctionDescriptor, vararg options: Linker.Option): MethodHandle =
        linker.downcallHandle(lookup.find(name).orElseThrow { UnsatisfiedLinkError(name) }, descriptor, *options)

    private val findFirst = handle(
        "FindFirstFileExW",
        FunctionDescriptor.of(
            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
            ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
        ),
        capture,
    )
    private val findNext = handle(
        "FindNextFileW",
        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS),
        capture,
    )
    private val findCloseHandle = handle("FindClose", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS))
    private val getAttributesEx = handle(
        "GetFileAttributesExW",
        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS),
        capture,
    )

    /** The layout of the segment the capturing calls write the error code into. */
    val stateLayout: MemoryLayout = Linker.Option.captureStateLayout()

    /** The `GetLastError` value a capturing call stored in [state]. */
    fun lastError(state: MemorySegment): Int = state.get(ValueLayout.JAVA_INT, lastErrorOffset)

    /** FindFirstFileExW with FindExInfoBasic, name matching and large fetch; null when it failed (see [lastError]). */
    fun findFirstFile(state: MemorySegment, pattern: MemorySegment, data: MemorySegment): MemorySegment? {
        val found = findFirst.invoke(state, pattern, FIND_EX_INFO_BASIC, data, FIND_EX_SEARCH_NAME_MATCH, MemorySegment.NULL, FIND_FIRST_EX_LARGE_FETCH) as MemorySegment
        return if (found.address() == INVALID_HANDLE_VALUE) null else found
    }

    /** FindNextFileW; false at the end or on failure (see [lastError]). */
    fun findNextFile(state: MemorySegment, search: MemorySegment, data: MemorySegment): Boolean =
        (findNext.invoke(state, search, data) as Int) != 0

    /** FindClose. */
    fun findClose(search: MemorySegment) {
        findCloseHandle.invoke(search) as Int
    }

    /** GetFileAttributesExW with GetFileExInfoStandard; false on failure (see [lastError]). */
    fun getFileAttributes(state: MemorySegment, path: MemorySegment, data: MemorySegment): Boolean =
        (getAttributesEx.invoke(state, path, 0, data) as Int) != 0

    companion object {
        private const val FIND_EX_INFO_BASIC = 1
        private const val FIND_EX_SEARCH_NAME_MATCH = 0
        private const val FIND_FIRST_EX_LARGE_FETCH = 2
        private const val INVALID_HANDLE_VALUE = -1L

        /** Size of WIN32_FIND_DATAW. */
        const val FIND_DATA_BYTES = 592L
    }
}
