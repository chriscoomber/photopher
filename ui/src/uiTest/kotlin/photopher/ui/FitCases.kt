package photopher.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.Camera
import photopher.core.ports.KnownFolderKind
import photopher.core.work.LockKind
import photopher.ui.kit.EdgeSide
import photopher.ui.kit.KitSemantics
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import photopher.core.appearance.Appearance
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import photopher.ui.kit.NAME_BOX_TAG
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The window's content size for every layout check: the smallest the window can be. */
const val FIT_WIDTH = 1024
const val FIT_HEIGHT = 640

private const val LONG_NAME = "Holiday photos from the long summer trip with all the family"

/** The longest name a folder can have in Photopher: 40 letters. Real folder names on the computer can be longer. */
private val LONGEST_FRIENDLY_NAME = LONG_NAME.take(40)
private const val LONG_PLACE = "C:\\Users\\someone-with-a-long-name\\Documents\\Photos and Pictures\\From Many Years Ago\\Family Events"

/**
 * One screen state the layout must fit: how to put the window into it, the controls that must be in view, and
 * how many clickable controls there should be, photo tiles and the left-out list's buttons not counted: only those in
 * view are made. [leftOutParts] says how many buttons each heading and row of that list has, by its test tag. [uiTexts] are Photopher's own words
 * (changed by the pseudo-language);
 * [userTexts] are the user's own data (never changed). [enter] names the tiles to click, in turn, to reach the level
 * the case is about; [act] then does anything else the state needs (opening a dialog, raising a message).
 */
@OptIn(ExperimentalTestApi::class)
class FitCase(
    private val name: String,
    val startOnWelcome: Boolean,
    val uiTexts: List<String>,
    val userTexts: List<String>,
    val clickables: Int,
    val toggleables: Int = 0,
    val leftOutParts: Map<String, Int> = emptyMap(),
    val enter: List<String> = emptyList(),
    val act: DesktopComposeUiTest.(Rig) -> Unit = {},
    val build: DesktopComposeUiTest.() -> Rig,
) {
    override fun toString() = name
}

/** Opens the window in [appearance] and puts it into the state of [case], drawn and settled. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.putOnScreen(case: FitCase, appearance: Appearance) {
    val rig = case.build(this)
    showApp(rig, case.startOnWelcome, appearance)
    enterLevels(case)
    case.act(this, rig)
    awaitDrawn(case)
}

private fun longSuggestions() = listOf(
    suggestionOf("$LONG_NAME one", KnownFolderKind.PICTURES, "$LONG_PLACE\\One"),
    suggestionOf("$LONG_NAME two", KnownFolderKind.DESKTOP, "$LONG_PLACE\\Two"),
    suggestionOf("$LONG_NAME three", KnownFolderKind.DOWNLOADS, "$LONG_PLACE\\Three"),
)

private fun tileLibrary(): LibrarySnapshot = libraryOf(1, (1..12).map { "$LONG_NAME $it" }, photosPerFolder = 2)

/**
 * Two tiles with long names, which both fit in the window with larger text too: the lock cases stop the clock (the spinner never lets the
 * app go idle), and scrolling a tile into view needs the clock running.
 */
private fun lockedTileLibrary(): LibrarySnapshot = libraryOf(1, (1..2).map { "$LONG_NAME $it" }, photosPerFolder = 2)

private const val PICTURES = "C:\\Users\\someone\\Pictures"

/** Pictures, holding three sub-folders with long names and forty photos of its own. */
private fun levelLibrary(): LibrarySnapshot {
    val folders = listOf(folderNode(10, PICTURES)) + (1..3).map { folderNode(10L + it, "$PICTURES\\$LONG_NAME $it", parent = 10) }
    val photos = (1..40).map { photoSummary(it.toLong(), 10, "p$it.jpg") } + (1..3).map { photoSummary(100L + it, 10L + it, "s.jpg") }
    return snapshotOf(1, listOf(trackedFolder(1, PICTURES, "Pictures")), folders, photos)
}

private const val CHAIN_PLACE = "$LONG_PLACE\\Old phone backup from the family holidays\\DCIM pictures taken with the camera\\Camera roll of the summer"

/** A tracked folder holding only a chain of two more folders with long names, the last with photos and a sub-folder. */
private fun chainLibrary(): LibrarySnapshot {
    val first = "$LONG_PLACE\\Old phone backup from the family holidays"
    val second = "$first\\DCIM pictures taken with the camera"
    val folders = listOf(
        folderNode(10, first), folderNode(11, second, parent = 10), folderNode(12, CHAIN_PLACE, parent = 11),
        folderNode(13, "$CHAIN_PLACE\\$LONG_NAME", parent = 12),
    )
    val photos = (1..6).map { photoSummary(it.toLong(), 12, "p$it.jpg") } + photoSummary(50, 13, "x.jpg")
    return snapshotOf(1, listOf(trackedFolder(1, first, LONGEST_FRIENDLY_NAME)), folders, photos)
}

private val CHAIN_TILE = "$LONGEST_FRIENDLY_NAME › DCIM pictures taken with the camera › Camera roll of the summer"

/** Three folders deep, each with a long name and a photo of its own, under a tracked folder with a long name. */
private fun deepLibrary(): LibrarySnapshot {
    val one = "$LONG_PLACE\\$LONG_NAME one"
    val two = "$one\\$LONG_NAME two"
    val three = "$two\\$LONG_NAME three"
    val folders = listOf(folderNode(10, one), folderNode(11, two, parent = 10), folderNode(12, three, parent = 11))
    val photos = listOf(photoSummary(1, 10, "a.jpg"), photoSummary(2, 11, "b.jpg"), photoSummary(3, 12, "c.jpg"))
    return snapshotOf(1, listOf(trackedFolder(1, one, LONGEST_FRIENDLY_NAME)), folders, photos)
}

private const val LONG_MAKE = "Eastman Kodak Company Consumer Digital Imaging Division"
private const val LONG_MODEL = "KODAK EASYSHARE Z1012 IS ZOOM DIGITAL CAMERA"

/** Two years, one with two months, and two cameras, one with a long make and model; and photos that lack each detail. */
private fun detailsLibrary(): LibrarySnapshot {
    val long = Camera(LONG_MAKE, LONG_MODEL)
    val photos = listOf(
        photoSummary(1, 10, "a.jpg", LocalDateTime.of(2021, 5, 1, 9, 0), Camera("Canon", "Canon EOS 450D")),
        photoSummary(2, 10, "b.jpg", LocalDateTime.of(2019, 12, 25, 9, 0), long),
        photoSummary(3, 10, "c.jpg", LocalDateTime.of(2019, 9, 2, 9, 0), long),
        photoSummary(4, 10, "d.jpg", LocalDateTime.of(2019, 9, 1, 9, 0), Camera(LONG_MAKE, null)),
        photoSummary(5, 10, "e.jpg"),
        photoSummary(6, 10, "f.jpg"),
    )
    return snapshotOf(1, listOf(trackedFolder(1, PICTURES, "Pictures")), listOf(folderNode(10, PICTURES)), photos)
}

/** The list of all photos of [detailsLibrary]. */
private fun allPhotosRig() = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.ALL_PHOTOS)

/** Scrolls the list of all photos to its end. */
@OptIn(ExperimentalTestApi::class)
private fun DesktopComposeUiTest.toLastPhotos() {
    onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(hasTestTag("${PHOTO_TILE_TAG_PREFIX}6"))
    waitForIdle()
}

/** Pictures with no photo in it, and four images left out. */
private fun onlyLeftOutLibrary(): LibrarySnapshot =
    snapshotOf(1, listOf(trackedFolder(1, PICTURES, "Pictures")), listOf(folderNode(10, PICTURES)), leftOut = 4)

private const val LONG_FILE = "Screenshot of a very long conversation about the family holiday_2023-08-14-10-41-22-123_com.messaging.app.png"

/** Two left-out images with long names under a long heading. */
internal fun leftOutRig(): Rig = Rig(
    snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().copy(leftOutCount = 2)),
    leftOut = listOf(
        leftOutFolder(10, "$LONGEST_FRIENDLY_NAME › $LONG_NAME › Sent", "$LONG_PLACE\\$LONG_NAME\\Sent", 1L to LONG_FILE, 2L to "wwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwww.png"),
    ),
)

