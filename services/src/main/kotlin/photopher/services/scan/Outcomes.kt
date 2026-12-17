package photopher.services.scan

import photopher.core.photo.ImageFormat
import photopher.core.photo.PhotoId
import photopher.core.ports.DecodeRoute
import photopher.core.ports.ImageRecord
import photopher.core.ports.RgbaPicture

/** Why a file's bytes could not be read. */
internal enum class ReadFailure {
    /** The file was gone: no row and no skipped item. */
    ABSENT,

    /** Not allowed, or failed with the root still there: a skipped item. */
    NOT_ALLOWED,

    /** The guard refused: a skipped item and a bug report. */
    REFUSED,
}

/** A file's bytes between the readers and the processors. */
internal class FileBytes(val file: PendingFile, val bytes: ByteArray)

/** What became of one pending file: sent to the writer, which does all the counting. */
internal sealed interface FileOutcome {
    val file: PendingFile

    /**
     * Row and preview are ready. [picture] is kept only until the analyzers have seen it. [replacing] is the row a
     * different file is taking the place of.
     */
    class Processed(
        override val file: PendingFile,
        val record: ImageRecord,
        val jpeg: ByteArray,
        val route: DecodeRoute,
        val picture: RgbaPicture?,
        val analyzerFailures: Int = 0,
        val replacing: PhotoId? = null,
    ) : FileOutcome {
        val format: ImageFormat get() = record.format
    }

    /** The bytes could not be read, for [why]. */
    class ReadProblem(override val file: PendingFile, val why: ReadFailure) : FileOutcome

    /** Details, decode or render gave Damaged. */
    class Damaged(override val file: PendingFile) : FileOutcome
}
