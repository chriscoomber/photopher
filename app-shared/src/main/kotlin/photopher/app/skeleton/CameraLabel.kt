package photopher.app.skeleton

import photopher.core.photo.Camera

/**
 * "Make Model"; the model alone when it already starts with the make (ignoring case); whichever
 * one is recorded; null when neither is.
 */
fun cameraLabel(camera: Camera): String? {
    val make = camera.make
    val model = camera.model
    return when {
        make != null && model != null -> if (model.startsWith(make, ignoreCase = true)) model else "$make $model"
        else -> make ?: model
    }
}
