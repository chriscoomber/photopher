package photopher.app.ai

import photopher.ai.clip.ClipImageEmbedder
import photopher.ai.clip.ClipModel
import photopher.ai.clip.ClipModelFiles
import photopher.app.EditionContext
import photopher.app.EditionFeatures
import photopher.app.launchPhotopher

/** The AI edition's entry point: the shared app plus the AI edition's parts. */
fun main() = launchPhotopher(::aiEditionFeatures)

/**
 * The AI edition's parts: its analyzer only. Kept apart from `main` so the end-to-end test uses
 * the same wiring.
 *
 * Building the analyzer loads no ONNX Runtime class: the session is made later, by the analyzer's
 * `prepare()`, after the shared start-up has set the library paths.
 */
fun aiEditionFeatures(context: EditionContext) = EditionFeatures(
    analyzers = listOf(
        ClipImageEmbedder(ClipModel(context.dirs.modelDir.resolve(ClipModelFiles.IMAGE_ENCODER)), context.dispatchers.ai),
    ),
)
