package photopher.services.scan

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import photopher.core.files.FileResult
import photopher.core.ports.FileSystemPort

/**
 * Reads each pending file's bytes through the file gateway. A blocked send holds the bytes of one file,
 * which is what bounds the memory held (see [PipelineSettings.maxFilesHeld]).
 */
internal class FileReaders(private val files: FileSystemPort) {
    /** One reader: runs until [input] is closed. Several run side by side. */
    suspend fun run(input: ReceiveChannel<PendingFile>, output: SendChannel<FileBytes>, problems: SendChannel<FileOutcome>) {
        for (file in input) {
            when (val read = files.read(file.path)) {
                is FileResult.Ok -> output.send(FileBytes(file, read.value))
                else -> problems.send(FileOutcome.ReadProblem(file))
            }
        }
    }
}
