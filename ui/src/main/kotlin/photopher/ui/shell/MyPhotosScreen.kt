package photopher.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.flow.StateFlow
import photopher.core.library.LibrarySnapshot
import photopher.core.album.AlbumId
import photopher.core.work.LockKind
import photopher.ui.albums.AlbumFlow
import photopher.ui.albums.AlbumScreen
import photopher.ui.albums.AlbumsState
import photopher.ui.browse.BrowseContent
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.ShowBy
import photopher.ui.browse.BrowseState
import photopher.ui.browse.BrowseView
import photopher.ui.browse.ShowByChoice
import photopher.ui.browse.ThumbCache
import org.jetbrains.compose.resources.pluralStringResource
import photopher.ui.dialogs.AddFolderFlow
import photopher.ui.folders.ChangeNameFlow
import photopher.ui.folders.FoldersScreen
import photopher.ui.folders.FoldersState
import photopher.ui.folders.StopFolderFlow
import photopher.ui.kit.BusySign
import photopher.ui.kit.BarsOverGrid
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.JoinedChoice
import photopher.ui.kit.JoinedChoices
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitIcon
import photopher.ui.kit.KitText
import photopher.ui.kit.MessageBarHost
import photopher.ui.kit.MessageButton
import photopher.ui.select.SelectedPerGroup
import photopher.ui.select.SelectionState
import photopher.ui.select.selectingNow
import photopher.ui.settings.SettingsScreen
import photopher.ui.settings.SettingsState
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_a_folder
import photopher.ui.strings.add_to_album
import photopher.ui.strings.albums
import photopher.ui.strings.check_them
import photopher.ui.strings.delete_album
import photopher.ui.strings.first_scan_heading
import photopher.ui.strings.first_scan_note_after_count
import photopher.ui.strings.first_scan_note_alone
import photopher.ui.strings.first_scan_second_line
import photopher.ui.strings.folder_added_already_inside
import photopher.ui.strings.folder_added_found
import photopher.ui.strings.folder_added_heading
import photopher.ui.strings.folder_added_nothing_found
import photopher.ui.strings.folder_added_only_left_out
import photopher.ui.strings.folder_added_second_line
import photopher.ui.strings.folders
import photopher.ui.strings.group_emptied
import photopher.ui.strings.left_out_entry
import photopher.ui.strings.left_out_entry_none
import photopher.ui.strings.message_added_to_album
import photopher.ui.strings.message_album_deleted
import photopher.ui.strings.message_album_deleted_empty
import photopher.ui.strings.message_cant_copy
import photopher.ui.strings.message_cant_copy_with_reason
import photopher.ui.strings.message_copied
import photopher.ui.strings.message_folder_stopped
import photopher.ui.strings.message_ok
import photopher.ui.strings.message_photos_added
import photopher.ui.strings.message_photos_already_in
import photopher.ui.strings.look_for_new_photos
import photopher.ui.strings.look_heading
import photopher.ui.strings.look_needs_folder
import photopher.ui.strings.look_second_line
import photopher.ui.strings.looked_found
import photopher.ui.strings.looked_left_out
import photopher.ui.strings.looked_none_found
import photopher.ui.strings.looked_not_reached
import photopher.ui.strings.looked_nothing_reached
import photopher.ui.strings.message_show_them
import photopher.ui.strings.name_list
import photopher.ui.strings.name_list_last
import photopher.ui.strings.message_taken_out
import photopher.ui.strings.message_taken_out_of_albums
import photopher.ui.kit.MessageRow
import photopher.ui.kit.PathRow
import photopher.ui.kit.PathRowPart
import photopher.ui.kit.PathRowUp
import photopher.ui.photo.PhotoView
import photopher.ui.photo.PhotoViewState
import photopher.ui.kit.PlaceItem
import photopher.ui.kit.PlainBackground
import photopher.ui.kit.ProgressPanel
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.review.ReviewScreen
import photopher.ui.review.ReviewState
import photopher.ui.kit.SelectionBar
import photopher.ui.kit.SideBarFrame
import photopher.ui.kit.SideBarScroll
import photopher.ui.kit.TextKind
import photopher.ui.kit.TextTone
import photopher.ui.kit.TopBar
import photopher.ui.kit.Veil
import photopher.ui.kit.gridMessageRoom
import photopher.ui.kit.photoViewMessageRoom
import photopher.ui.strings.message_taken_out_of_this_album
import photopher.ui.strings.my_photos
import photopher.ui.strings.new_album
import photopher.ui.strings.no_albums_yet
import photopher.ui.strings.not_available_while_selecting
import photopher.ui.strings.open_photo_removed
import photopher.ui.strings.open_photo_removed_from_album
import photopher.ui.strings.photo_gone_copy
import photopher.ui.strings.photo_gone_from_album
import photopher.ui.strings.photo_gone_open
import photopher.ui.strings.photo_gone_show
import photopher.ui.strings.path_separator
import photopher.ui.strings.photo_damaged_body
import photopher.ui.strings.photos_selected
import photopher.ui.strings.progress_count
import photopher.ui.strings.rename_album
import photopher.ui.strings.select
import photopher.ui.strings.settings
import photopher.ui.strings.selecting_help
import photopher.ui.strings.selecting_photos
import photopher.ui.strings.show_by
import photopher.ui.strings.show_by_all_photos
import photopher.ui.strings.show_by_camera
import photopher.ui.strings.show_by_date_taken
import photopher.ui.strings.show_by_folder
import photopher.ui.strings.startup_check_heading
import photopher.ui.strings.startup_check_second_line
import photopher.ui.strings.stop_selecting
import photopher.ui.strings.undo
import photopher.ui.strings.up_to
import photopher.ui.theme.Theme