/** Has the look for new photos on in [rig] for some seconds already, over whatever is on screen. The clock is stopped, as the lock never lets the app go idle. */
@OptIn(ExperimentalTestApi::class)
private fun DesktopComposeUiTest.lookingFor(rig: Rig) {
    mainClock.autoAdvance = false
    rig.clock = virtualClock()
    rig.lock.value = lockedAt(mainClock.currentTime - 5_000, done = 3214, total = 8000, kind = LockKind.LOOK_FOR_NEW_PHOTOS)
    repeat(20) { mainClock.advanceTimeByFrame() }
}

/** Presses **Show** for left-out image [id] of [rig] after its file was deleted, and waits until its row has gone. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.findGone(rig: Rig, id: Long) {
    rig.deleteFiles(id)
    leftOutButton(photopher.ui.kit.reviewRowTag(id), 0).performClick()
    awaitUntil("the row to go") { !isThere(photopher.ui.kit.reviewRowTag(id)) }
    // Long enough that the next press is one of its own.
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** The longest name an album can have, in wide letters with no space to wrap at. */
internal val LONGEST_ALBUM_NAME = "W".repeat(40)

/** [count] albums with names of forty letters; the first holds photo [holding]. */
internal fun longAlbums(count: Int, holding: Long? = null) =
    (1L..count).map { id -> album(id, "$id $LONG_NAME".take(40), *listOfNotNull(holding.takeIf { _ -> id == 1L }).toLongArray()) }.toTypedArray()

/** Pictures with its forty photos, and an album with a name of forty letters holding the first three. */
private fun fullWindowRig() = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONG_NAME.take(40), 1, 2, 3))))

/** The longest name a folder can have in Photopher, in wide letters with no space to wrap at. */
private val LONGEST_FOLDER_NAME = "W".repeat(40)

/** Three chosen folders with long names and places: one holding another, and one with many photos. */
private fun foldersRig(): Rig {
    val inner = "$LONG_PLACE\\$LONG_NAME"
    val other = "D:\\${"w".repeat(90)}"
    val folders = listOf(folderNode(10, LONG_PLACE), folderNode(11, inner, parent = 10), folderNode(12, other))
    val photos = listOf(photoSummary(1, 10, "a.jpg"), photoSummary(2, 11, "b.jpg")) + (1L..1234).map { photoSummary(100 + it, 12, "p$it.jpg") }
    val tracked = listOf(
        trackedFolder(1, LONG_PLACE, LONGEST_FRIENDLY_NAME), trackedFolder(2, inner, "Weddings", reachedByOuter = true), trackedFolder(3, other, LONGEST_FOLDER_NAME),
    )
    return Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1, tracked, folders, photos)))
}

/** A chosen folder whose photos are in four albums, with two chosen folders inside it and one beside it, mostly with the longest names. */
private fun stoppingRig(): Rig {
    val nearTwin = LONGEST_FRIENDLY_NAME.dropLast(1) + "2"
    val folders = listOf(folderNode(10, LONG_PLACE), folderNode(11, "$LONG_PLACE\\a", parent = 10), folderNode(12, "$LONG_PLACE\\b", parent = 10))
    val tracked = listOf(
        trackedFolder(1, LONG_PLACE, LONGEST_FOLDER_NAME), trackedFolder(2, "$LONG_PLACE\\a", LONGEST_FRIENDLY_NAME, reachedByOuter = true),
        trackedFolder(3, "$LONG_PLACE\\b", nearTwin, reachedByOuter = true), trackedFolder(4, "D:\\Weddings", "Weddings"),
    )
    val photos = (1L..1234).map { photoSummary(it, 10, "p$it.jpg") } + photoSummary(2001, 11, "a.jpg") + photoSummary(2002, 12, "b.jpg")
    val albums = (1L..4).map { photopher.ui.album(it, "$it" + LONGEST_ALBUM_NAME.drop(1), *(1L..1234).toList().toLongArray()) }
    return Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1, tracked, folders, photos).with(*albums.toTypedArray())))
}

/** How many buttons the heading and the two rows of [leftOutRig] have. */
private fun leftOutButtons(heading: Int, first: Int, second: Int) = mapOf(
    photopher.ui.kit.reviewHeadingTag(10) to heading, photopher.ui.kit.reviewRowTag(1) to first, photopher.ui.kit.reviewRowTag(2) to second,
)

