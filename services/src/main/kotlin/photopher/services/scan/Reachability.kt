package photopher.services.scan

import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.ports.DriveInfo
import photopher.core.ports.FileSystemPort
import photopher.core.scan.RootState

/**
 * The on-demand probe: can a tracked folder be reached right now, on the drive it was added on?
 * It is the only thing that decides "this folder is gone"; nothing is marked missing without it.
 */
class Reachability(private val files: FileSystemPort, private val drives: DriveInfo) {
    /**
     * REACHABLE when the root's path is a folder (not a file or a link) and the drive holding it has the
     * root's recorded identity. A folder stored only online is still reachable. Runs on the caller's context;
     * the two port calls switch to IO themselves.
     */
    suspend fun probe(root: ScanRoot): RootState {
        val entry = (files.attributes(root.path) as? FileResult.Ok)?.value ?: return RootState.UNREACHABLE
        if (entry.kind != EntryKind.DIRECTORY) return RootState.UNREACHABLE
        val drive = drives.driveAt(root.path) ?: return RootState.UNREACHABLE
        return if (drive.identity == root.drive) RootState.REACHABLE else RootState.UNREACHABLE
    }
}
