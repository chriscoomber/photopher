package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import photopher.core.album.AlbumId
import photopher.core.appearance.Appearance
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.ui.albums.albumChoiceTag
import photopher.ui.photo.SHOW_IN_FULL_WINDOW_TAG
import photopher.ui.photo.TAKE_OUT_OF_ALBUM_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.PHOTO_AREA_TAG
import photopher.ui.kit.PHOTO_MESSAGE_BOX_TAG
import photopher.ui.kit.PHOTO_REASON_TAG
import photopher.ui.kit.photoTileTag
import java.time.LocalDateTime
import java.util.Locale
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The photo view fits the window in both layouts, in all four appearance combinations, in English and in the
 * pseudo-language: the way back, the position and the button row are in view without scrolling and never under the
 * message bar; Previous and Next are in view (narrow: after scrolling to them); no text is cut off; and the photo
 * area has the same size and place for an ordinary photo, a damaged one and one with a message showing.
 *
 * The narrow layout is checked at the smallest window (1024 x 640). The normal layout needs a content area at least
 * as wide as the switch point, so it is checked at the narrowest width that shows it (1280, or 1464 with Larger
 * text) and the smallest height, 640.
 */
@OptIn(ExperimentalTestApi::class)
class PhotoViewFitUiTest {
    /**
     * One of the photo view's states: ordinary, damaged, ordinary with the "Copied" message showing, or the next photo with
     * the message about the one just taken out, whose file name is long.
     */
    enum class Variant(val message: Boolean) { ORDINARY(false), DAMAGED(false), WITH_MESSAGE(true), TAKEN_OUT(true) }

    private val longFile = "Screenshot of a very long conversation about the family holiday_2023-08-14-10-41-22-123_com.messaging.app.png"

    private val longPlace = "C:\\Users\\someone-with-a-long-name\\Documents\\Photos and Pictures\\From Many Years Ago"
    private val longName = "Holiday photos from the long summer trip with all the family"

    /** A tracked folder with a photo of its own, holding a folder with a long name and 212 photos. */
    private fun library(): LibrarySnapshot {
        val inner = "$longPlace\\$longName"
        return snapshotOf(
            1,
            listOf(trackedFolder(1, longPlace, "Photos and Pictures")),
            listOf(folderNode(10, longPlace), folderNode(11, inner, parent = 10)),
            listOf(photoSummary(1000, 10, "own.jpg")) + (1..212L).map { photoSummary(it, 11, "IMG_$it.JPG", LocalDateTime.of(2019, 12, 25, 10, 41).minusMinutes(it)) },
        )
    }

    private fun windowWidth(narrow: Boolean, appearance: Appearance) = when {
        narrow -> FIT_WIDTH
        appearance.largerText -> NORMAL_WIDTH_LARGER_TEXT
        else -> NORMAL_WIDTH
    }

    private fun DesktopComposeUiTest.openPhotoView(rig: Rig, appearance: Appearance, photo: Long) {
        showApp(rig, startOnWelcome = false, appearance)
        clickText("Photos and Pictures")
        clickText(longName)
        val tile = hasTestTag(photoTileTag(PhotoId(photo)))
        awaitUntil("the photo tile") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(tile)[0].performClick()
        awaitUntil("the photo view") { onAllNodes(hasTestTag(PHOTO_AREA_TAG)).fetchSemanticsNodes().isNotEmpty() && (shows("IMG_$photo.JPG") || shows(longFile)) }
        repeat(5) { mainClock.advanceTimeByFrame() }
    }