@OptIn(ExperimentalTestApi::class)
val fitCases: List<FitCase> = listOf(
    FitCase(
        "the welcome screen with three suggestions with long names and long places", true,
        uiTexts = listOf("Welcome to Photopher", "Where are your photos?", "Choose a different folder…", "Look for photos in 0 folders", "Not now"),
        userTexts = longSuggestions().flatMap { listOf(it.name, it.path.toString()) },
        clickables = 6, toggleables = 3,
    ) { Rig(tracking = FakeTracking(longSuggestions())) },
    FitCase(
        "the welcome screen with no suggestions", true,
        uiTexts = listOf("Welcome to Photopher", "Where are your photos?", "Choose a folder where your photos are", "Choose a folder…", "Not now"),
        userTexts = emptyList(), clickables = 2,
    ) { Rig(tracking = FakeTracking(emptyList())) },
    FitCase(
        "the welcome screen while loading", true,
        uiTexts = listOf("Welcome to Photopher", "It never moves, changes or deletes them."), userTexts = emptyList(), clickables = 0,
    ) { Rig(tracking = FakeTracking(longSuggestions(), kotlinx.coroutines.CompletableDeferred())) },
    FitCase(
        "My photos with twelve tiles with long names", false,
        uiTexts = listOf("My photos", "Add a folder"), userTexts = listOf("$LONG_NAME 1"), clickables = 24,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(tileLibrary())) },
    FitCase(
        "a folder with sub-folder tiles and photos", false,
        uiTexts = listOf("Up to My photos", "Photos in this folder"), userTexts = listOf("$LONG_NAME 1", PICTURES),
        clickables = 17, enter = listOf("Pictures"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "a combined chain with long names at the top level", false,
        uiTexts = listOf("My photos"), userTexts = listOf(CHAIN_TILE), clickables = 13,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(chainLibrary())) },
    FitCase(
        "inside a combined chain with long names", false,
        uiTexts = listOf("Up to My photos", "Photos in this folder"), userTexts = listOf(CHAIN_TILE, CHAIN_PLACE),
        clickables = 15, enter = listOf(CHAIN_TILE),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(chainLibrary())) },
    FitCase(
        "a long path three folders deep", false,
        uiTexts = listOf("Up to $LONG_NAME two", "Photos in this folder"),
        userTexts = listOf(LONGEST_FRIENDLY_NAME, "$LONG_NAME two", "$LONG_NAME three"),
        clickables = 16, enter = listOf(LONGEST_FRIENDLY_NAME, "$LONG_NAME two", "$LONG_NAME three"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(deepLibrary())) },
    FitCase(
        "the no folders empty state", false,
        uiTexts = listOf("No photos yet.", "Tell Photopher which folder your photos are in.", "Add a folder"), userTexts = emptyList(), clickables = 13,
    ) { Rig() },
    FitCase(
        "the nothing found empty state", false,
        uiTexts = listOf(
            "We didn't find any photos in your folders.", "Add another folder",
            "If you add photos to your folders while Photopher is open, press Look for new photos.",
        ),
        userTexts = emptyList(), clickables = 13,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1, tracked = listOf(trackedFolder(1, "C:\\Photos\\none", "Empty"))))) },
    FitCase(
        "the lock with the busy sign", false,
        uiTexts = listOf("Please wait"), userTexts = listOf("$LONG_NAME 1"), clickables = 14,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(0)
        }
    },
    FitCase(
        "the lock with the panel showing 1,250 of about 8,000", false,
        uiTexts = listOf("Please wait: Photopher is looking for your photos.", "1,250 of about 8,000 · You can look around once this is finished."),
        userTexts = emptyList(), clickables = 14,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, done = 1250, total = 8000)
        }
    },
    FitCase(
        "the startup check's panel over tiles showing 3,214 of about 8,000", false,
        uiTexts = listOf("Please wait: Photopher is checking your folders for changes.", "You can look around once this is finished.", "3,214 of about 8,000"),
        userTexts = emptyList(), clickables = 14,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, done = 3214, total = 8000, kind = LockKind.STARTUP_CHECK)
        }
    },
    FitCase(
        "the startup check's panel with no tiles before anything is checked", false,
        uiTexts = listOf("Please wait: Photopher is checking your folders for changes.", "You can look around once this is finished."),
        userTexts = emptyList(), clickables = 12,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1, tracked = listOf(trackedFolder(1, "C:\\Photos\\none", "Empty"))))).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, kind = LockKind.STARTUP_CHECK)
        }
    },
    FitCase(
        "the naming dialog at forty letters with a long place", false,
        uiTexts = listOf("Name this folder", "What would you like to call this folder in Photopher?", "A name can't be longer than 40 letters.", "Cancel", "Add folder"),
        userTexts = emptyList(), clickables = 16, act = { openAddFolder() },
    ) { Rig(picker = FakePicker(Path.of("$LONG_PLACE\\$LONG_NAME"))) },
    FitCase(
        "the naming dialog with an empty box", false,
        uiTexts = listOf("Name this folder", "Type a name for this folder to carry on.", "Cancel", "Add folder"),
        userTexts = emptyList(), clickables = 16,
        act = {
            openAddFolder()
            onNode(hasTestTag(NAME_BOX_TAG)).performTextClearance()
            waitForIdle()
        },
    ) { Rig(picker = FakePicker(Path.of(PICTURES))) },
    FitCase(
        "the naming dialog with a name already used", false,
        uiTexts = listOf("Name this folder", "You already have a folder called Pictures in Photopher. Please type a different name.", "Cancel", "Add folder"),
        userTexts = emptyList(), clickables = 16, act = { openAddFolder() },
    ) { Rig(picker = FakePicker(Path.of(PICTURES)), adding = FakeAdding(namesInUse = listOf("Pictures"))) },
    FitCase(
        "the already-in dialog with a long name and place", false,
        uiTexts = listOf("Already in Photopher", "OK"), userTexts = emptyList(), clickables = 14, act = { openAddFolder() },
    ) {
        val place = Path.of("$LONG_PLACE\\$LONG_NAME")
        Rig(picker = FakePicker(place)).also {
            it.adding.checks[place] = photopher.core.tracking.AddCheck.AlreadyTracked(trackedFolder(5, place.toString(), LONG_NAME.take(40)))
        }
    },
    FitCase(
        "the welcome screen with a picked row", true,
        uiTexts = listOf("Where are your photos?", "Choose a different folder…", "Look for photos in 1 folder", "Not now"),
        userTexts = longSuggestions().flatMap { listOf(it.name, it.path.toString()) } + listOf(LONG_NAME.take(40), "$LONG_PLACE\\$LONG_NAME"),
        clickables = 7, toggleables = 4,
        act = { addWelcomeRow() },
    ) { Rig(tracking = FakeTracking(longSuggestions()), picker = FakePicker(Path.of("$LONG_PLACE\\$LONG_NAME"))) },
    FitCase(
        "the welcome screen with no suggestions and a picked row", true,
        uiTexts = listOf("Choose a folder where your photos are", "Choose a different folder…", "Look for photos in 1 folder", "Not now"),
        userTexts = listOf(LONG_NAME.take(40), "$LONG_PLACE\\$LONG_NAME"), clickables = 4, toggleables = 1,
        act = { addWelcomeRow() },
    ) { Rig(tracking = FakeTracking(emptyList()), picker = FakePicker(Path.of("$LONG_PLACE\\$LONG_NAME"))) },
    FitCase(
        "the message bar with a folder-added notice above an action message", false,
        uiTexts = listOf("Show them", "OK", "Photos in this folder"), userTexts = listOf(PICTURES), clickables = 20,
        enter = listOf("Pictures"),
        act = { rig ->
            raiseFolderAdded(rig, LONG_NAME.take(40), 340)
            copyAPhotoAndGoBack(rig)
        },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "the folder-added lock's panel with a long name", false,
        uiTexts = listOf("You can look around once this is finished."), userTexts = emptyList(), clickables = 14,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = photopher.core.work.LockState.Locked(LockKind.FOLDER_ADDED, 120, 800, java.time.Instant.EPOCH.minusMillis(5_000), LONG_NAME.take(40))
        }
    },
    FitCase(
        "by date taken with years and photos with no date", false,
        uiTexts = listOf("Show by:", "Folder", "Date taken", "Camera", "Date not known", "These photos don't have the date they were taken saved in them."),
        userTexts = listOf("2021"), clickables = 14,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.DATE_TAKEN) },
    FitCase(
        "all photos with a heading for each month", false,
        uiTexts = listOf("Show by:", "Folder", "Date taken", "Camera", "All photos", "December 2019", "September 2019", "May 2021"),
        userTexts = emptyList(), clickables = 12,
    ) { allPhotosRig() },
    FitCase(
        "all photos at the end with those with no date", false,
        uiTexts = listOf("Date not known", "These photos don't have the date they were taken saved in them."),
        userTexts = emptyList(), clickables = 12,
        act = { toLastPhotos() },
    ) { allPhotosRig() },
    FitCase(
        "selecting in all photos with one ticked", false,
        uiTexts = listOf("Selecting photos", "1 photo selected", "Stop selecting", "Show by:", "Folder", "Date taken", "Camera", "All photos", "May 2021"),
        userTexts = emptyList(), clickables = 12,
        act = { selectPhotos(1) },
    ) { allPhotosRig() },
    FitCase(
        "the months of a year", false,
        uiTexts = listOf("Up to My photos"), userTexts = listOf("December", "September"), clickables = 16, enter = listOf("2019"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.DATE_TAKEN) },
    FitCase(
        "the photos of a month", false,
        uiTexts = listOf("Up to 2019", "Photos taken in September 2019"), userTexts = listOf("September"), clickables = 15,
        enter = listOf("2019", "September"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.DATE_TAKEN) },
    FitCase(
        "by camera with a long make and photos with no camera", false,
        uiTexts = listOf("Camera not known", "These photos don't have the camera saved in them."),
        userTexts = listOf(LONG_MAKE), clickables = 14,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.CAMERA) },
    FitCase(
        "the models of a long make and photos with no model", false,
        uiTexts = listOf("Up to My photos", "Model not known", "These photos were taken with an $LONG_MAKE, but the camera model isn't saved in them."),
        userTexts = listOf(LONG_MODEL), clickables = 15, enter = listOf(LONG_MAKE),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.CAMERA) },
    FitCase(
        "the photos of a camera with a long make and model", false,
        uiTexts = listOf("Up to $LONG_MAKE", "Photos taken with an $LONG_MAKE $LONG_MODEL"),
        userTexts = listOf(LONG_MODEL), clickables = 15, enter = listOf(LONG_MAKE, LONG_MODEL),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(detailsLibrary()), showBy = ShowBy.CAMERA) },
    FitCase(
        "the nothing found empty state with images left out", false,
        uiTexts = listOf("4 images were left out because they don't look like photos. You can check them.", "Add another folder", "Check them", "4 images left out"),
        userTexts = emptyList(), clickables = 14,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(onlyLeftOutLibrary())) },
    FitCase(
        "the message bar when only left-out images were found", false,
        uiTexts = listOf("Check them", "OK", "Photos in this folder"), userTexts = listOf(PICTURES), clickables = 19, enter = listOf("Pictures"),
        act = { rig -> raiseFolderAdded(rig, LONG_NAME.take(40), photos = 0, leftOut = 1250) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "the left-out images before one is shown", false,
        uiTexts = listOf("Images left out", "2 images, in 1 folder", "Press Show next to an image to see it here.", "2 images left out", "None of these are photos", "It's a photo", "Not a photo"),
        userTexts = listOf(LONG_FILE), clickables = 6, leftOutParts = leftOutButtons(1, 3, 3), act = { openLeftOut() },
    ) { leftOutRig() },
    FitCase(
        "the left-out images with one shown", false,
        uiTexts = listOf("Show"), userTexts = listOf(LONG_FILE), clickables = 6, leftOutParts = leftOutButtons(1, 3, 3), act = { openLeftOut(); pressShow(1) },
    ) { leftOutRig() },
    FitCase(
        "the left-out images with one that can't be shown", false,
        uiTexts = listOf("This image can't be shown.", "The file may be damaged."), userTexts = listOf(LONG_FILE), clickables = 6, leftOutParts = leftOutButtons(1, 3, 3),
        act = { openLeftOut(); pressShow(1) },
    ) { leftOutRig().also { it.pictures.damaged += photopher.core.photo.PhotoId(1) } },
    FitCase(
        "the left-out images with one whose file has gone", false,
        uiTexts = listOf("1 image, in 1 folder", "$LONG_FILE has been removed or moved by another program since Photopher last looked, so it is no longer listed."),
        userTexts = emptyList(), clickables = 6, leftOutParts = mapOf(photopher.ui.kit.reviewHeadingTag(10) to 1, photopher.ui.kit.reviewRowTag(2) to 3),
        act = { rig -> openLeftOut(); findGone(rig, 1) },
    ) { leftOutRig() },
    FitCase(
        "the left-out images when the last one's file has gone", false,
        uiTexts = listOf("No images left out", "$LONG_FILE has been removed or moved by another program since Photopher last looked, so it is no longer listed."),
        userTexts = emptyList(), clickables = 6, act = { rig -> openLeftOut(); findGone(rig, 2); findGone(rig, 1) },
    ) { leftOutRig() },
    FitCase(
        "the left-out images with one marked as a photo", false,
        uiTexts = listOf("1 image, in 1 folder", "Marked as a photo. It is now in My photos.", "Undo", "None of these are photos"),
        userTexts = listOf(LONG_FILE), clickables = 6, leftOutParts = leftOutButtons(1, 1, 3),
        act = { openLeftOut(); pressLeftOut(photopher.ui.kit.reviewRowTag(1), 1) },
    ) { leftOutRig() },
    FitCase(
        "the left-out images with a whole folder marked", false,
        uiTexts = listOf("No images left to check", "2 images marked as not photos.", "Marked as not a photo.", "Undo"),
        userTexts = listOf(LONG_FILE), clickables = 6, leftOutParts = leftOutButtons(1, 0, 0),
        act = { openLeftOut(); pressLeftOut(photopher.ui.kit.reviewHeadingTag(10), 0) },
    ) { leftOutRig() },
    FitCase(
        "the left-out images when there are none", false,
        uiTexts = listOf("Images left out", "No images left out"), userTexts = emptyList(), clickables = 6, act = { openLeftOut() },
    ) { Rig() },
    FitCase(
        "the side bar with thirty albums with long names", false,
        uiTexts = listOf("Albums", "New album", "2 images left out"), userTexts = listOf(PICTURES), clickables = 47, enter = listOf("Pictures"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(*longAlbums(30)).copy(leftOutCount = 2))) },
    FitCase(
        "an album with a long name and photos", false,
        uiTexts = listOf("Add a folder", "Rename album", "Delete album", "40 photos", "Album: $LONGEST_ALBUM_NAME"),
        userTexts = listOf(LONGEST_ALBUM_NAME), clickables = 11,
        act = { openAlbum(1) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, *(1L..40L).toList().toLongArray())))) },
    FitCase(
        "an empty album with a long name", false,
        uiTexts = listOf("0 photos", "This album is empty.", "To add photos: go to My photos, press Select, click the photos you want, then press Add to album… Or, while looking at one photo, press Add to album…"),
        userTexts = listOf(LONGEST_ALBUM_NAME), clickables = 11, act = { openAlbum(1) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME)))) },
    FitCase(
        "adding a photo with thirty albums with long names, one holding it", false,
        uiTexts = listOf("Add this photo to which album?", "New album…", "Already in this album", "Cancel"), userTexts = emptyList(),
        // The window: the side bar's 36, Back, Previous, Next and four buttons. The dialog: 31 rows and Cancel.
        clickables = 75, enter = listOf("Pictures"), act = { openAddToAlbum(1) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(*longAlbums(30, holding = 1)))) },
    FitCase(
        "adding a photo with no albums", false,
        uiTexts = listOf("Add this photo to which album?", "You don't have any albums yet.", "New album…", "No albums yet.", "Cancel"),
        userTexts = emptyList(), clickables = 15, enter = listOf("Pictures"), act = { openAddToAlbum(1) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "the new-album dialog with an empty box", false,
        uiTexts = listOf("New album", "What would you like to call it?", "You can change the name later.", "Cancel", "Make album"), userTexts = emptyList(), clickables = 16,
        act = { openNewAlbum() },
    ) { Rig() },
    FitCase(
        "the new-album dialog with a name already used", false,
        uiTexts = listOf("You can't make two albums with the same name. You already have an album called $LONGEST_ALBUM_NAME.", "Cancel", "Make album"),
        userTexts = emptyList(), clickables = 17, act = { openNewAlbum(LONGEST_ALBUM_NAME) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1).with(album(1, LONGEST_ALBUM_NAME)))) },
    FitCase(
        "the new-album dialog at forty letters", false,
        uiTexts = listOf("A name can't be longer than 40 letters.", "You can change the name later.", "Cancel", "Make album"),
        userTexts = emptyList(), clickables = 16,
        act = { openNewAlbum("$LONG_NAME and more") },
    ) { Rig() },
    FitCase(
        "the rename dialog with the longest name", false,
        uiTexts = listOf("Rename album", "New name:", "A name can't be longer than 40 letters.", "Cancel", "Rename"),
        userTexts = emptyList(), clickables = 14, act = { openAlbum(1); openRenameAlbum() },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, *(1L..40L).toList().toLongArray())))) },
    FitCase(
        "the rename dialog with another album's name", false,
        uiTexts = listOf("You can't make two albums with the same name. You already have an album called $LONGEST_ALBUM_NAME.", "Cancel", "Rename"),
        userTexts = emptyList(), clickables = 15, act = { openAlbum(1); openRenameAlbum(LONGEST_ALBUM_NAME) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, "Holiday", 1, 2), album(2, LONGEST_ALBUM_NAME)))) },
    FitCase(
        "the delete dialog for an album with many photos and the longest name", false,
        uiTexts = listOf(
            "Delete the album $LONGEST_ALBUM_NAME?", "Cancel", "Delete album",
            "The 40 photos in it will not be deleted. They stay on your computer and in My photos. Only the album goes.",
        ),
        userTexts = emptyList(), clickables = 13, act = { openAlbum(1); openDeleteAlbum() },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, *(1L..40L).toList().toLongArray())))) },
    FitCase(
        "the delete dialog for an empty album", false,
        uiTexts = listOf("Delete the album Holiday?", "There are no photos in it.", "Cancel", "Delete album"),
        userTexts = emptyList(), clickables = 13, act = { openAlbum(1); openDeleteAlbum() },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, "Holiday")))) },
    FitCase(
        "a photo of an album after another was taken out of it", false,
        uiTexts = listOf("Copy picture", "Add to album…", "Take out of this album", "Undo", "OK"),
        userTexts = listOf(LONGEST_ALBUM_NAME), clickables = 16,
        act = {
            openAlbum(1)
            openPhotoOfAlbum(2)
            onNode(hasTestTag(photopher.ui.photo.TAKE_OUT_OF_ALBUM_TAG)).performClick()
            awaitUntil("the message") { onAllNodes(hasTestTag(photopher.ui.kit.MESSAGE_BAR_TAG)).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
        },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, *(1L..40L).toList().toLongArray())))) },
    FitCase(
        "selecting in a folder with photos ticked", false,
        uiTexts = listOf(
            "Selecting photos", "3 photos selected", "Add to album…", "Stop selecting", "Show by:", "Not available while selecting",
            "Click photos to select or unselect them. You can go into other groups and albums and keep selecting.",
        ),
        userTexts = listOf(PICTURES), clickables = 17, enter = listOf("Pictures"), act = { selectPhotos(1, 2, 3) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().copy(leftOutCount = 2))) },
    FitCase(
        "selecting at the groups with photos ticked in one", false,
        uiTexts = listOf("Selecting photos", "3 photos selected", "3 of 43 selected"), userTexts = listOf("Pictures"), clickables = 13, enter = listOf("Pictures"),
        act = {
            selectPhotos(1, 2, 3)
            // The mouse's back button goes up, whatever the language.
            onRoot().performMouseInput { click(center, androidx.compose.ui.test.MouseButton(3)) }
            awaitUntil("the group") { onAllNodes(hasText("Pictures").and(hasClickAction())).fetchSemanticsNodes().isNotEmpty() }
            mainClock.advanceTimeBy(600)
            waitForIdle()
        },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "selecting three folders deep with nothing ticked", false,
        uiTexts = listOf("Selecting photos", "0 photos selected", "Stop selecting", "Show by:"),
        userTexts = listOf("$LONG_NAME three"), clickables = 16, enter = listOf(LONGEST_FRIENDLY_NAME, "$LONG_NAME two", "$LONG_NAME three"),
        act = { selectPhotos() },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(deepLibrary())) },
    FitCase(
        "selecting in an album with a long name", false,
        uiTexts = listOf("Selecting photos", "2 photos selected", "Stop selecting", "Album: $LONGEST_ALBUM_NAME"),
        userTexts = listOf(LONGEST_ALBUM_NAME), clickables = 9, act = { openAlbum(1); selectPhotos(1, 2) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, *(1L..40L).toList().toLongArray())))) },
    FitCase(
        "adding a selection with thirty albums with long names, one holding it", false,
        uiTexts = listOf("Add 1 photo to which album?", "New album…", "Already in this album", "Cancel"), userTexts = emptyList(),
        // The window: the side bar's 36, two on the selection bar, three of Show by, Up, the path and three folders. The dialog: 31 rows and Cancel.
        clickables = 79, enter = listOf("Pictures"), act = { selectPhotos(1); addSelection() },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(*longAlbums(30, holding = 1)))) },
    FitCase(
        "after adding a selection to an album with the longest name", false,
        uiTexts = listOf("Undo", "OK", "Photos in this folder"), userTexts = listOf(PICTURES), clickables = 20, enter = listOf("Pictures"),
        act = {
            selectPhotos(1, 2, 3)
            addSelection()
            onNode(hasTestTag(photopher.ui.albums.albumChoiceTag(photopher.core.album.AlbumId(1)))).performClick()
            awaitMessageAtTop()
        },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, 1)))) },
    FitCase(
        "My photos after an album with the longest name was deleted", false,
        uiTexts = listOf("OK", "Photos in this folder", "No albums yet."), userTexts = listOf(PICTURES), clickables = 18, enter = listOf("Pictures"),
        act = {
            openAlbum(1)
            openDeleteAlbum()
            onNode(hasTestTag(photopher.ui.kit.DIALOG_MAIN_TAG)).performClick()
            awaitUntil("the message") { onAllNodes(hasTestTag(photopher.ui.kit.MESSAGE_BAR_TAG)).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
        },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, *(1L..40L).toList().toLongArray())))) },
    FitCase(
        "a photo of an album with a name of forty letters", false,
        uiTexts = listOf("Copy picture", "Add to album…", "Take out of this album", "Show in full window", "Back to ${LONG_NAME.take(40)}"),
        userTexts = listOf(LONG_NAME.take(40)), clickables = 14, act = { openAlbum(1); openPhotoOfAlbum(2) },
    ) { fullWindowRig() },
    FitCase(
        "a photo of an album with the widest name", false,
        uiTexts = listOf("Copy picture", "Take out of this album", "Show in full window", "Back to $LONGEST_ALBUM_NAME"),
        userTexts = listOf(LONGEST_ALBUM_NAME), clickables = 14, act = { openAlbum(1); openPhotoOfAlbum(2) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, 1, 2, 3)))) },
    FitCase(
        "a damaged photo of an album with the widest name, beside a message", false,
        uiTexts = listOf("This photo can't be shown.", "The file may be damaged.", "Can't show this photo. The file may be damaged.", "Show in full window", "Undo"),
        userTexts = listOf(LONGEST_ALBUM_NAME), clickables = 16,
        act = {
            openAlbum(1)
            openPhotoOfAlbum(2)
            mainClock.advanceTimeBy(600)
            onNode(hasTestTag(photopher.ui.photo.TAKE_OUT_OF_ALBUM_TAG)).performClick()
            awaitUntil("the damaged photo beside it") { isThere(photopher.ui.kit.PHOTO_MESSAGE_BOX_TAG) }
            awaitUntil("the message") { isThere(photopher.ui.kit.MESSAGE_BAR_TAG) }
            mainClock.advanceTimeBy(600)
        },
    ) {
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(album(1, LONGEST_ALBUM_NAME, 1, 2, 3)))).also { it.pictures.damaged += photopher.core.photo.PhotoId(3) }
    },
    FitCase(
        "a photo of a folder", false,
        uiTexts = listOf("Copy picture", "Add to album…", "Not a photo", "Show in full window", "Back to Pictures"),
        userTexts = listOf("Pictures"), clickables = 14, enter = listOf("Pictures"), act = { openPhotoTile(1) },
    ) { fullWindowRig() },
    FitCase(
        "full window with its explanation, and Next at the edge", false,
        uiTexts = listOf(
            "Leave full window", "Full window", "The photo now fills the window. Everything else is hidden until you leave.",
            "To see the next photo, press the right arrow key (→) on your keyboard. For the one before, press the left arrow key (←). " +
                "Or move the mouse to the right or left edge of the window and click Next or Previous.",
            "To leave, click Leave full window at the top right, or press the Esc key.", "Don't show this again", "OK", "Next",
        ),
        userTexts = emptyList(), clickables = 4, enter = listOf("Pictures"), act = { fillWindowWith(4, explained = true); pointAtEdge(EdgeSide.RIGHT) },
    ) { fullWindowRig() },
    FitCase(
        "full window with the notice at the first photo, and Previous greyed out", false,
        uiTexts = listOf("Leave full window", "This is the first photo.", "OK", "Previous"), userTexts = emptyList(), clickables = 3, enter = listOf("Pictures"),
        act = {
            fillWindowWith(1)
            pointAtEdge(EdgeSide.LEFT)
            onRoot().performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionLeft) }
            waitForIdle()
        },
    ) { fullWindowRig().also { it.pictures.width = 400; it.pictures.height = 600 } },
    FitCase(
        "full window with a damaged photo", false,
        uiTexts = listOf("Leave full window", "This photo can't be shown.", "The file may be damaged.", "Next"),
        userTexts = emptyList(), clickables = 2, enter = listOf("Pictures"), act = { fillWindowWith(2); pointAtEdge(EdgeSide.RIGHT) },
    ) { fullWindowRig().also { it.pictures.damaged += photopher.core.photo.PhotoId(2) } },
    FitCase(
        "Settings while full window is explained", false,
        uiTexts = listOf("Settings", "Full window", "Photopher shows a short explanation each time you use full window.", "About Photopher", "Photopher works entirely on your computer. It never uses the internet."),
        userTexts = emptyList(), clickables = 6, act = { openSettings() },
    ) { Rig() },
    FitCase(
        "Settings after the explanation was turned off", false,
        uiTexts = listOf("You chose not to see the explanation when you use full window.", "Show the explanation again", "About Photopher"),
        userTexts = emptyList(), clickables = 7, act = { openSettings() },
    ) { Rig(explainFullWindow = false) },
    FitCase(
        "Settings after asking for the explanation again", false,
        uiTexts = listOf("Done. The explanation will be shown the next time you use full window.", "About Photopher"),
        userTexts = emptyList(), clickables = 6, act = { openSettings(); explainAgain() },
    ) { Rig(explainFullWindow = false) },
    FitCase(
        "Folders with long names and places, one inside another", false,
        uiTexts = listOf(
            "Folders", "Photopher checks these folders each time it starts. If you add, change or delete photos while Photopher is open, press Look for new photos.", "Add a folder", "Change name", "2 photos", "1,234 photos",
            "Inside $LONGEST_FRIENDLY_NAME, so its photos are already shown there.",
        ),
        userTexts = listOf(LONGEST_FRIENDLY_NAME, LONGEST_FOLDER_NAME), clickables = 13, act = { openFolders() },
    ) { foldersRig() },
    FitCase(
        "Folders with a folder-added message", false,
        uiTexts = listOf("Folders", "Show them", "OK", "Change name", "Stop using this folder"), userTexts = listOf(LONGEST_FOLDER_NAME), clickables = 15,
        act = { rig -> openFolders(); raiseFolderAdded(rig, LONGEST_FRIENDLY_NAME, 340) },
    ) { foldersRig() },
    FitCase(
        "Folders beside thirty albums with long names", false,
        uiTexts = listOf("Folders", "Albums", "New album", "Settings"), userTexts = listOf(LONGEST_FRIENDLY_NAME), clickables = 43, act = { openFolders() },
    ) { foldersRig().also { it.snapshot.value = it.snapshot.value.with(*longAlbums(30)) } },
    FitCase(
        "Folders without any", false,
        uiTexts = listOf("Folders", "Photopher isn't looking in any folders yet.", "Add a folder"), userTexts = emptyList(), clickables = 7, act = { openFolders() },
    ) { Rig() },
    FitCase(
        "Folders under the folder-added lock's panel", false,
        uiTexts = listOf("You can look around once this is finished."), userTexts = emptyList(), clickables = 7,
        act = { rig ->
            openFolders()
            mainClock.autoAdvance = false
            rig.clock = virtualClock()
            rig.lock.value = photopher.core.work.LockState.Locked(
                LockKind.FOLDER_ADDED, 120, 800, java.time.Instant.ofEpochMilli(mainClock.currentTime - 5_000), LONGEST_FRIENDLY_NAME,
            )
            repeat(20) { mainClock.advanceTimeByFrame() }
        },
    ) { Rig() },
    FitCase(
        "the change-name dialog at forty letters with a long place", false,
        uiTexts = listOf(
            "Change name", "What would you like to call this folder in Photopher?", "A name can't be longer than 40 letters.",
            "This changes only the name Photopher shows. The folder on your computer keeps its own name.", "Cancel",
        ),
        userTexts = emptyList(), clickables = 16, act = { openFolders(); openChangeName(1) },
    ) { foldersRig() },
    FitCase(
        "the change-name dialog with an empty box", false,
        uiTexts = listOf("Change name", "Type a name for this folder to carry on.", "Cancel"), userTexts = emptyList(), clickables = 16,
        act = {
            openFolders()
            openChangeName(1)
            onNode(hasTestTag(NAME_BOX_TAG)).performTextClearance()
            waitForIdle()
        },
    ) { foldersRig() },
    FitCase(
        "the change-name dialog with the longest name already used", false,
        uiTexts = listOf("You already have a folder called $LONGEST_FOLDER_NAME in Photopher. Please type a different name.", "Cancel"),
        userTexts = emptyList(), clickables = 16, act = { openFolders(); openChangeName(1, LONGEST_FOLDER_NAME) },
    ) { foldersRig() },
    FitCase(
        "the stop-using dialog with albums, choices and folders that stay, all with the longest names", false,
        uiTexts = listOf(
            "Stop using $LONGEST_FOLDER_NAME?", "Photopher will also forget which of its images you said are photos or not photos.", "Cancel", "Stop using this folder",
        ),
        userTexts = emptyList(), clickables = 21, act = { rig -> rig.stopping.choicesMade = true; openFolders(); openStopUsing(1) },
    ) { stoppingRig() },
    FitCase(
        "the stop-using dialog for a folder shown inside another, with the longest names", false,
        uiTexts = listOf("Stop using $LONGEST_FRIENDLY_NAME?", "Cancel", "Stop using this folder"),
        userTexts = emptyList(), clickables = 21, act = { openFolders(); openStopUsing(2) },
    ) { stoppingRig() },
    FitCase(
        "the stop-using dialog for a folder with nothing to lose", false,
        uiTexts = listOf("Stop using Weddings?", "Cancel", "Stop using this folder"),
        userTexts = emptyList(), clickables = 21, act = { openFolders(); openStopUsing(4) },
    ) { stoppingRig() },
    FitCase(
        "Folders after stopping to use the one with the longest name", false,
        uiTexts = listOf("OK", "Change name", "Stop using this folder"), userTexts = emptyList(), clickables = 18,
        act = {
            openFolders()
            openStopUsing(1)
            onNode(hasTestTag(photopher.ui.kit.DIALOG_MAIN_TAG)).performClick()
            awaitUntil("the message") { isThere(photopher.ui.kit.MESSAGE_BAR_TAG) }
        },
    ) { stoppingRig() },
    FitCase(
        "looking for new photos, the panel over an open photo", false,
        uiTexts = listOf(
            "Please wait: Photopher is looking for new photos.", "3,214 of about 8,000", "Copy picture",
            "Checking your folders for photos that were added, changed or deleted. You can look around once this is finished.",
        ),
        userTexts = emptyList(), clickables = 14, enter = listOf("Pictures"), act = { rig -> openPhotoTile(1); lookingFor(rig) },
    ) { fullWindowRig() },
    FitCase(
        "looking for new photos, the panel over Settings", false,
        uiTexts = listOf("Please wait: Photopher is looking for new photos.", "3,214 of about 8,000"),
        userTexts = emptyList(), clickables = 6, act = { rig -> openSettings(); lookingFor(rig) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "after a look that removed the open photo and emptied its group", false,
        uiTexts = listOf(
            "The photo you were looking at, $LONG_FILE, has been removed, moved or replaced by another program, so Photopher no longer shows it.",
            "The group you were looking at is now empty, because its photos were removed or moved by another program.",
            "Finished looking for new photos. 1,250 new photos found. 12 images were left out because they don't look like photos. " +
                "$LONGEST_FRIENDLY_NAME, Weddings and $LONGEST_FOLDER_NAME can't be reached right now, so Photopher couldn't look in them.",
            "OK",
        ),
        // The side bar's 6, four of Show by, Select, + Add a folder, Up, the path, three tiles, and an OK for each message.
        userTexts = listOf(PICTURES), clickables = 20, enter = listOf("Pictures", "At sea"),
        act = { rig ->
            openPhotoTile(500)
            val gone = rig.snapshot.value.photos.getValue(photopher.core.photo.PhotoId(500))
            val after = rig.snapshot.value.let { it.copy(version = it.version + 1, photos = it.photos - gone.id) }
            lookEnds(rig, after, wentAway = listOf(gone), newPhotos = 1250, newLeftOut = 12, notReached = setOf(2, 3, 4))
            awaitUntil("the messages") { isThere(photopher.ui.kit.MESSAGE_BAR_TAG) }
            waitForIdle()
        },
    ) {
        val library = levelLibrary()
        Rig(
            snapshot = kotlinx.coroutines.flow.MutableStateFlow(
                library.copy(
                    folders = library.folders + folderNode(20, "$PICTURES\\At sea", parent = 10).let { it.id to it },
                    photos = library.photos + photoSummary(500, 20, LONG_FILE).let { it.id to it },
                    trackedFolders = library.trackedFolders + listOf(
                        trackedFolder(2, "D:\\a", LONGEST_FOLDER_NAME), trackedFolder(3, "D:\\b", LONGEST_FRIENDLY_NAME), trackedFolder(4, "D:\\c", "Weddings"),
                    ),
                ),
            ),
        )
    },
    FitCase(
        "opening a photo of an album whose file has gone, after one that emptied its group", false,
        uiTexts = listOf(
            "Photopher couldn't open $LONG_FILE, because it has been removed or moved by another program since Photopher last looked. " +
                "It is no longer shown. It is no longer shown in your album $LONGEST_ALBUM_NAME either.",
            "The group you were looking at is now empty, because its photos were removed or moved by another program.", "OK", "Rename album",
        ),
        // The side bar's 7, the top bar's 4, and an OK for each message.
        userTexts = emptyList(), clickables = 13, enter = listOf("Pictures", "At sea"),
        act = { rig ->
            rig.deleteFiles(500, 501)
            clickGoneTile(500)
            mainClock.advanceTimeBy(600)
            openAlbum(1)
            clickGoneTile(501)
        },
    ) {
        val library = levelLibrary()
        Rig(
            snapshot = kotlinx.coroutines.flow.MutableStateFlow(
                library.copy(
                    folders = library.folders + folderNode(20, "$PICTURES\\At sea", parent = 10).let { it.id to it },
                    photos = library.photos + listOf(photoSummary(500, 20, "at sea.jpg"), photoSummary(501, 10, LONG_FILE)).associateBy { it.id },
                ).with(album(1, LONGEST_ALBUM_NAME, 1, 2, 501)),
            ),
        )
    },
    FitCase(
        "selecting beside thirty albums with long names", false,
        uiTexts = listOf("Look for new photos", "Not available while selecting", "2 images left out", "Settings"), userTexts = listOf(PICTURES), clickables = 47,
        enter = listOf("Pictures"), act = { selectPhotos(1) },
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary().with(*longAlbums(30)).copy(leftOutCount = 2))) },
    FitCase(
        "no folders beside thirty albums with long names", false,
        uiTexts = listOf("Look for new photos", "Add a folder first", "No images left out", "Settings", "No photos yet."), userTexts = emptyList(), clickables = 43,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1).with(*longAlbums(30)))) },
)

