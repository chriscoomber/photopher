package photopher.app.ai

import photopher.app.EditionContext
import photopher.app.EditionFeatures
import photopher.app.launchPhotopher

/** The AI edition's entry point: the shared app plus the AI edition's parts. */
fun main() = launchPhotopher(::aiEditionFeatures)

/**
 * The AI edition's parts: its analyzer only. Kept apart from `main` so the end-to-end test uses
 * the same wiring.
 *
 * No analyzer is wired yet: the CLIP image encoder and its wrapper arrive with the `ai` module's
 * real code. Until then the edition runs as the shared app and loads no model.
 */
fun aiEditionFeatures(@Suppress("UNUSED_PARAMETER") context: EditionContext) = EditionFeatures(analyzers = emptyList())