    private fun DesktopComposeUiTest.clickText(text: String) {
        val matcher = hasText(text, substring = true).and(hasClickAction())
        awaitUntil("'$text'") { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        val nodes = onAllNodes(matcher)
        nodes[nodes.fetchSemanticsNodes().withIndex().maxBy { it.value.positionInRoot.x }.index].performClick()
        waitForIdle()
    }

    /** The bounds of the clickable with [text] in it, or of the node with [tag]. */
    private fun DesktopComposeUiTest.boundsOf(matcher: SemanticsMatcher): Rect {
        val node = onAllNodes(matcher)[0].getUnclippedBoundsInRoot()
        return Rect(node.left.value, node.top.value, node.right.value, node.bottom.value)
    }

    private fun clickableWith(text: String) = hasClickAction().and(hasText(text, substring = true))

    private fun assertInside(what: String, bounds: Rect, width: Int) {
        assertTrue(
            bounds.left >= 0f && bounds.top >= 0f && bounds.right <= width && bounds.bottom <= FIT_HEIGHT,
            "$what is not inside the $width x $FIT_HEIGHT window: $bounds",
        )
    }

    /** The [buttons] are 12 apart, and the last, which is no action on the photo, is 24 from the one before on the same line. */
    private fun assertApart(buttons: List<Rect>) {
        for ((before, after) in buttons.zipWithNext()) {
            val gap = if (after == buttons.last()) 23f else 11f
            assertTrue(after.left >= before.right + gap || after.top >= before.bottom + 11f, "the buttons at $before and $after are too close")
        }
    }

    private fun DesktopComposeUiTest.checkFits(narrow: Boolean, appearance: Appearance, variant: Variant, words: Words): Rect {
        val width = windowWidth(narrow, appearance)
        val rig = Rig(snapshot = MutableStateFlow(library()), fileNames = if (variant == Variant.TAKEN_OUT) mapOf(2L to longFile) else emptyMap())
        if (variant == Variant.DAMAGED) rig.pictures.damaged += PhotoId(2)
        openPhotoView(rig, appearance, photo = 2)
        if (variant.message) {
            clickText(if (variant == Variant.TAKEN_OUT) words.notAPhoto else words.copyPicture)
            awaitUntil("the message bar") { onAllNodes(hasTestTag(MESSAGE_BAR_TAG)).fetchSemanticsNodes().isNotEmpty() }
            repeat(5) { mainClock.advanceTimeByFrame() }
        }
        val photoArea = boundsOf(hasTestTag(PHOTO_AREA_TAG))
        // In view without scrolling: the way back, the position, the photo area and the button row.
        assertInside("Back", boundsOf(clickableWith(words.back)), width)
        assertInside("the photo area", photoArea, width)
        val copy = boundsOf(clickableWith(words.copyPicture))
        assertInside("Copy picture", copy, width)
        val notAPhoto = boundsOf(clickableWith(words.notAPhoto))
        assertInside("Not a photo", notAPhoto, width)
        val add = boundsOf(clickableWith(words.addToAlbum))
        assertInside("Add to album", add, width)
        val fullWindow = boundsOf(hasTestTag(SHOW_IN_FULL_WINDOW_TAG))
        assertInside("Show in full window", fullWindow, width)
        assertApart(listOf(copy, add, notAPhoto, fullWindow))
        if (variant.message) {
            val bar = boundsOf(hasTestTag(MESSAGE_BAR_TAG))
            assertInside("the message bar", bar, width)
            assertTrue(copy.bottom <= bar.top, "Copy picture ($copy) is under the message bar ($bar)")
            assertTrue(add.bottom <= bar.top, "Add to album ($add) is under the message bar ($bar)")
            assertTrue(notAPhoto.bottom <= bar.top, "Not a photo ($notAPhoto) is under the message bar ($bar)")
            assertTrue(fullWindow.bottom <= bar.top, "Show in full window ($fullWindow) is under the message bar ($bar)")
            if (variant == Variant.TAKEN_OUT) assertInside("Undo", boundsOf(clickableWith(words.undo)), width)
            assertInside("OK", boundsOf(clickableWith(words.ok)), width)
        }
        // Previous and Next: beside the photo in the normal layout; in the narrow one they may need scrolling to.
        for (step in listOf(words.previous, words.next)) {
            val node = onAllNodes(clickableWith(step))[0]
            if (narrow) node.performScrollTo()
            val bounds = boundsOf(clickableWith(step))
            assertInside(step, bounds, width)
            if (narrow && variant.message) {
                assertTrue(bounds.bottom <= boundsOf(hasTestTag(MESSAGE_BAR_TAG)).top, "$step is under the message bar")
            }
        }
        assertNoTextClipped()
        return photoArea
    }

    @ParameterizedTest(name = "{0} layout in {1}")
    @MethodSource("bothLayoutsInEveryAppearance")
    fun `the photo view fits and the photo area keeps its size whatever the photo`(layout: String, appearanceName: String, appearance: Appearance) {
        val narrow = layout == "narrow"
        val width = windowWidth(narrow, appearance)
        val areas = withDefaultLocale(Locale.UK) {
            Variant.entries.associateWith { variant ->
                var area: Rect? = null
                runDesktopComposeUiTest(width, FIT_HEIGHT) { area = checkFits(narrow, appearance, variant, Words.ENGLISH) }
                area!!
            }
        }
        assertEquals(areas[Variant.ORDINARY], areas[Variant.DAMAGED], "a damaged photo moves the photo area")
        assertEquals(areas[Variant.ORDINARY], areas[Variant.WITH_MESSAGE], "a one-row message moves the photo area")
    }

    @ParameterizedTest(name = "{0} layout in {1}")
    @MethodSource("bothLayoutsInEveryAppearance")
    fun `the photo view fits in the pseudo-language`(layout: String, appearanceName: String, appearance: Appearance) {
        val narrow = layout == "narrow"
        withDefaultLocale(Locale.forLanguageTag("en-XA")) {
            for (variant in listOf(Variant.WITH_MESSAGE, Variant.TAKEN_OUT)) runDesktopComposeUiTest(windowWidth(narrow, appearance), FIT_HEIGHT) {
                checkFits(narrow, appearance, variant, Words.PSEUDO)
                val own = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .filter { it.config.getOrElseNullable(photopher.ui.kit.KitSemantics.UserData) { null } != true }
                    .map { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }
                val notBracketed = own.filterNot { it.startsWith("[") && it.endsWith("]") }
                assertEquals(emptyList(), notBracketed, "these texts are not in the pseudo-language")
            }
        }
    }

    @ParameterizedTest(name = "{0} layout in {1}")
    @MethodSource("bothLayoutsInEveryAppearance")
    fun `a photo opened from an album with a long name fits, with the messages about adding a photo and taking one out`(layout: String, appearanceName: String, appearance: Appearance) =
        checkAlbumPhoto(windowWidth(layout == "narrow", appearance), appearance, damaged = false)

    @ParameterizedTest(name = "{0} layout in {1}")
    @MethodSource("bothLayoutsInEveryAppearance")
    fun `a damaged photo of an album with a long name shows all its words beside the same messages`(layout: String, appearanceName: String, appearance: Appearance) =
        checkAlbumPhoto(windowWidth(layout == "narrow", appearance), appearance, damaged = true)

    private fun checkAlbumPhoto(width: Int, appearance: Appearance, damaged: Boolean) {
        for ((locale, words) in listOf(Locale.UK to Words.ENGLISH, Locale.forLanguageTag("en-XA") to Words.PSEUDO)) withDefaultLocale(locale) {
            runDesktopComposeUiTest(width, FIT_HEIGHT) {
                val rig = Rig(snapshot = MutableStateFlow(library().with(album(1, LONGEST_ALBUM_NAME, 2, 3), album(2, longName.take(40)))))
                if (damaged) rig.pictures.damaged += listOf(PhotoId(2), PhotoId(3))
                showApp(rig, startOnWelcome = false, appearance)
                openAlbum(1)
                openAddToAlbum(2)
                onNode(hasTestTag(albumChoiceTag(AlbumId(2)))).performClick()
                awaitUntil("the message bar") { onAllNodes(hasTestTag(MESSAGE_BAR_TAG)).fetchSemanticsNodes().isNotEmpty() }
                assertAlbumPhotoFits(words, width, appearance, damaged)
                mainClock.advanceTimeBy(600)
                onNode(hasTestTag(TAKE_OUT_OF_ALBUM_TAG)).performClick()
                awaitUntil("the photo beside it") { shows("IMG_3.JPG") }
                awaitUntil("the message about it") { shows(LONGEST_ALBUM_NAME.take(10), substring = true) }
                assertAlbumPhotoFits(words, width, appearance, damaged)
            }
        }
    }

    /** The photo view opened from an album, with a message showing: everything is in view, 12 apart and clear of the message. */
    private fun DesktopComposeUiTest.assertAlbumPhotoFits(words: Words, width: Int, appearance: Appearance, damaged: Boolean) {
        repeat(5) { mainClock.advanceTimeByFrame() }
        val bar = boundsOf(hasTestTag(MESSAGE_BAR_TAG))
        assertInside("the message bar", bar, width)
        assertInside("Back", boundsOf(clickableWith(words.back)), width)
        val buttons = listOf(clickableWith(words.copyPicture), clickableWith(words.addToAlbum), hasTestTag(TAKE_OUT_OF_ALBUM_TAG), hasTestTag(SHOW_IN_FULL_WINDOW_TAG)).map { boundsOf(it) }
        // The made-up language's longer words, with the widest name and larger text, leave no room for the last button beside a
        // message in the narrow layout: it has to be scrolled to, and then it is clear of the message. Real words always fit.
        val scrollsToLast = words == Words.PSEUDO && appearance.largerText && width == FIT_WIDTH && buttons.last().bottom > bar.top
        for (bounds in if (scrollsToLast) buttons.dropLast(1) else buttons) {
            assertInside("a button", bounds, width)
            assertTrue(bounds.bottom <= bar.top, "the button at $bounds is under the message bar ($bar)")
        }
        assertApart(buttons)
        if (scrollsToLast) {
            onNode(hasTestTag(SHOW_IN_FULL_WINDOW_TAG)).performScrollTo()
            assertTrue(boundsOf(hasTestTag(SHOW_IN_FULL_WINDOW_TAG)).bottom <= bar.top, "the last button can't be scrolled clear of the message")
            onNode(hasTestTag(TAKE_OUT_OF_ALBUM_TAG)).performScrollTo()
        }
        assertEquals(0, onAllNodes(clickableWith(words.notAPhoto)).fetchSemanticsNodes().size)
        for (button in listOf(words.undo, words.ok)) assertInside(button, boundsOf(clickableWith(button)), width)
        assertNoTextClipped()
        if (damaged) assertDamagedWordsShow(bar)
    }

    /** The box in the photo's place is whole inside its area, and the reason line can be brought clear of the message [bar]. */
    private fun DesktopComposeUiTest.assertDamagedWordsShow(bar: Rect) {
        val area = boundsOf(hasTestTag(PHOTO_AREA_TAG))
        val box = boundsOf(hasTestTag(PHOTO_MESSAGE_BOX_TAG))
        assertTrue(box.top >= area.top && box.bottom <= area.bottom, "the box ($box) is not inside the photo area ($area)")
        // By the wheel, as she would, over the part in view: just above the message.
        fun turnWheel(by: Float) = repeat(5) {
            onRoot().performMouseInput { moveTo(Offset(area.center.x, bar.top - 10f)); scroll(by) }
            repeat(30) { mainClock.advanceTimeByFrame() }
        }
        turnWheel(100f)
        val reason = boundsOf(hasTestTag(PHOTO_REASON_TAG))
        assertTrue(reason.bottom <= bar.top, "the reason line ($reason) can't be scrolled clear of the message ($bar)")
        turnWheel(-100f)
    }

    /** The words the checks look for: parts of the English or of the pseudo-language's words. */
    enum class Words(val back: String, val copyPicture: String, val addToAlbum: String, val ok: String, val previous: String, val next: String, val notAPhoto: String, val undo: String) {
        ENGLISH("Back to", "Copy picture", "Add to album", "OK", "Previous", "Next", "Not a photo", "Undo"),
        PSEUDO("B\u00e1\u00e7k", "\u00c7\u00f3py", "[\u00c1dd t\u00f3", "[\u00d3K", "Pr\u00e9v", "[\u00d1\u00e9xt", "[\u00d1\u00f3t \u00e1", "[\u00da\u00f1d\u00f3"),
    }

    companion object {
        /** The narrowest windows (with the 232 or 272 wide side bar) whose content area gets the normal layout. */
        const val NORMAL_WIDTH = 1280
        const val NORMAL_WIDTH_LARGER_TEXT = 1464

        @JvmStatic
        fun bothLayoutsInEveryAppearance(): Stream<Arguments> =
            listOf("narrow", "normal").flatMap { layout ->
                appearanceCombinations.map { (name, appearance) -> Arguments.of(layout, name, appearance) }
            }.stream()
    }
}