/** The test tag of the top bar's **+ Add a folder**. */
const val ADD_FOLDER_TAG = "addFolder"

/** The test tag of the top bar's **Select**. */
const val SELECT_TAG = "select"

/** The test tag of the selection bar's **Add to album…**. */
const val ADD_SELECTION_TAG = "addSelection"

/** The test tag of the selection bar's **Stop selecting**. */
const val STOP_SELECTING_TAG = "stopSelecting"

/** The test tag of the album's **Rename album** in the top bar. */
const val RENAME_ALBUM_TAG = "renameAlbum"

/** The test tag of the album's **Delete album** in the top bar. */
const val DELETE_ALBUM_TAG = "deleteAlbum"

/** The test tag of the side bar's way to My photos. */
const val MY_PHOTOS_TAG = "sideBarMyPhotos"

/** The test tag of the side bar's **Look for new photos**. */
const val LOOK_TAG = "sideBarLook"

/** The test tag of the side bar's way to the left-out images. */
const val LEFT_OUT_TAG = "sideBarLeftOut"

/** The test tag of the side bar's way to Folders. */
const val FOLDERS_TAG = "sideBarFolders"

/** The test tag of the side bar's way to Settings. */
const val SETTINGS_TAG = "sideBarSettings"

/** The test tag of the side bar's **+ New album**. */
const val NEW_ALBUM_TAG = "sideBarNewAlbum"

/** The test tag of the side bar's way to album [id]. */
fun sideBarAlbumTag(id: AlbumId): String = "sideBarAlbum-${id.value}"

/**
 * The window after Welcome: the side bar and the place it shows, My photos (the path row and the content), an album
 * ([albums], with **Rename album**, **Delete album** and **+ Add a folder** in its top bar), Images left out ([review]), Folders
 * ([folders], whose rows open [changeName]'s and [stopFolder]'s dialogs, which the caller draws over all this) or Settings ([settings]), with the scan lock over them.
 * While locked a veil covers the side bar and the main column; the busy sign sits in the content area and the progress panel at the top
 * of the main column, above the veil. [nav] is where the user is; the path row and the tiles move it. The top bar,
 * over the path row at every level and over the empty states, holds Show by ([showBy]), **Select** and **+ Add a folder**
 * ([addFolder], as do the empty states). While [selecting] the selection bar takes its place, Show by moves to the path row, the ways to
 * places without selecting are greyed out, adding a folder is hidden and the group tiles say how many are selected ([selectedPerGroup]).
 * While a photo is open ([photoView]) the photo view takes the place of the top bar, the path row and the grid;
 * [onFullWindow] is its **Show in full window**. The caller then shows full window mode instead of all this, so a message
 * showing, or raised meanwhile, waits for the way back. The message bar
 * from [messages] sits at the bottom of the main column, over either, and they keep room for it: its notices in
 * their order, then the action message; **Show them** and **Check them** go through [after]. The side bar's entry for
 * the left-out images counts those of the library [snapshot], also while a scan is still finding them. New albums,
 * adding the open photo to one, and renaming and deleting the one shown go through [albumFlow], whose dialogs the caller
 * draws over all this. The second click of a double-click, as [doublePress] knows it, presses nothing the dialog had covered;
 * [spots] keeps it from the photos and tiles while selecting, inside a window that has `ignoresSecondAtSpot`.
 * [onMessagePressed] is called after a message's button, which goes with its message, and after one that goes in Settings: the caller takes the focus from it.
 */
