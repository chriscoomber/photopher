package photopher.platform

import kotlinx.coroutines.CoroutineDispatcher
import photopher.core.ports.DriveInfo
import photopher.core.ports.FolderPicker
import photopher.core.ports.KnownFolders
import photopher.platform.instance.ForegroundHandover
import photopher.platform.instance.NoForegroundHandover
import photopher.platform.picker.FileKitFolderPicker
import photopher.platform.windows.WindowsDrives
import photopher.platform.windows.WindowsForegroundHandover
import photopher.platform.windows.WindowsKnownFolders
import java.awt.Window

/** Builds the platform's drive, known-folder and foreground-handover ports. */
object PlatformPorts {
    /** Windows: volume serial and label; other systems: a stub named by the path's root. Calls run on [io]. */
    fun drives(os: OsFamily, io: CoroutineDispatcher): DriveInfo =
        if (os == OsFamily.WINDOWS) WindowsDrives(io) else PortableDrives()

    /**
     * Windows: the system's known folders and the OneDrive sync roots from [env]; other systems: folders
     * under [userHome] and no sync roots. Calls run on [io].
     */
    fun knownFolders(os: OsFamily, io: CoroutineDispatcher, env: (String) -> String?, userHome: String): KnownFolders =
        if (os == OsFamily.WINDOWS) WindowsKnownFolders(io, env) else PortableKnownFolders(userHome)

    /** Windows: `AllowSetForegroundWindow` from `user32`; other systems: a handover that does nothing. */
    fun foregroundHandover(os: OsFamily): ForegroundHandover =
        if (os == OsFamily.WINDOWS) WindowsForegroundHandover() else NoForegroundHandover

    /**
     * The computer's own folder picker, owned by the window [window] gives (FileKit supports Windows, macOS and
     * Linux, so every system gets the same class).
     */
    fun folderPicker(window: () -> Window?): FolderPicker = FileKitFolderPicker(window)
}
