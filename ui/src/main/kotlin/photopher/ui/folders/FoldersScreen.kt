package photopher.ui.folders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.grouping.ChosenFolder
import photopher.core.place.TrackedFolderId
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.FolderRowCard
import photopher.ui.kit.FoldersEmptyPage
import photopher.ui.kit.FoldersPage
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitIcon
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_a_folder
import photopher.ui.strings.change_name
import photopher.ui.strings.folder_inside_another
import photopher.ui.strings.folders
import photopher.ui.strings.folders_checked
import photopher.ui.strings.folders_empty
import photopher.ui.strings.folders_intro
import photopher.ui.strings.look_for_new_photos
import photopher.ui.strings.stop_using_folder
import photopher.ui.strings.tile_photo_count

/** The test tag of the Folders screen's **+ Add a folder**. */
const val FOLDERS_ADD_TAG = "foldersAdd"

/** The test tag of the row of the chosen folder [id]. */
fun folderRowTag(id: TrackedFolderId): String = "folderRow-${id.value}"

/** The test tag of **Change name** in the row of the chosen folder [id]. */
fun changeNameTag(id: TrackedFolderId): String = "changeName-${id.value}"

/** The test tag of **Stop using this folder** in the row of the chosen folder [id]. */
fun stopUsingTag(id: TrackedFolderId): String = "stopUsing-${id.value}"

/**
 * The Folders screen: every folder Photopher looks in, with **Change name** ([onChangeName]) and **Stop using this folder**
 * ([onStopUsing]), which both only open a dialog, in each row, and **+ Add a folder**
 * ([onAddFolder]). Without folders it says so and offers only that. [bottomRoom] is kept free for the message bar.
 * Nothing is drawn for the moment until the rows of [state] are worked out.
 */
@Composable
fun FoldersScreen(
    state: FoldersState, bottomRoom: Dp, onAddFolder: () -> Unit, onChangeName: (TrackedFolderId) -> Unit, onStopUsing: (TrackedFolderId) -> Unit,
) {
    val rows = state.rows.collectAsState().value ?: return
    val title = stringResource(Res.string.folders)
    val add = @Composable {
        KitButton(
            stringResource(Res.string.add_a_folder), ButtonKind.PRIMARY, icon = KitIcon.PLUS,
            modifier = Modifier.testTag(FOLDERS_ADD_TAG), onClick = onAddFolder,
        )
    }
    if (rows.isEmpty()) {
        FoldersEmptyPage(title, stringResource(Res.string.folders_empty), bottomRoom, add)
        return
    }
    val checked = Emphasis.fill(stringResource(Res.string.folders_checked), Emphasis.strong(stringResource(Res.string.look_for_new_photos)))
    FoldersPage(title, listOf(AnnotatedString(stringResource(Res.string.folders_intro)), checked), bottomRoom, add) {
        for (row in rows) {
            // By folder, so the focus stays on its button when a new name moves the row.
            key(row.folder.id) { FolderRow(row, onChangeName, onStopUsing) }
        }
    }
}

@Composable
private fun FolderRow(row: ChosenFolder, onChangeName: (TrackedFolderId) -> Unit, onStopUsing: (TrackedFolderId) -> Unit) {
    val id = row.folder.id
    FolderRowCard(
        name = row.folder.name,
        place = row.folder.path,
        status = pluralStringResource(Res.plurals.tile_photo_count, row.photoCount, Formats.count(row.photoCount)),
        note = row.insideOf?.let { Emphasis.fill(stringResource(Res.string.folder_inside_another), Emphasis.name(it)) },
        modifier = Modifier.testTag(folderRowTag(id)),
    ) {
        KitButton(stringResource(Res.string.change_name), ButtonKind.SECONDARY, modifier = Modifier.testTag(changeNameTag(id))) { onChangeName(id) }
        KitButton(stringResource(Res.string.stop_using_folder), ButtonKind.SECONDARY, modifier = Modifier.testTag(stopUsingTag(id))) { onStopUsing(id) }
    }
}