@Composable
fun MyPhotosScreen(
    shell: ShellState,
    look: LookForNewPhotosFlow,
    browse: BrowseState,
    nav: NavState,
    showBy: ShowByChoice,
    cache: ThumbCache,
    photoView: PhotoViewState,
    messages: MessagesState,
    addFolder: AddFolderFlow,
    after: AfterChange,
    review: ReviewState,
    folders: FoldersState,
    changeName: ChangeNameFlow,
    stopFolder: StopFolderFlow,
    settings: SettingsState,
    snapshot: StateFlow<LibrarySnapshot>,
    albums: AlbumsState,
    albumFlow: AlbumFlow,
    selecting: SelectionState,
    selectedPerGroup: SelectedPerGroup,
    doublePress: DoublePressGuard,
    spots: SameSpotGuard,
    onFullWindow: () -> Unit,
    onMessagePressed: () -> Unit,
) {
    val section by nav.section.collectAsState()
    val locked by shell.locked.collectAsState()
    val overlay by shell.overlay.collectAsState()
    val view by browse.view.collectAsState()
    val openPhoto by nav.photo.collectAsState()
    val isSelecting = selecting.selectingNow()
    val action by messages.action.collectAsState()
    val notices by messages.notices.collectAsState()
    var barHeight by remember { mutableStateOf<Dp?>(null) }
    val title = stringResource(Res.string.my_photos)
    PlainBackground {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxHeight()) {
                SideBar(title, section, isSelecting, look, nav, snapshot, albums, albumFlow)
                if (locked) Veil(Modifier.matchParentSize())
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (section is Section.LeftOut) {
                    Box(Modifier.fillMaxSize()) {
                        ReviewScreen(review, barHeight)
                        if (locked) Veil(Modifier.matchParentSize())
                        if (overlay == LockOverlay.BusySign) BusySign()
                    }
                } else if (section is Section.Folders) {
                    Box(Modifier.fillMaxSize()) {
                        FoldersScreen(folders, gridMessageRoom(barHeight), addFolder::start, changeName::open, stopFolder::open)
                        if (locked) Veil(Modifier.matchParentSize())
                        if (overlay == LockOverlay.BusySign) BusySign()
                    }
                } else if (section is Section.Settings) {
                    Box(Modifier.fillMaxSize()) {
                        SettingsScreen(settings, gridMessageRoom(barHeight), onButtonGone = onMessagePressed)
                        if (locked) Veil(Modifier.matchParentSize())
                        if (overlay == LockOverlay.BusySign) BusySign()
                    }
                } else if (openPhoto != null) {
                    Box(Modifier.fillMaxSize()) {
                        PhotoView(photoView, photoViewMessageRoom(barHeight), barShowing = action != null || notices.isNotEmpty(), albumFlow::addPhoto, onFullWindow)
                        if (locked) Veil(Modifier.matchParentSize())
                        if (overlay == LockOverlay.BusySign) BusySign()
                    }
                } else {
                    val album = (section as? Section.Album)?.id
                    // Afresh between an album and My photos: the path row comes or goes, and a grid kept in the old layout would be
                    // measured once at the old height, which can move it from where it was scrolled to.
                    key(album == null) {
                        BarsOverGrid(
                            Modifier.fillMaxSize().ignoresSecondPress(doublePress),
                            pathOf = (view as? BrowseView.Level)?.level?.key,
                            // The bars change over one grid, in the same frame, so it stays scrolled to where it was.
                            bar = {
                                if (isSelecting) {
                                    PhotosSelectedBar(selecting, albumFlow)
                                } else {
                                    TopBar(leading = { if (album == null) ShowByButtons(nav, showBy) else AlbumButtons(album, albumFlow) }) {
                                        KitButton(
                                            stringResource(Res.string.select), ButtonKind.SECONDARY,
                                            modifier = Modifier.testTag(SELECT_TAG), onClick = selecting::select,
                                        )
                                        KitButton(
                                            stringResource(Res.string.add_a_folder), ButtonKind.PRIMARY, icon = KitIcon.PLUS,
                                            modifier = Modifier.testTag(ADD_FOLDER_TAG), onClick = addFolder::start,
                                        )
                                    }
                                }
                                if (locked) Veil(Modifier.matchParentSize())
                            },
                            pathRow = {
                                if (album == null) MyPhotosPathRow((view as? BrowseView.Level)?.level, nav, showBy.takeIf { isSelecting })
                                if (locked) Veil(Modifier.matchParentSize())
                            },
                            grid = {
                                Box(Modifier.fillMaxSize()) {
                                    if (album == null) {
                                        BrowseContent(
                                            browse, nav, selecting, selectedPerGroup, spots, cache, gridMessageRoom(barHeight), addFolder::start, nav::goToLeftOut,
                                        )
                                    } else {
                                        AlbumScreen(album, albums, nav, selecting, spots, cache, gridMessageRoom(barHeight))
                                    }
                                    if (locked) Veil(Modifier.matchParentSize())
                                    if (overlay == LockOverlay.BusySign) BusySign()
                                }
                            },
                        )
                    }
                }
                val rows = MessageSlot.stackOf(notices, action).map { slot ->
                    when (slot) {
                        is MessageSlot.OfNotice -> noticeRow(slot.notice, messages, after, doublePress, canCheck = !isSelecting)
                        is MessageSlot.OfAction -> actionRow(slot.message, messages, photoView, albumFlow)
                    }
                }
                MessageBarHost(rows, onMessagePressed) { barHeight = it }
                (overlay as? LockOverlay.Panel)?.let { panel ->
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(Theme.spacing.s4)) { LockPanel(panel) }
                }
            }
        }
    }
}

