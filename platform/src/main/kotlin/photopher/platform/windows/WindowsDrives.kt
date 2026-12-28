package photopher.platform.windows

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.place.DriveIdentity
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import java.nio.file.Path

/**
 * Drive identity on Windows: the volume serial number (which survives the drive letter changing) and the
 * volume label, from `GetVolumePathNameW` and `GetVolumeInformationW`, and whether a path is the top of a drive
 * (its own volume path). The calls block, so they run on [io].
 *
 * Risk: for a path longer than 260 characters while Windows' long-path setting is off, `GetVolumePathNameW`
 * may fail; [driveAt] then gives null and the caller treats the folder as having no readable drive. One
 * measurement on Windows 11 with the setting off still gave the right root for a 491-character path.
 */
internal class WindowsDrives(
    private val io: CoroutineDispatcher,
    private val libraries: Lazy<SystemLibraries> = lazy { SystemLibraries() },
) : DriveInfo {
    override suspend fun driveAt(path: Path): DriveDetails? = withContext(io) {
        val libs = libraries.value
        val root = libs.volumePathName(path.toString()) ?: return@withContext null
        libs.volumeInformation(root)?.let(::detailsOf)
    }

    /** True when [path] is its own volume path, so a volume mounted in a folder counts too. False when the call fails. */
    override suspend fun isDriveTop(path: Path): Boolean = withContext(io) {
        val volume = libraries.value.volumePathName(path.toString()) ?: return@withContext false
        isVolumeTop(path.toString(), volume)
    }

    internal companion object {
        /**
         * True when [path] names the same place as [volumePath] (the volume's mount path, which ends with a
         * backslash): end backslashes aside, and ignoring capitals as Windows does.
         */
        fun isVolumeTop(path: String, volumePath: String): Boolean =
            path.trimEnd('\\').equals(volumePath.trimEnd('\\'), ignoreCase = true)

        /** The identity is the serial as 8 upper-case hex digits of its unsigned value; an empty label is null. */
        fun detailsOf(info: VolumeInformation): DriveDetails =
            DriveDetails(DriveIdentity("%08X".format(info.serial)), info.label.ifEmpty { null })
    }
}
