package photopher.core.ports

import photopher.core.files.EntryKind
import photopher.core.place.DriveIdentity
import java.nio.file.Path

/** Whether the file port may list or read [path]. Pure, thread-safe, no I/O. */
fun interface AllowedPlaces {
    /** True when [path] is inside one of the places the user asked Photopher to look in. */
    fun allows(path: Path): Boolean
}

/** The raw attribute bits a lister read for an entry (Windows FILE_ATTRIBUTE_* values). */
@JvmInline
value class RawAttributeBits(val value: Int)

/** Whether an entry is stored only online, from attributes already read. Never opens a file or calls the system. */
fun interface OnlineOnlyProbe {
    /**
     * @param bits null when the lister has no raw bits (the portable lister): the answer is then false
     */
    fun isOnlineOnly(path: Path, kind: EntryKind, bits: RawAttributeBits?): Boolean
}

/** A drive's identity and its label ([label] is null when the drive has none). */
data class DriveDetails(val identity: DriveIdentity, val label: String?)

/** Port for finding out which drive a path is on. */
interface DriveInfo {
    /** The drive holding [path], or null when it can't be read (no such drive, call failed). Switches to IO. */
    suspend fun driveAt(path: Path): DriveDetails?

    /**
     * True when [path] (absolute, normalised) is the top of a drive: the whole of a volume, wherever it is mounted.
     * False when that can't be told. Opens nothing. Switches to IO.
     */
    suspend fun isDriveTop(path: Path): Boolean
}

/** Port for the computer's own folder picker. */
fun interface FolderPicker {
    /**
     * Opens the picker, modal to the window, and waits for the user. Gives the chosen folder (absolute, normalised),
     * or null when the user cancelled or the picker gave no folder on a drive. Never throws for the user's choice;
     * a failure of the picker itself is reported by the implementation and gives null.
     */
    suspend fun pickFolder(): Path?
}

/** The folders the system suggests on Welcome. */
enum class KnownFolderKind { PICTURES, DESKTOP, DOWNLOADS }

/** A known folder and where it is. */
data class KnownFolder(val kind: KnownFolderKind, val path: Path)

/** Port for the system's well-known folders. */
interface KnownFolders {
    /**
     * The known folders the system reports, in Pictures, Desktop, Downloads order; absolute, normalised.
     * A folder the system can't give is left out. Existence is not checked here.
     */
    suspend fun suggested(): List<KnownFolder>

    /**
     * The sync roots named by the environment (OneDrive, OneDriveConsumer, OneDriveCommercial);
     * absolute, normalised; blank or relative values left out.
     */
    suspend fun syncRoots(): List<Path>

    /** The Pictures folder, or null. Kept for the copies folder; the first-run feature does not use it. */
    suspend fun pictures(): Path?
}