/**
 * The side bar: My photos at the top, the albums, which scroll by themselves when there are too many, and pinned at the
 * bottom **Look for new photos** ([look]), which needs a folder, and the way to the left-out images, whose words are the count, to Folders
 * and to Settings. While [isSelecting], what can't be used then is greyed out,
 * and a line at the very bottom says so.
 */
@Composable
private fun SideBar(
    myPhotos: String,
    section: Section,
    isSelecting: Boolean,
    look: LookForNewPhotosFlow,
    nav: NavState,
    snapshot: StateFlow<LibrarySnapshot>,
    albums: AlbumsState,
    albumFlow: AlbumFlow,
) {
    val library by snapshot.collectAsState()
    val leftOut = library.leftOutCount
    SideBarFrame {
        PlaceItem(myPhotos, current = section == Section.MyPhotos, Modifier.testTag(MY_PHOTOS_TAG), onClick = nav::goToMyPhotos)
        SideBarScroll(Modifier.weight(1f)) { AlbumPlaces(section, isSelecting, nav, albums, albumFlow) }
        Spacer(Modifier.height(Theme.spacing.s2))
        val hasFolders = library.trackedFolders.isNotEmpty()
        KitButton(
            stringResource(Res.string.look_for_new_photos), ButtonKind.SIDE_BAR_ACTION, enabled = hasFolders && !isSelecting, icon = KitIcon.LOOK_AGAIN,
            modifier = Modifier.fillMaxWidth().testTag(LOOK_TAG), onClick = look::start,
        )
        if (!hasFolders) {
            KitText(
                stringResource(Res.string.look_needs_folder), TextKind.SMALL, TextTone.MUTED, modifier = Modifier.padding(top = Theme.spacing.s1),
            )
        }
        Spacer(Modifier.height(Theme.spacing.s4))
        PlaceItem(
            if (leftOut == 0) stringResource(Res.string.left_out_entry_none) else pluralStringResource(Res.plurals.left_out_entry, leftOut, Formats.count(leftOut)),
            current = section == Section.LeftOut,
            modifier = Modifier.testTag(LEFT_OUT_TAG),
            enabled = !isSelecting,
            warning = leftOut > 0,
            // Already there: nothing to do.
            onClick = { if (section != Section.LeftOut) nav.goToLeftOut() },
        )
        Spacer(Modifier.height(Theme.spacing.s2))
        PlaceItem(
            stringResource(Res.string.folders), current = section == Section.Folders, modifier = Modifier.testTag(FOLDERS_TAG), enabled = !isSelecting,
            onClick = { if (section != Section.Folders) nav.goToFolders() },
        )
        Spacer(Modifier.height(Theme.spacing.s2))
        PlaceItem(
            stringResource(Res.string.settings), current = section == Section.Settings, modifier = Modifier.testTag(SETTINGS_TAG), enabled = !isSelecting,
            onClick = { if (section != Section.Settings) nav.goToSettings() },
        )
        if (isSelecting) {
            KitText(
                stringResource(Res.string.not_available_while_selecting), TextKind.SMALL, TextTone.MUTED,
                modifier = Modifier.padding(top = Theme.spacing.s2),
            )
        }
    }
}

