package photopher.ai.clip

import java.nio.file.Path

/** The outcome of opening the CLIP model: a closed set, so callers must handle each case. */
sealed interface ClipOpenResult {
    /** The model is open and its input and output shapes are the expected ones. */
    data object Opened : ClipOpenResult

    /** There is no file at [file]. */
    data class FileMissing(val file: Path) : ClipOpenResult

    /** The file or ONNX Runtime could not be used; [reason] is for a developer, not for the user. */
    data class Unusable(val reason: String) : ClipOpenResult
}
