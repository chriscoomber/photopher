package photopher.platform

import photopher.core.place.DriveIdentity
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.KnownFolders
import java.nio.file.Path
import java.nio.file.Paths

/** Where there is no Windows: a drive is named by its path's root, and has no label. Never used on Windows. */
internal class PortableDrives : DriveInfo {
    override suspend fun driveAt(path: Path): DriveDetails? =
        path.root?.let { DriveDetails(DriveIdentity("root:$it"), null) }

    /** Only the top of the file system tree counts: there is no portable way to find where a volume is mounted. */
    override suspend fun isDriveTop(path: Path): Boolean = path.root != null && path.nameCount == 0
}

/** Where there is no Windows: `~/Pictures`, `~/Desktop` and `~/Downloads`, and no sync roots. */
internal class PortableKnownFolders(userHome: String) : KnownFolders {
    private val home: Path = Paths.get(userHome)

    override suspend fun suggested(): List<KnownFolder> = listOf(
        KnownFolder(KnownFolderKind.PICTURES, home.resolve("Pictures")),
        KnownFolder(KnownFolderKind.DESKTOP, home.resolve("Desktop")),
        KnownFolder(KnownFolderKind.DOWNLOADS, home.resolve("Downloads")),
    )

    override suspend fun syncRoots(): List<Path> = emptyList()

    override suspend fun pictures(): Path = home.resolve("Pictures")
}