/** The albums' part of the side bar: every album, A to Z, then **+ New album**, and under it a line saying so when there are none. */
@Composable
private fun AlbumPlaces(section: Section, isSelecting: Boolean, nav: NavState, albums: AlbumsState, albumFlow: AlbumFlow) {
    val list by albums.list.collectAsState()
    KitText(stringResource(Res.string.albums), TextKind.SMALL_SEMIBOLD, TextTone.MUTED, modifier = Modifier.padding(top = Theme.spacing.s2))
    for (album in list) {
        val place = Section.Album(album.id)
        PlaceItem(
            album.name, current = section == place, modifier = Modifier.testTag(sideBarAlbumTag(album.id)), userData = true,
            // Already there: nothing to do.
            onClick = { if (section != place) nav.goToAlbum(album.id) },
        )
    }
    PlaceItem(
        stringResource(Res.string.new_album), current = false, modifier = Modifier.testTag(NEW_ALBUM_TAG), enabled = !isSelecting, icon = KitIcon.PLUS,
        onClick = albumFlow::newAlbum,
    )
    if (list.isEmpty()) KitText(stringResource(Res.string.no_albums_yet), TextKind.SMALL, TextTone.MUTED)
}

/** The selection bar: how many photos are ticked, adding them to an album (greyed out at none), and stopping. */
@Composable
private fun PhotosSelectedBar(selecting: SelectionState, albumFlow: AlbumFlow) {
    val photos by selecting.photos.collectAsState()
    val count = photos.orEmpty().size
    SelectionBar(
        stringResource(Res.string.selecting_photos), pluralStringResource(Res.plurals.photos_selected, count, Formats.count(count)),
        stringResource(Res.string.selecting_help),
    ) {
        KitButton(
            stringResource(Res.string.add_to_album), ButtonKind.ON_INK_MAIN, enabled = count > 0,
            modifier = Modifier.testTag(ADD_SELECTION_TAG), onClick = albumFlow::addSelection,
        )
        KitButton(
            stringResource(Res.string.stop_selecting), ButtonKind.ON_INK,
            modifier = Modifier.testTag(STOP_SELECTING_TAG), onClick = selecting::stop,
        )
    }
}

