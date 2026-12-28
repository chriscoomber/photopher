package photopher.ui.review

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import photopher.core.ports.TargetSize
import photopher.services.photo.ImageResult
import photopher.services.review.LeftOutFolder
import photopher.services.review.LeftOutItem
import photopher.services.review.LeftOutReview
import photopher.ui.nav.Section
import photopher.ui.photo.PictureConverter
import photopher.ui.photo.PictureView

/** The list of left-out images. */
sealed interface LeftOutList {
    /** Not read yet: only the heading is drawn. */
    data object Loading : LeftOutList

    /** The [folders] in the order shown; empty when nothing is left out. */
    data class Loaded(val folders: List<LeftOutFolder>) : LeftOutList {
        /** How many images there are in all the folders. */
        val images: Int = folders.sumOf { it.images.size }
    }
}

/**
 * The image in the picture area. [press] counts the presses of **Show** since the screen opened, so the screen can
 * tell a new press on the same row (it brings the row into view again).
 */
data class ShownImage(val item: LeftOutItem, val picture: PictureView, val press: Int)

/**
 * The state holder of Images left out. The list is read each time [section] turns to it, and no image is opened
 * until [show]; leaving drops both and cancels any read still going. Images are read to fit [viewTarget] (the
 * screen's size), so resizing the window needs no new read, and only the one shown is held.
 *
 * Main thread only: [show] is called from the UI and [scope] runs on the main thread. An image that can't be read is
 * shown as damaged. Unexpected failures (a catalog read that throws) are not caught: they reach [scope]'s handling
 * of uncaught failures, as in the photo view.
 */
class ReviewState(
    section: StateFlow<Section>,
    private val review: LeftOutReview,
    private val converter: PictureConverter,
    private val viewTarget: TargetSize,
    private val scope: CoroutineScope,
) {
    private val listState = MutableStateFlow<LeftOutList>(LeftOutList.Loading)
    private val shownState = MutableStateFlow<ShownImage?>(null)
    private var reading: Job? = null
    private var presses = 0

    /** The list to draw. */
    val list: StateFlow<LeftOutList> get() = listState

    /** The image in the picture area; null until **Show** is first pressed. */
    val shown: StateFlow<ShownImage?> get() = shownState

    init {
        scope.launch {
            section.collectLatest { now ->
                clear()
                if (now == Section.LEFT_OUT) listState.value = LeftOutList.Loaded(review.leftOut())
            }
        }
    }

    /** Shows [item] in place of the image shown now, if any, and cancels that one's read if it is still going. */
    fun show(item: LeftOutItem) {
        reading?.cancel()
        val loading = ShownImage(item, PictureView.Loading, ++presses)
        shownState.value = loading
        reading = scope.launch {
            val picture = when (val result = review.show(item.id, viewTarget)) {
                is ImageResult.Loaded -> PictureView.Shown(converter.toBitmap(result.picture))
                ImageResult.Damaged -> PictureView.Damaged
            }
            shownState.value = loading.copy(picture = picture)
        }
    }

    private fun clear() {
        reading?.cancel()
        presses = 0
        shownState.value = null
        listState.value = LeftOutList.Loading
    }
}
