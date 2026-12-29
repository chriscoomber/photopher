package photopher.ui.select

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import photopher.core.photo.PhotoId

/** Whether she is selecting. The caller is drawn again only when that changes, not at every tick. */
@Composable
fun SelectionState.selectingNow(): Boolean {
    val photos = photos.collectAsState()
    val selecting by remember(photos) { derivedStateOf { photos.value != null } }
    return selecting
}

/**
 * Whether photo [id] is ticked in [photos]; null while not selecting. The caller is drawn again only when the answer for its own
 * photo changes, so a tick draws one tile again and not the grid. That is why it takes the state and not the set in it.
 */
@Composable
fun tickedNow(id: PhotoId, photos: State<Set<PhotoId>?>): Boolean? {
    val ticked by remember(id, photos) { derivedStateOf { photos.value?.contains(id) } }
    return ticked
}