/** Clicks the tiles [FitCase.enter] names, in turn, waiting for each to show first. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.enterLevels(case: FitCase) {
    for (name in case.enter) {
        val tile = hasText(name).and(hasClickAction())
        awaitUntil("the tile '$name' of '$case'") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(tile)[0].performClick()
        waitForIdle()
    }
}

/** Waits until the case's screen has drawn (its user texts, or else its clickables, are there). */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.awaitDrawn(case: FitCase) {
    awaitUntil("the screen of '$case' to draw") {
        // Every state draws at least one text; the loading state draws its title.
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().size >= 2 &&
            case.userTexts.all { shows(it) }
    }
    // Let a few more frames through so layout and any second pass settle.
    repeat(5) { mainClock.advanceTimeByFrame() }
}

/**
 * [node] is in view and inside the window. A screen that scrolls (Welcome, the tiles) may have it below the fold:
 * then it must be reachable by scrolling to it, and it is checked there. The design does not say whether the
 * main Welcome button must be in view without scrolling, so that stricter reading is not tested.
 */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.assertInsideWindow(
    description: String,
    node: androidx.compose.ui.test.SemanticsNodeInteraction,
    matcher: SemanticsMatcher? = null,
) {
    fun inside(): Boolean {
        // An item a lazy grid has not composed yet has no node at all: it is not in view.
        if (matcher != null && onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) return false
        val bounds = node.getUnclippedBoundsInRoot()
        return bounds.left.value >= 0f && bounds.top.value >= 0f && bounds.right.value <= FIT_WIDTH && bounds.bottom.value <= FIT_HEIGHT
    }
    val inPlainScroll = androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasScrollAction().and(hasScrollToIndexAction().not()))
    fun underPlainScroll() = matcher == null || onAllNodes(matcher.and(inPlainScroll), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    // The side bar's albums scroll above its pinned entry: an entry can be within the window and still out of view.
    if (!inside() || !node.isDisplayed()) {
        // Scrolling waits for the app to go idle, which it never does while a case has stopped the clock: fail, don't hang.
        assertTrue(mainClock.autoAdvance, "$description needs scrolling into view in a case with a stopped clock")
        // A lazy grid may not have placed an item below the fold, so ask the grid to bring it in by what it shows.
        val grids = onAllNodes(hasScrollToIndexAction())
        if (!underPlainScroll() && grids.fetchSemanticsNodes().isNotEmpty()) grids[0].performScrollToNode(matcher!!) else node.performScrollTo()
        // That brings in the item it is part of. All tiles are one item, which can be taller than the grid.
        if (!inside() && !tallerThanItsGridButShown(node)) node.performScrollTo()
    }
    node.assertIsDisplayed()
    if (!inside() && tallerThanItsGridButShown(node)) assertTopCanBeShown(description, node)
    assertTrue(inside() || tallerThanItsGridButShown(node), "$description is not inside the $FIT_WIDTH x $FIT_HEIGHT window: ${node.getUnclippedBoundsInRoot()}")
}