/** What can be done to the album [id] itself. Both only open a dialog, so neither is emphasised. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumButtons(id: AlbumId, albumFlow: AlbumFlow) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s3), verticalArrangement = Arrangement.spacedBy(Theme.spacing.s3)) {
        KitButton(stringResource(Res.string.rename_album), ButtonKind.SECONDARY, modifier = Modifier.testTag(RENAME_ALBUM_TAG)) { albumFlow.rename(id) }
        KitButton(stringResource(Res.string.delete_album), ButtonKind.SECONDARY, modifier = Modifier.testTag(DELETE_ALBUM_TAG)) { albumFlow.delete(id) }
    }
}

/** **Show by**: the choice marked is the one the level on screen belongs to, so it changes together with it. */
@Composable
private fun ShowByButtons(nav: NavState, showBy: ShowByChoice) {
    val shown by nav.shown.collectAsState()
    // Until the first level is worked out nothing else is drawn, and the choice is the one it will have.
    val inForce = shown?.level?.key?.showBy ?: nav.showBy
    JoinedChoices(
        stringResource(Res.string.show_by),
        ShowBy.entries.map { choice ->
            val words = when (choice) {
                ShowBy.FOLDER -> Res.string.show_by_folder
                ShowBy.DATE_TAKEN -> Res.string.show_by_date_taken
                ShowBy.CAMERA -> Res.string.show_by_camera
                ShowBy.ALL_PHOTOS -> Res.string.show_by_all_photos
            }
            JoinedChoice(stringResource(words), chosen = choice == inForce) { showBy.choose(choice) }
        },
    )
}

/**
 * The path row for [level] (null while nothing is shown, which is the top level): "My photos" alone at the top; inside
 * a group, **Up to** the level above, every earlier part as a button and, by folder, the folder's full place under the path.
 * With [showBy] given, Show by is at its right end, as the top bar is not there then.
 */
@Composable
private fun MyPhotosPathRow(level: GroupLevel?, nav: NavState, showBy: ShowByChoice?) {
    val end: (@Composable () -> Unit)? = showBy?.let { { ShowByButtons(nav, it) } }
    val myPhotos = stringResource(Res.string.my_photos)
    val separator = stringResource(Res.string.path_separator)
    val path = level?.path.orEmpty()
    if (path.isEmpty()) {
        PathRow(up = null, parts = emptyList(), separator = separator, current = myPhotos, currentIsUserData = false, place = null, end = end)
        return
    }
    val parentName = if (path.size == 1) myPhotos else path[path.size - 2].name
    val earlier = listOf(PathRowPart(myPhotos, userData = false) { nav.goTo(null) }) +
        path.dropLast(1).map { part -> PathRowPart(part.name, userData = true) { nav.goTo(part.key) } }
    PathRow(
        up = PathRowUp(stringResource(Res.string.up_to, parentName), nav::up),
        parts = earlier,
        separator = separator,
        current = path.last().name,
        currentIsUserData = true,
        place = level?.place,
        end = end,
    )
}

/** The message bar row for [message], with **OK** dismissing it, and **Undo** when what it says can be undone, by [photoView] or [albumFlow]. */
@Composable
private fun actionRow(message: ActionMessage, messages: MessagesState, photoView: PhotoViewState, albumFlow: AlbumFlow): MessageRow {
    val ok = MessageButton(stringResource(Res.string.message_ok), main = true, onClick = messages::ok)
    val undoWords = stringResource(Res.string.undo)
    fun undoAndOk(undo: () -> Unit) = listOf(MessageButton(undoWords, main = false, onClick = undo), ok)
    return when (message) {
        is ActionMessage.TakenOut -> MessageRow(
            Emphasis.fill(
                stringResource(if (message.wasInAlbum) Res.string.message_taken_out_of_albums else Res.string.message_taken_out),
                Emphasis.name(message.fileName),
            ),
            undoAndOk { photoView.undo(message) },
        )
        is ActionMessage.AddedToAlbum -> MessageRow(addedWords(message), undoAndOk { albumFlow.undo(message) })
        is ActionMessage.TakenOutOfAlbum -> MessageRow(
            Emphasis.fill(stringResource(Res.string.message_taken_out_of_this_album), Emphasis.name(message.album)),
            undoAndOk { photoView.undo(message) },
        )
        is ActionMessage.AlbumDeleted -> {
            val words = if (message.photoCount == 0) {
                stringResource(Res.string.message_album_deleted_empty)
            } else {
                pluralStringResource(Res.plurals.message_album_deleted, message.photoCount)
            }
            MessageRow(Emphasis.fill(words, Emphasis.name(message.album)), listOf(ok))
        }
        is ActionMessage.FolderStopped -> MessageRow(
            Emphasis.fill(stringResource(Res.string.message_folder_stopped), Emphasis.name(message.name)), listOf(ok),
        )
        ActionMessage.Copied -> MessageRow(AnnotatedString(stringResource(Res.string.message_copied)), listOf(ok))
        is ActionMessage.CantCopy -> {
            val words = when (message.reason) {
                null -> stringResource(Res.string.message_cant_copy)
                CantCopyReason.DAMAGED -> stringResource(Res.string.message_cant_copy_with_reason, stringResource(Res.string.photo_damaged_body))
            }
            MessageRow(AnnotatedString(words), listOf(ok))
        }
    }
}

