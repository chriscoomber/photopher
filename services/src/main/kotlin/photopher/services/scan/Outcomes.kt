package photopher.services.scan

import photopher.core.photo.ImageFormat
import photopher.core.ports.DecodeRoute
import photopher.core.ports.ImageRecord
import photopher.core.ports.RgbaPicture

/** A file's bytes between the readers and the processors. */
internal class FileBytes(val file: PendingFile, val bytes: ByteArray)

/** What became of one pending file: sent to the writer, which does all the counting. */
internal sealed interface FileOutcome {
    val file: PendingFile

    /** Row and preview are ready. [picture] is kept only until the analyzers have seen it. */
    class Processed(
        override val file: PendingFile,
        val record: ImageRecord,
        val jpeg: ByteArray,
        val route: DecodeRoute,
        val picture: RgbaPicture?,
        val analyzerFailures: Int = 0,
    ) : FileOutcome {
        val format: ImageFormat get() = record.format
    }

    /** The bytes could not be read. */
    class ReadProblem(override val file: PendingFile) : FileOutcome

    /** Details, decode or render gave Damaged. */
    class Damaged(override val file: PendingFile) : FileOutcome
}