/**
 * True when [node] sits in the tile grid, is taller than the grid's visible height (so no layout of the bars above
 * could show it whole), and is scrolled so that it fills the grid down to the window's bottom, from its own top or from
 * further down: as much of it as can be shown is shown. [assertTopCanBeShown] checks its top. Only extreme cases reach
 * this: a very long folder name on a tile with larger text, under a long path.
 */
@OptIn(ExperimentalTestApi::class)
private fun DesktopComposeUiTest.tallerThanItsGridButShown(node: androidx.compose.ui.test.SemanticsNodeInteraction): Boolean {
    val grids = onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes()
    if (grids.isEmpty()) return false
    val grid = grids[0].boundsInRoot
    // Unclipped, in pixels like the grid's bounds: the clipped bounds would stop at the window's edge.
    val bounds = with(density) { node.getUnclippedBoundsInRoot().let { androidx.compose.ui.geometry.Rect(it.left.toPx(), it.top.toPx(), it.right.toPx(), it.bottom.toPx()) } }
    val insideGridSideways = bounds.left >= grid.left && bounds.right <= grid.right
    return insideGridSideways && bounds.height > grid.height && bounds.top < grid.bottom && bounds.bottom >= grid.bottom
}

/** The top of [node], which is taller than the grid it is in, is in view, or comes into view when the grid is scrolled to it. */
@OptIn(ExperimentalTestApi::class)
private fun DesktopComposeUiTest.assertTopCanBeShown(description: String, node: androidx.compose.ui.test.SemanticsNodeInteraction) {
    val grid = onAllNodes(hasScrollToIndexAction())[0]
    fun belowGridTop() = node.fetchSemanticsNode().positionInRoot.y - grid.fetchSemanticsNode().positionInRoot.y
    if (belowGridTop() < 0) {
        assertTrue(mainClock.autoAdvance, "the top of $description needs scrolling into view in a case with a stopped clock")
        val up = belowGridTop()
        grid.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> check(scrollBy(0f, up)) { "the grid took no scroll" } }
        waitForIdle()
    }
    // Half a pixel of room: a scroll goes by whole pixels.
    assertTrue(belowGridTop() >= -0.5f && belowGridTop() < grid.fetchSemanticsNode().size.height, "the top of $description can't be scrolled into view")
}

