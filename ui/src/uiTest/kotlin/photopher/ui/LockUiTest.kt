package photopher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.appearance.Appearance
import photopher.core.ports.KnownFolderKind
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.KitButton
import photopher.ui.kit.LocalInputLocked
import photopher.ui.kit.PROGRESS_PANEL_TAG
import photopher.ui.shell.inputGate
import photopher.ui.theme.PhotopherTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** The mouse's back button (button 3). */
private val BackButton = MouseButton(3)

/** The scan lock: the busy sign, the progress panel, and that nothing responds while it is on. */
@OptIn(ExperimentalTestApi::class, ExperimentalFoundationApi::class)
class LockUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val library = libraryOf(1, listOf("Holidays"), photosPerFolder = 3)

    private fun lockedRig(): Rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(library))

    // ---- The busy sign and the panel ----

    @Test
    fun `the busy sign shows at once and the panel after a second`() = runDesktopComposeUiTest(1024, 640) {
        // The spinner turns for ever, so the clock is driven by hand: waiting for idle would wait for ever.
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        awaitUntil("My photos") { shows("My photos") }

        rig.lock.value = lockedAt(mainClock.currentTime, done = 10, total = 100)
        awaitUntil("the busy sign") { shows("Please wait") }
        assertEquals(false, shows("Please wait: Photopher is looking", substring = true), "the panel showed at once")

        mainClock.advanceTimeBy(900)
        awaitUntil("a frame") { true }
        assertEquals(false, shows("Please wait: Photopher is looking", substring = true), "the panel showed before a second had passed")
        assertEquals(true, shows("Please wait"))

        mainClock.advanceTimeBy(200)
        awaitUntil("the panel") { shows("Please wait: Photopher is looking", substring = true) }
        assertEquals(false, shows("Please wait"), "the busy sign stayed beside the panel")
    }

    @Test
    fun `the panel shows the heading, second line and a separated count`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        // Older than a second already when it is first seen: the panel shows at once.
        rig.lock.value = lockedAt(-5_000, done = 1250, total = 8000)
        awaitUntil("the panel") { shows("Please wait: Photopher is looking for your photos.") }

        onNodeWithText("Finding photos and making small previews of them.").assertExists()
        onNodeWithText("1,250 of about 8,000 · You can look around once this is finished.").assertExists()
        val bar = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        val info = bar.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(1250f / 8000f, info.current, 0.001f)
    }

    @Test
    fun `before anything is found the panel shows only the note and an empty bar`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        rig.lock.value = lockedAt(-5_000, done = 0, total = 0)
        awaitUntil("the panel") { shows("Please wait: Photopher is looking for your photos.") }

        onNodeWithText("You can look around once this is finished.").assertExists()
        assertEquals(false, shows("of about", substring = true))
        val info = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0f, info.current)
    }

    @Test
    fun `the startup check's panel shows its own heading and second line and the count alone`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        rig.lock.value = lockedAt(-5_000, done = 3214, total = 8000, kind = LockKind.STARTUP_CHECK)
        awaitUntil("the panel") { shows("Please wait: Photopher is checking your folders for changes.") }

        onNodeWithText("You can look around once this is finished.").assertExists()
        onNodeWithText("3,214 of about 8,000").assertExists()
        assertEquals(false, shows("Finding photos", substring = true))
    }

    @Test
    fun `before anything is checked the startup check's panel shows no count and keeps its height`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        rig.lock.value = lockedAt(-5_000, kind = LockKind.STARTUP_CHECK)
        awaitUntil("the panel") { shows("Please wait: Photopher is checking your folders for changes.") }
        val panel = onNodeWithTag(PROGRESS_PANEL_TAG)
        val before = panel.fetchSemanticsNode().boundsInRoot.height
        assertEquals(false, shows("of about", substring = true))
        assertEquals(1, onAllNodesWithText("You can look around once this is finished.").fetchSemanticsNodes().size)

        rig.lock.value = lockedAt(-5_000, done = 10, total = 100, kind = LockKind.STARTUP_CHECK)
        awaitUntil("the count") { shows("10 of about 100") }
        assertEquals(before, panel.fetchSemanticsNode().boundsInRoot.height, "the panel grew when the count appeared")
    }

    @Test
    fun `the panel and the busy sign go as soon as the lock ends`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        rig.lock.value = lockedAt(-5_000, done = 5, total = 10)
        awaitUntil("the panel") { shows("Please wait: Photopher is looking", substring = true) }

        rig.lock.value = LockState.Idle
        awaitUntil("the panel to go") { !shows("Please wait: Photopher is looking", substring = true) && !shows("Please wait") }
    }

    // ---- Nothing responds ----

    @Test
    fun `during a lock no click, long click or back button does anything`() = runDesktopComposeUiTest(1024, 640) {
        var locked by mutableStateOf(false)
        var buttonClicks = 0
        var itemClicks = 0
        var itemLongClicks = 0
        var backPresses = 0
        setContent {
            PhotopherTheme(Appearance.DEFAULT) {
                CompositionLocalProvider(LocalInputLocked provides locked) {
                    Column(Modifier.fillMaxSize().inputGate(locked)) {
                        KitButton("Press me", ButtonKind.SECONDARY) { buttonClicks++ }
                        LazyVerticalGrid(GridCells.Fixed(3), Modifier.height(200.dp)) {
                            items((0 until 6).toList()) { i ->
                                Box(
                                    Modifier.size(60.dp).testTag("item-$i")
                                        .combinedClickable(onLongClick = { itemLongClicks++ }, onClick = { itemClicks++ }),
                                )
                            }
                        }
                        // A handler of the kind the later back-button feature will use: one that skips consumed events.
                        Box(
                            Modifier.size(60.dp).testTag("back").pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Press && event.changes.none { it.isConsumed }) backPresses++
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
        fun tryEverything() {
            onNodeWithText("Press me").performClick()
            onNodeWithTag("item-0").performClick()
            onNodeWithTag("item-4").performClick()
            onNodeWithTag("item-1").performTouchInput { longClick() }
            onNodeWithTag("back").performMouseInput { click(button = BackButton) }
        }

        // Sanity: with no lock, each of them works.
        tryEverything()
        waitForIdle()
        assertEquals(listOf(1, 2, 1, 1), listOf(buttonClicks, itemClicks, itemLongClicks, backPresses))

        locked = true
        waitForIdle()
        tryEverything()
        waitForIdle()
        assertEquals(listOf(1, 2, 1, 1), listOf(buttonClicks, itemClicks, itemLongClicks, backPresses), "something responded during the lock")

        locked = false
        waitForIdle()
        tryEverything()
        waitForIdle()
        assertEquals(listOf(2, 4, 2, 2), listOf(buttonClicks, itemClicks, itemLongClicks, backPresses), "input did not come back after the lock")
    }

    @Test
    fun `during a lock the scroll wheel does nothing`() = runDesktopComposeUiTest(1024, 640) {
        var locked by mutableStateOf(false)
        lateinit var scroll: androidx.compose.foundation.ScrollState
        setContent {
            PhotopherTheme(Appearance.DEFAULT) {
                scroll = rememberScrollState()
                Box(Modifier.fillMaxSize().inputGate(locked)) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("list")) {
                        repeat(40) { Box(Modifier.height(100.dp).size(100.dp)) }
                    }
                }
            }
        }
        locked = true
        waitForIdle()
        onNodeWithTag("list").performMouseInput { scroll(300f) }
        waitForIdle()
        assertEquals(0, scroll.value, "the wheel scrolled during the lock")

        locked = false
        waitForIdle()
        onNodeWithTag("list").performMouseInput { scroll(300f) }
        waitForIdle()
        assert(scroll.value > 0) { "the wheel did not scroll after the lock" }
    }

    @Test
    fun `during a lock the welcome screen ignores clicks on its rows and buttons`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(listOf(suggestionOf("Pictures"), suggestionOf("Desktop", KnownFolderKind.DESKTOP))))
        showApp(rig, startOnWelcome = true)
        waitForIdle()
        onNodeWithText("Pictures").performClick()
        waitForIdle()

        rig.lock.value = lockedAt(0)
        mainClock.autoAdvance = false
        awaitUntil("the lock") { true }
        onNodeWithText("Desktop").performClick()
        onNodeWithText("Look for photos in 1 folder").performClick()
        onNodeWithText("Not now").performClick()
        awaitUntil("a frame") { true }

        assertEquals(0, rig.welcome.completed.size)
        assertEquals(0, rig.welcome.skipped)
        // The second row was not ticked by the click, so the count is still one.
        assertEquals(true, shows("Look for photos in 1 folder"))
    }

    @Test
    fun `a key press on a focused control does nothing during a lock`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(listOf(suggestionOf("Pictures"), suggestionOf("Desktop", KnownFolderKind.DESKTOP))))
        showApp(rig, startOnWelcome = true)
        waitForIdle()
        onAllNodes(isToggleable())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        waitForIdle()

        rig.lock.value = lockedAt(0)
        mainClock.autoAdvance = false
        awaitUntil("the lock") { true }
        onAllNodes(isToggleable())[0].performKeyInput { pressKey(Key.Enter); pressKey(Key.Spacebar) }
        awaitUntil("a frame") { true }

        onAllNodes(isToggleable())[0].assertIsOff()
        assertEquals(0, rig.welcome.skipped)
    }

    // ---- Everything looks greyed out ----

    @Test
    fun `during a lock every control looks greyed out`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = lockedRig().also { it.clock = virtualClock() }
        showApp(rig, startOnWelcome = false)
        awaitUntil("My photos") { shows("My photos") }
        val sideBarItem = hasText("My photos").and(hasClickAction())
        onAllNodes(sideBarItem).assertCountEquals(1)
        onNode(sideBarItem).assertIsEnabled()

        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the lock") { shows("Please wait") }
        onNode(sideBarItem).assertIsNotEnabled()

        rig.lock.value = LockState.Idle
        awaitUntil("the lock to end") { !shows("Please wait") }
        onNode(sideBarItem).assertIsEnabled()
    }

    @Test
    fun `during a lock the welcome screen's rows and buttons look greyed out`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(listOf(suggestionOf("Pictures"))))
        showApp(rig, startOnWelcome = true)
        waitForIdle()
        onNodeWithText("Pictures").performClick()
        waitForIdle()
        onNodeWithText("Look for photos in 1 folder").assertIsEnabled()
        onNodeWithText("Not now").assertIsEnabled()
        onAllNodes(isToggleable())[0].assertIsEnabled()

        rig.lock.value = lockedAt(0)
        mainClock.autoAdvance = false
        awaitUntil("the lock") { true }
        onNodeWithText("Look for photos in 1 folder").assertIsNotEnabled()
        onNodeWithText("Not now").assertIsNotEnabled()
        onAllNodes(isToggleable())[0].assertIsNotEnabled()
    }
}
