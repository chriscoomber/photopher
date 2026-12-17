package photopher.services.scan

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import photopher.core.files.FileResult
import photopher.core.photo.Presence
import photopher.core.ports.FileSystemPort

/**
 * Reads each pending file's bytes through the file gateway. A blocked send holds the bytes of one file,
 * which is what bounds the memory held (see [PipelineSettings.maxFilesHeld]).
 *
 * A failed read asks [rootCheck] whether the file's root is still there. If it is not, the root is marked
 * gone and its files are dropped without being read or counted. A file found gone at its read whose row is
 * present is told to [findings], so its row is marked missing like a file the listing did not show.
 */
internal class FileReaders(
    private val files: FileSystemPort,
    private val rootCheck: RootCheck,
    private val gone: GoneRoots,
    private val findings: PresenceFindings,
) {
    /** One reader: runs until [input] is closed. Several run side by side. */
    suspend fun run(input: ReceiveChannel<PendingFile>, output: SendChannel<FileBytes>, problems: SendChannel<FileOutcome>) {
        for (file in input) {
            if (gone.has(file.root)) continue
            when (val read = files.read(file.path)) {
                is FileResult.Ok -> output.send(FileBytes(file, read.value))
                FileResult.Absent -> {
                    val root = file.root
                    val row = file.stored
                    if (root != null && row != null && row.presence == Presence.PRESENT) findings.notFound(root, row.id)
                    problems.send(FileOutcome.ReadProblem(file, ReadFailure.ABSENT))
                }
                FileResult.NotAllowed -> problems.send(FileOutcome.ReadProblem(file, ReadFailure.NOT_ALLOWED))
                FileResult.Refused -> problems.send(FileOutcome.ReadProblem(file, ReadFailure.REFUSED))
                is FileResult.Failed -> {
                    val root = file.root
                    if (root != null && !rootCheck.stillReachable(root)) gone.add(root)
                    else problems.send(FileOutcome.ReadProblem(file, ReadFailure.NOT_ALLOWED))
                }
            }
        }
    }
}