/**
 * How many photos were added and how many were in the album before, each in the singular or plural by itself. One photo by itself
 * needs no number.
 */
@Composable
private fun addedWords(message: ActionMessage.AddedToAlbum): AnnotatedString {
    val album = Emphasis.name(message.name)
    val added = message.added.size
    if (added == 1 && message.alreadyIn == 0) return Emphasis.fill(stringResource(Res.string.message_added_to_album), album)
    val words = Emphasis.fill(pluralStringResource(Res.plurals.message_photos_added, added), Emphasis.plain(Formats.count(added)), album)
    if (message.alreadyIn == 0) return words
    return words + AnnotatedString(" " + pluralStringResource(Res.plurals.message_photos_already_in, message.alreadyIn, Formats.count(message.alreadyIn)))
}

/**
 * The message bar row for [notice]: its words, any buttons of its own, and **OK** dismissing it. **Check them** works while [canCheck].
 * The messages of a photo found gone come so soon after a click on its tile that they can appear under a double-click: its second click, as
 * [doublePress] knows it, must not take away a message she has not seen.
 */
@Composable
private fun noticeRow(notice: Notice, messages: MessagesState, after: AfterChange, doublePress: DoublePressGuard, canCheck: Boolean): MessageRow {
    val comesAtOnce = notice is PhotoFileGoneNotice || notice is GroupEmptiedNotice
    val ok = MessageButton(stringResource(Res.string.message_ok), main = true) { if (!comesAtOnce || !doublePress.isHolding) messages.dismiss(notice) }
    return when (notice) {
        // Exhaustive over the sealed notices: a new notice must add its row here.
        is OpenPhotoRemovedNotice -> MessageRow(openPhotoRemovedWords(notice), listOf(ok))
        is PhotoFileGoneNotice -> MessageRow(photoFileGoneWords(notice), listOf(ok))
        GroupEmptiedNotice -> MessageRow(AnnotatedString(stringResource(Res.string.group_emptied)), listOf(ok))
        is FolderAddedNotice -> folderAddedRow(notice, ok, after, canCheck)
        is LookedForNewPhotosNotice -> MessageRow(lookedWords(notice.outcome), listOf(ok))
    }
}

@Composable
private fun openPhotoRemovedWords(notice: OpenPhotoRemovedNotice): AnnotatedString {
    val photo = Emphasis.name(notice.fileName)
    val album = notice.album ?: return Emphasis.fill(stringResource(Res.string.open_photo_removed), photo)
    return Emphasis.fill(stringResource(Res.string.open_photo_removed_from_album), photo, Emphasis.name(album))
}

@Composable
private fun photoFileGoneWords(notice: PhotoFileGoneNotice): AnnotatedString {
    val couldNot = when (notice.use) {
        PhotoUse.OPEN -> Res.string.photo_gone_open
        PhotoUse.SHOW -> Res.string.photo_gone_show
        PhotoUse.COPY -> Res.string.photo_gone_copy
    }
    val words = Emphasis.fill(stringResource(couldNot), Emphasis.name(notice.fileName))
    val album = notice.album ?: return words
    return words + AnnotatedString(" ") + Emphasis.fill(stringResource(Res.string.photo_gone_from_album), Emphasis.name(album))
}

