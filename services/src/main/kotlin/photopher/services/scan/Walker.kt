package photopher.services.scan

import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.ListResult
import photopher.core.files.SupportedFiles
import photopher.core.place.ImageLocation
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.CatalogReader
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ThumbnailStore
import photopher.core.scan.SkipReason
import photopher.core.scan.SkippedItem
import photopher.core.scan.SkippedKind
import java.nio.file.Path

/**
 * Lists every folder below the roots, depth first, and sends on the image files that are new, changed or
 * lack a current preview. Reads the stored fingerprints once per folder, so memory stays flat with the
 * library's size.
 *
 * What it leaves alone: links (never entered), hidden and system folders below a root (not entered, not
 * counted, no skipped item), and folders and files stored only online (never opened, so never downloaded).
 * The root itself is always listed, whatever its flags. A folder that cannot be listed is a skipped item and
 * the walk goes on. A root whose listing says it is gone is checked with [rootCheck]: if it is really
 * unreachable it is marked in [gone] and its walk stops.
 */
internal class Walker(
    private val files: FileSystemPort,
    private val catalogReader: CatalogReader,
    private val previews: ThumbnailStore,
    private val pathKeys: PathKeyPolicy,
    private val counter: SummaryCounter,
    private val rootCheck: RootCheck,
    private val gone: GoneRoots,
) {
    /** Walks [scope]; each file to process goes to [send], which may suspend (back-pressure). */
    suspend fun walk(scope: ScanScope, send: suspend (PendingFile) -> Unit) {
        for (root in scope.roots) {
            // An explicit stack, so a deep tree can't overflow the call stack.
            val folders = ArrayDeque<Path>()
            folders.addLast(root.path)
            while (folders.isNotEmpty() && !gone.has(root)) {
                val folder = folders.removeLast()
                val entries = listFolder(root, folder, isRoot = folder == root.path) ?: continue
                val candidates = entries.filter { entry -> isCandidateFile(entry) }
                candidates.forEach { _ -> counter.fileFound() }
                if (candidates.isNotEmpty()) sendPending(root, folder, candidates, send)
                // Pushed in reverse, so the first listed subfolder is the next one walked.
                entries.filter { it.kind == EntryKind.DIRECTORY && !it.hidden && !it.system && !it.onlineOnly }
                    .asReversed()
                    .forEach { folders.addLast(folder.resolve(it.name)) }
            }
        }
    }

    /** The entries of [folder], or null when it was not listed (the reason is counted and recorded). */
    private suspend fun listFolder(root: ScanRoot, folder: Path, isRoot: Boolean): List<DirEntry>? {
        return when (val listed = files.list(folder)) {
            is ListResult.Listed -> listed.entries.also { counter.folderListed() }
            ListResult.OnlineOnlyFolder -> null.also { counter.folderNotListed() }
            ListResult.Absent -> null.also {
                counter.folderNotListed()
                // Below the root a vanished folder is just gone; a vanished root may mean a drive was pulled.
                if (isRoot && !rootCheck.stillReachable(root)) gone.add(root)
            }
            ListResult.NotAllowed, is ListResult.Failed -> null.also { skipFolder(root, folder, wasRefused = false) }
            ListResult.Refused -> null.also { skipFolder(root, folder, wasRefused = true) }
        }
    }

    private fun skipFolder(root: ScanRoot, folder: Path, wasRefused: Boolean) {
        counter.folderNotListed()
        counter.folderSkipped(SkippedItem(root.drive, folder.toString(), SkippedKind.FOLDER, SkipReason.NOT_ALLOWED), wasRefused)
    }

    /** Counts the entry as a link, other file or nothing; true when it is a supported image file to look at. */
    private fun isCandidateFile(entry: DirEntry): Boolean = when (entry.kind) {
        EntryKind.LINK -> false.also { counter.linkPassed() }
        EntryKind.DIRECTORY -> false
        // A file stored only online is never opened and not counted: it is not "found".
        EntryKind.FILE ->
            if (entry.onlineOnly) false
            else if (SupportedFiles.isCandidate(entry.name)) true
            else false.also { counter.otherFilePassed() }
    }

    private suspend fun sendPending(
        root: ScanRoot,
        folder: Path,
        candidates: List<DirEntry>,
        send: suspend (PendingFile) -> Unit,
    ) {
        val folderText = folder.toString()
        val stored = catalogReader.storedFilesIn(root.drive, folderText).associateBy { it.nameKey }
        val listedFingerprints = candidates.associate { pathKeys.keyOf(it.name) to it.fingerprint }
        val idsToCheck = stored.values.filter { listedFingerprints[it.nameKey] == it.fingerprint }.map { it.id }
        val previewFingerprints = if (idsToCheck.isEmpty()) emptyMap() else previews.previewFingerprints(idsToCheck)

        for (entry in candidates) {
            val fingerprint = entry.fingerprint
            val row = stored[pathKeys.keyOf(entry.name)]
            val reason = when {
                row == null -> PendingReason.NEW
                row.fingerprint != fingerprint -> PendingReason.CHANGED
                row.id !in previewFingerprints -> PendingReason.NO_PREVIEW
                previewFingerprints.getValue(row.id) != fingerprint -> PendingReason.STALE_PREVIEW
                else -> null
            }
            if (reason == null) {
                counter.fileUnchanged()
                continue
            }
            counter.fileSentOn(reason)
            send(PendingFile(folder.resolve(entry.name), ImageLocation(root.drive, folderText, entry.name), fingerprint, reason, root))
        }
    }
}
