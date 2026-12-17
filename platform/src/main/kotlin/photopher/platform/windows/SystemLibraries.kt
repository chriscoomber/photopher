package photopher.platform.windows

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandle
import java.nio.charset.StandardCharsets

/** The 16-byte Windows GUID, written as its numeric fields (never parsed from a hyphenated string). */
internal class Guid(private val data1: Int, private val data2: Short, private val data3: Short, private val data4: ByteArray) {
    init {
        require(data4.size == 8) { "a GUID's last field is 8 bytes" }
    }

    /** A native copy of this GUID in [arena], laid out as the Windows `GUID` struct (16 bytes, 4-aligned). */
    fun writeTo(arena: Arena): MemorySegment {
        val segment = arena.allocate(16, 4)
        segment.set(ValueLayout.JAVA_INT_UNALIGNED, 0, data1)
        segment.set(ValueLayout.JAVA_SHORT_UNALIGNED, 4, data2)
        segment.set(ValueLayout.JAVA_SHORT_UNALIGNED, 6, data3)
        MemorySegment.copy(data4, 0, segment, ValueLayout.JAVA_BYTE, 8, 8)
        return segment
    }
}

/** What `GetVolumeInformationW` told us about a volume: its serial number and label ("" when it has none). */
internal data class VolumeInformation(val serial: Int, val label: String)

/**
 * The few Windows system-library calls behind drive identity and known folders (`kernel32`,
 * `shell32` and `ole32`), as hand-written foreign-function downcalls. None of them opens a user
 * file. This file is the one named owner of those lookups in the file-opening rule.
 *
 * Stateless after construction; safe to share between threads. Every call is blocking, so callers
 * switch to the IO context first.
 */
internal class SystemLibraries {
    private val linker = Linker.nativeLinker()
    private val kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global())
    private val shell32 = SymbolLookup.libraryLookup("shell32", Arena.global())
    private val ole32 = SymbolLookup.libraryLookup("ole32", Arena.global())

    private fun handle(lookup: SymbolLookup, name: String, descriptor: FunctionDescriptor): MethodHandle =
        linker.downcallHandle(lookup.find(name).orElseThrow { UnsatisfiedLinkError(name) }, descriptor)

    private val getVolumePathName = handle(
        kernel32, "GetVolumePathNameW",
        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT),
    )
    private val getVolumeInformation = handle(
        kernel32, "GetVolumeInformationW",
        FunctionDescriptor.of(
            ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
        ),
    )
    private val getKnownFolderPath = handle(
        shell32, "SHGetKnownFolderPath",
        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS),
    )
    private val coTaskMemFree = handle(ole32, "CoTaskMemFree", FunctionDescriptor.ofVoid(ValueLayout.ADDRESS))

    /**
     * The root of the volume holding [path] (for example `C:\`), or null when the call fails. The
     * path is passed as given. Measured on Windows 11 with the long-path setting off: a plain
     * 491-character path still gave the correct root, so a long path is not known to fail here;
     * the call still returns null for a drive that does not exist.
     */
    fun volumePathName(path: String): String? = Arena.ofConfined().use { arena ->
        val input = arena.allocateFrom(path, StandardCharsets.UTF_16LE)
        val output = arena.allocate(VOLUME_PATH_UNITS * 2L, 2)
        val ok = getVolumePathName.invoke(input, output, VOLUME_PATH_UNITS) as Int
        if (ok == 0) null else output.getString(0, StandardCharsets.UTF_16LE)
    }

    /** The serial and label of the volume rooted at [root], or null when the call fails. */
    fun volumeInformation(root: String): VolumeInformation? = Arena.ofConfined().use { arena ->
        val input = arena.allocateFrom(root, StandardCharsets.UTF_16LE)
        val label = arena.allocate(LABEL_UNITS * 2L, 2)
        val serial = arena.allocate(ValueLayout.JAVA_INT)
        val ok = getVolumeInformation.invoke(
            input, label, LABEL_UNITS, serial, MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL, 0,
        ) as Int
        if (ok == 0) null else VolumeInformation(serial.get(ValueLayout.JAVA_INT, 0), label.getString(0, StandardCharsets.UTF_16LE))
    }

    /**
     * Asks the system for the known folder [id] without checking that it exists (`KF_FLAG_DONT_VERIFY`, so a
     * dead network share can't block here). The system's string address is written to [out], an
     * address-sized slot; the result is the HRESULT (0 is success). The caller frees the string
     * ([freeTaskMemory]).
     */
    fun lookUpKnownFolder(id: Guid, out: MemorySegment): Int = Arena.ofConfined().use { arena ->
        getKnownFolderPath.invoke(id.writeTo(arena), KF_FLAG_DONT_VERIFY, MemorySegment.NULL, out) as Int
    }

    /** Frees a string the system handed out (`CoTaskMemFree`); a null address does nothing. */
    fun freeTaskMemory(address: MemorySegment) {
        coTaskMemFree.invoke(address)
    }

    /**
     * The path of the known folder [id], or null when the system gives none (a failed HRESULT). The system's
     * string is freed through [free] whenever the system set an address, also after a failed call (the
     * documented rule). [lookup] and [free] are seams so a test can watch them; they default to the real calls.
     */
    fun knownFolderPath(
        id: Guid,
        lookup: (Guid, MemorySegment) -> Int = ::lookUpKnownFolder,
        free: (MemorySegment) -> Unit = ::freeTaskMemory,
    ): String? = Arena.ofConfined().use { arena ->
        val out = arena.allocate(ValueLayout.ADDRESS)
        val result = lookup(id, out)
        val text = out.get(ValueLayout.ADDRESS, 0)
        try {
            if (result != 0 || text.address() == 0L) null
            else text.reinterpret(Long.MAX_VALUE).getString(0, StandardCharsets.UTF_16LE)
        } finally {
            if (text.address() != 0L) free(text)
        }
    }

    private companion object {
        const val VOLUME_PATH_UNITS = 32_768
        const val LABEL_UNITS = 261
        const val KF_FLAG_DONT_VERIFY = 0x00004000
    }
}