/** No text of the window is cut off: every text node reports that its layout did not overflow. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.assertNoTextClipped() {
    val clipped = onAllNodes(SemanticsMatcher.expectValue(KitSemantics.TextOverflowed, true), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .map { it.config.getOrNull(SemanticsProperties.Text)?.joinToString { text -> text.text } }
    assertEquals(emptyList(), clipped, "these texts are cut off")
    val measured = onAllNodes(SemanticsMatcher.keyIsDefined(KitSemantics.TextOverflowed), useUnmergedTree = true).fetchSemanticsNodes()
    assertTrue(measured.isNotEmpty(), "no text reported its layout, so nothing was checked")
}

/** The controls of [case] that must be in view, found by their own words and by their number. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.assertRequiredControlsInView(case: FitCase, includeUiTexts: Boolean) {
    val texts = (if (includeUiTexts) case.uiTexts else emptyList()) + case.userTexts.take(if (case.toggleables > 0) case.userTexts.size else 1)
    for (text in texts) {
        assertInsideWindow("'$text'", onAllNodes(hasText(text), useUnmergedTree = true)[0], hasText(text))
    }
    // Photo tiles are left out of the count: the grid makes only as many as fit, which depends on the appearance.
    val photoTile = SemanticsMatcher("is a photo tile") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PHOTO_TILE_TAG_PREFIX) == true
    }
    val inLeftOutList = androidx.compose.ui.test.hasAnyAncestor(
        SemanticsMatcher("is a heading or row of the left-out list") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag).let { it != null && (it.startsWith("reviewRow-") || it.startsWith("reviewHeading-")) }
        },
    )
    val clickables = onAllNodes(hasClickAction().or(isToggleable()).and(photoTile.not()).and(inLeftOutList.not()))
    val nodes = clickables.fetchSemanticsNodes()
    assertEquals(case.clickables, nodes.size, "the number of clickable controls")
    for (i in nodes.indices) assertInsideWindow("clickable control ${i + 1}", clickables[i])
    for ((tag, count) in case.leftOutParts) {
        onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag))
        val buttons = onAllNodes(hasClickAction().and(androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag))))
        assertEquals(count, buttons.fetchSemanticsNodes().size, "the buttons of $tag")
        for (i in 0 until count) assertInsideWindow("button ${i + 1} of $tag", buttons[i])
    }
}

/** Presses **+ Add a folder** in the top bar and waits for the dialog the picked folder leads to. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openAddFolder() {
    awaitUntil("the top bar") { onAllNodes(hasTestTag(photopher.ui.shell.ADD_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
    onNode(hasTestTag(photopher.ui.shell.ADD_FOLDER_TAG)).performClick()
    awaitDialog()
}

/** Waits until a dialog is open and drawn. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.awaitDialog() {
    awaitUntil("a dialog") { onAllNodes(hasTestTag(photopher.ui.kit.DIALOG_TAG)).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
}

/** On Welcome, picks a folder with the choose button and adds it to the list under its filled-in name. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.addWelcomeRow() {
    awaitUntil("the choose button") { onAllNodes(hasTestTag(photopher.ui.welcome.CHOOSE_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
    // Welcome scrolls: with long rows and larger text the button may be below the fold.
    onNode(hasTestTag(photopher.ui.welcome.CHOOSE_FOLDER_TAG)).performScrollTo().performClick()
    awaitDialog()
    onNode(hasTestTag(photopher.ui.kit.DIALOG_MAIN_TAG)).performClick()
    awaitUntil("the dialog to close") { onAllNodes(hasTestTag(photopher.ui.kit.DIALOG_TAG)).fetchSemanticsNodes().isEmpty() }
    waitForIdle()
}

/** Goes to album [id] with the side bar's entry, and waits until it is drawn. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openAlbum(id: Long) {
    val entry = hasTestTag(photopher.ui.shell.sideBarAlbumTag(photopher.core.album.AlbumId(id)))
    awaitUntil("the album in the side bar") { onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
    onNode(entry).performScrollTo().performClick()
    awaitUntil("the album") { onAllNodes(hasTestTag(photopher.ui.kit.ALBUM_HEADING_TAG)).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
}

/** Opens photo [id] of the level or album shown, then the list of albums to add it to. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openAddToAlbum(id: Long) {
    val tile = hasTestTag(photopher.ui.kit.photoTileTag(photopher.core.photo.PhotoId(id)))
    onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(tile)
    onNode(tile).performClick()
    val button = hasTestTag(photopher.ui.photo.ADD_TO_ALBUM_TAG)
    awaitUntil("the photo view") { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
    onNode(button).performClick()
    awaitDialog()
    // Long enough that the next press is one of its own.
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Presses **Select** and ticks the photos [ids] of the level or album shown, then goes back to its top. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.selectPhotos(vararg ids: Long) {
    onNode(hasTestTag(photopher.ui.shell.SELECT_TAG)).performClick()
    for (id in ids) {
        val tile = hasTestTag(photopher.ui.kit.photoTileTag(photopher.core.photo.PhotoId(id)))
        onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(tile)
        // Long enough that the press is no second click of the one before.
        mainClock.advanceTimeBy(600)
        onNode(tile).performClick()
        waitForIdle()
    }
    // Off any tile whose name would come up as hover text over the picture of the state.
    onRoot().performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
    if (ids.isNotEmpty()) onAllNodes(hasScrollToIndexAction())[0].performScrollToIndex(0)
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Opens the list of albums for the photos ticked. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.addSelection() {
    onNode(hasTestTag(photopher.ui.shell.ADD_SELECTION_TAG)).performClick()
    awaitDialog()
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Waits for a message, and shows the top of the level over it. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.awaitMessageAtTop() {
    awaitUntil("the message") { onAllNodes(hasTestTag(photopher.ui.kit.MESSAGE_BAR_TAG)).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
    onAllNodes(hasScrollToIndexAction())[0].performScrollToIndex(0)
    waitForIdle()
}

/** Opens photo [id] of the album shown. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openPhotoOfAlbum(id: Long) {
    val tile = hasTestTag(photopher.ui.kit.photoTileTag(photopher.core.photo.PhotoId(id)))
    onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(tile)
    onNode(tile).performClick()
    awaitUntil("the photo view") { onAllNodes(hasTestTag(photopher.ui.photo.TAKE_OUT_OF_ALBUM_TAG)).fetchSemanticsNodes().isNotEmpty() }
    // Long enough that the next press is one of its own.
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Opens the rename dialog of the album shown, and types [name] over the old one when given. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openRenameAlbum(name: String? = null) {
    onNode(hasTestTag(photopher.ui.shell.RENAME_ALBUM_TAG)).performClick()
    awaitDialog()
    if (name != null) onNode(hasTestTag(NAME_BOX_TAG)).performTextInput(name)
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Opens the question whether to delete the album shown. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openDeleteAlbum() {
    onNode(hasTestTag(photopher.ui.shell.DELETE_ALBUM_TAG)).performClick()
    awaitDialog()
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Opens the new-album dialog from the side bar, and types [name] when given. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openNewAlbum(name: String? = null) {
    val entry = hasTestTag(photopher.ui.shell.NEW_ALBUM_TAG)
    awaitUntil("the side bar") { onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
    onNode(entry).performScrollTo().performClick()
    awaitDialog()
    if (name != null) onNode(hasTestTag(NAME_BOX_TAG)).performTextInput(name)
    waitForIdle()
}

/** Goes to the left-out images with the side bar's entry, and waits until their heading and list are drawn. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openLeftOut() {
    awaitUntil("the side bar") { onAllNodes(hasTestTag(photopher.ui.shell.LEFT_OUT_TAG)).fetchSemanticsNodes().isNotEmpty() }
    onNode(hasTestTag(photopher.ui.shell.LEFT_OUT_TAG)).performClick()
    awaitUntil("My photos to go") { onAllNodes(hasTestTag(photopher.ui.shell.ADD_FOLDER_TAG)).fetchSemanticsNodes().isEmpty() }
    waitForIdle()
}

/** Presses **Show** in the row of left-out image [id] and waits for its picture or message. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.pressShow(id: Long) {
    val row = hasTestTag(photopher.ui.kit.reviewRowTag(id))
    onNode(hasScrollToIndexAction()).performScrollToNode(row)
    // Show is the first of the row's buttons.
    onAllNodes(hasClickAction().and(androidx.compose.ui.test.hasAnyAncestor(row)))[0].performClick()
    awaitUntil("the picture area") { onAllNodes(hasTestTag(photopher.ui.kit.REVIEW_PICTURE_TAG), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
}

/** The [index]th button of the left-out row or heading with [tag], brought into view. Found by place, so in every language. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.leftOutButton(tag: String, index: Int): androidx.compose.ui.test.SemanticsNodeInteraction {
    onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag))
    return onAllNodes(hasClickAction().and(androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag))))[index]
}

/** Presses that button and waits until its row or heading has changed; then long enough that the next press is one of its own. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.pressLeftOut(tag: String, index: Int) {
    val buttons = hasClickAction().and(androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag)))
    val before = onAllNodes(buttons).fetchSemanticsNodes().size
    leftOutButton(tag, index).performClick()
    awaitUntil("the change of $tag") { onAllNodes(buttons).fetchSemanticsNodes().size != before || tag.startsWith("reviewHeading") }
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** The end of the look of the added folder [folder], called [name], that found [photos] photos and left out [leftOut] images. */
fun folderAdded(name: String, photos: Int, alreadyInsideOf: photopher.core.library.TrackedFolder? = null, folder: Long = 7, leftOut: Int = 0) = photopher.core.work.LockOutcome.Finished(
    photopher.core.work.LockJob.FolderAdded(photopher.core.place.TrackedFolderId(folder), name),
    photopher.core.scan.ScanResult.Finished(emptyList(), emptyList(), photos, 0, addedFolder = photopher.core.scan.AddedFolderSummary(photos, alreadyInsideOf, leftOut)),
)

