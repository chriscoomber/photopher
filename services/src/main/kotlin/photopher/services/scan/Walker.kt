package photopher.services.scan

import photopher.core.files.EntryKind
import photopher.core.files.ListResult
import photopher.core.files.SupportedFiles
import photopher.core.place.ImageLocation
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.CatalogReader
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ThumbnailStore
import java.nio.file.Path

/**
 * Lists every folder below the roots, depth first, and sends on the image files that are new, changed or
 * lack a current preview. Reads the stored fingerprints once per folder, so memory stays flat with the
 * library's size. Hidden and system folders are walked; links are never entered.
 */
internal class Walker(
    private val files: FileSystemPort,
    private val catalogReader: CatalogReader,
    private val previews: ThumbnailStore,
    private val pathKeys: PathKeyPolicy,
    private val counter: SummaryCounter,
) {
    /** Walks [scope]; each file to process goes to [send], which may suspend (back-pressure). */
    suspend fun walk(scope: ScanScope, send: suspend (PendingFile) -> Unit) {
        for (root in scope.roots) {
            // An explicit stack, so a deep tree can't overflow the call stack.
            val folders = ArrayDeque<Path>()
            folders.addLast(root.path)
            while (folders.isNotEmpty()) {
                val folder = folders.removeLast()
                val entries = when (val listed = files.list(folder)) {
                    is ListResult.Listed -> listed.entries.also { counter.folderListed() }
                    else -> {
                        counter.folderNotListed()
                        continue
                    }
                }
                val candidates = entries.filter { entry ->
                    when (entry.kind) {
                        EntryKind.LINK -> false.also { counter.linkPassed() }
                        EntryKind.DIRECTORY -> false
                        EntryKind.FILE -> if (SupportedFiles.isCandidate(entry.name)) true else false.also { counter.otherFilePassed() }
                    }
                }
                candidates.forEach { _ -> counter.fileFound() }
                if (candidates.isNotEmpty()) sendPending(root, folder, candidates, send)
                // Pushed in reverse, so the first listed subfolder is the next one walked.
                entries.filter { it.kind == EntryKind.DIRECTORY }.asReversed().forEach { folders.addLast(folder.resolve(it.name)) }
            }
        }
    }

    private suspend fun sendPending(
        root: ScanRoot,
        folder: Path,
        candidates: List<photopher.core.files.DirEntry>,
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
            send(PendingFile(folder.resolve(entry.name), ImageLocation(root.drive, folderText, entry.name), fingerprint, reason))
        }
    }
}