/** What the look found, what it left out and where it couldn't look, each only when there is something to say, but always what it found. */
@Composable
private fun lookedWords(outcome: LookedForNewPhotosNotice.Outcome): AnnotatedString = when (outcome) {
    LookedForNewPhotosNotice.Outcome.NothingReached -> AnnotatedString(stringResource(Res.string.looked_nothing_reached))
    is LookedForNewPhotosNotice.Outcome.Looked -> buildAnnotatedString {
        val (photos, leftOut, notReached) = outcome
        append(if (photos == 0) stringResource(Res.string.looked_none_found) else pluralStringResource(Res.plurals.looked_found, photos, Formats.count(photos)))
        if (leftOut > 0) append(" " + pluralStringResource(Res.plurals.looked_left_out, leftOut, Formats.count(leftOut)))
        if (notReached.isNotEmpty()) {
            val names = Emphasis.names(notReached, stringResource(Res.string.name_list), last = stringResource(Res.string.name_list_last))
            append(" ")
            append(Emphasis.fill(pluralStringResource(Res.plurals.looked_not_reached, notReached.size), names))
        }
    }
}

@Composable
private fun folderAddedRow(notice: FolderAddedNotice, ok: MessageButton, after: AfterChange, canCheck: Boolean): MessageRow =
    when (val outcome = notice.outcome) {
        is FolderAddedNotice.Found -> MessageRow(
            Emphasis.fill(
                pluralStringResource(Res.plurals.folder_added_found, outcome.photos),
                Emphasis.name(notice.name),
                Emphasis.plain(Formats.count(outcome.photos)),
            ),
            listOf(MessageButton(stringResource(Res.string.message_show_them), main = false) { after.showThem(notice) }, ok),
        )
        is FolderAddedNotice.OnlyLeftOut -> MessageRow(
            Emphasis.fill(
                pluralStringResource(Res.plurals.folder_added_only_left_out, outcome.images),
                Emphasis.name(notice.name),
                Emphasis.plain(Formats.count(outcome.images)),
            ),
            listOf(MessageButton(stringResource(Res.string.check_them), main = false, enabled = canCheck, onClick = after::checkThem), ok),
        )
        FolderAddedNotice.NothingFound -> MessageRow(
            Emphasis.fill(stringResource(Res.string.folder_added_nothing_found), Emphasis.name(notice.name)),
            listOf(ok),
        )
        is FolderAddedNotice.AlreadyInside -> MessageRow(
            Emphasis.fill(stringResource(Res.string.folder_added_already_inside), Emphasis.name(notice.name), Emphasis.name(outcome.outerName)),
            listOf(ok),
        )
    }

@Composable
private fun LockPanel(panel: LockOverlay.Panel) {
    when (panel.kind) {
        LockKind.FIRST_SCAN -> {
            val count = panel.count
            ProgressPanel(
                heading = stringResource(Res.string.first_scan_heading),
                secondLine = stringResource(Res.string.first_scan_second_line),
                fraction = panel.fraction,
                countText = count?.let { stringResource(Res.string.progress_count, Formats.count(it.done), Formats.count(it.aboutTotal)) },
                note = stringResource(if (count == null) Res.string.first_scan_note_alone else Res.string.first_scan_note_after_count),
            )
        }
        // Every other lock's layout: its own second line, and the count alone on the last line.
        LockKind.STARTUP_CHECK -> ProgressPanel(
            heading = stringResource(Res.string.startup_check_heading),
            secondLine = stringResource(Res.string.startup_check_second_line),
            fraction = panel.fraction,
            countText = panel.count?.let { stringResource(Res.string.progress_count, Formats.count(it.done), Formats.count(it.aboutTotal)) },
        )
        LockKind.LOOK_FOR_NEW_PHOTOS -> ProgressPanel(
            heading = stringResource(Res.string.look_heading),
            secondLine = stringResource(Res.string.look_second_line),
            fraction = panel.fraction,
            countText = panel.count?.let { stringResource(Res.string.progress_count, Formats.count(it.done), Formats.count(it.aboutTotal)) },
        )
        LockKind.FOLDER_ADDED -> ProgressPanel(
            heading = stringResource(Res.string.folder_added_heading, panel.folderName.orEmpty()),
            secondLine = stringResource(Res.string.folder_added_second_line),
            fraction = panel.fraction,
            countText = panel.count?.let { stringResource(Res.string.progress_count, Formats.count(it.done), Formats.count(it.aboutTotal)) },
        )
    }
}