/** Emits [folderAdded] and waits for its message. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.raiseFolderAdded(rig: Rig, name: String, photos: Int, alreadyInsideOf: photopher.core.library.TrackedFolder? = null, folder: Long = 7, leftOut: Int = 0) {
    check(rig.outcomes.tryEmit(folderAdded(name, photos, alreadyInsideOf, folder, leftOut))) { "the outcome was not taken" }
    awaitUntil("the folder-added message") { onAllNodes(hasTestTag(photopher.ui.kit.MESSAGE_BAR_TAG)).fetchSemanticsNodes().isNotEmpty() }
}

/**
 * Opens the first photo of the level shown, copies it with Ctrl+C (an action message) and goes back to the level
 * with Escape, scrolled to its top. Keys and tags only, so it works in every language.
 */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.copyAPhotoAndGoBack(rig: Rig) {
    val photo = SemanticsMatcher("is a photo tile") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PHOTO_TILE_TAG_PREFIX) == true }
    // Under the bars, with larger text, the first photo can be below the fold.
    onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(photo)
    waitForIdle()
    onAllNodes(photo)[0].performClick()
    awaitUntil("the photo view") { onAllNodes(photo).fetchSemanticsNodes().isEmpty() }
    onRoot().performKeyInput { keyDown(androidx.compose.ui.input.key.Key.CtrlLeft); pressKey(androidx.compose.ui.input.key.Key.C); keyUp(androidx.compose.ui.input.key.Key.CtrlLeft) }
    awaitUntil("the copy") { rig.sharing.copied.isNotEmpty() }
    onRoot().performKeyInput { pressKey(androidx.compose.ui.input.key.Key.Escape) }
    awaitUntil("the level again") { onAllNodes(photo).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
    onAllNodes(hasScrollToIndexAction())[0].performScrollToIndex(0)
    waitForIdle()
}

/** Goes to Folders with the side bar's entry, and waits until its rows, or its empty state, are drawn. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openFolders() {
    awaitUntil("the side bar") { isThere(photopher.ui.shell.FOLDERS_TAG) }
    onNode(hasTestTag(photopher.ui.shell.FOLDERS_TAG)).performClick()
    awaitUntil("Folders") { isThere(photopher.ui.kit.FOLDERS_PAGE_TAG) }
    // Long enough that the next press is one of its own.
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** In Folders, presses **Change name** in the row of folder [id], and types [name] over the old one when given. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openChangeName(id: Long, name: String? = null) {
    onNode(hasTestTag(photopher.ui.folders.changeNameTag(photopher.core.place.TrackedFolderId(id)))).performScrollTo().performClick()
    awaitDialog()
    if (name != null) onNode(hasTestTag(NAME_BOX_TAG)).performTextInput(name)
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** In Folders, presses **Stop using this folder** in the row of folder [id] and waits for its dialog. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openStopUsing(id: Long) {
    onNode(hasTestTag(photopher.ui.folders.stopUsingTag(photopher.core.place.TrackedFolderId(id)))).performScrollTo().performClick()
    awaitDialog()
    mainClock.advanceTimeBy(600)
    waitForIdle()
}
