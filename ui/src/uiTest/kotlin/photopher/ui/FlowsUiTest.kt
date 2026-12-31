package photopher.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import photopher.core.library.LibrarySnapshot
import photopher.core.library.UpToDateLibrary
import photopher.core.place.TrackedFolderId
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.SaveResult
import photopher.core.ports.SystemClock
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.core.work.LockOutcome
import photopher.core.scan.ScanResult
import photopher.core.ports.JobRunner
import photopher.core.ports.LockProgress
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.services.work.WorkQueue
import photopher.ui.browse.BrowseState
import photopher.ui.browse.BrowseView
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Welcome and My photos flows through the whole window content, with fake services. */
@OptIn(ExperimentalTestApi::class)
class FlowsUiTest {
    private val threeSuggestions = listOf(
        suggestionOf("Pictures", KnownFolderKind.PICTURES, "C:\\Users\\test\\Pictures"),
        suggestionOf("Desktop", KnownFolderKind.DESKTOP, "C:\\Users\\test\\Desktop"),
        suggestionOf("Downloads", KnownFolderKind.DOWNLOADS, "C:\\Users\\test\\Downloads"),
    )

    @Test
    fun `the welcome screen shows its wording and one row per suggestion, none ticked`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(threeSuggestions))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Welcome to Photopher").assertExists()
        onNodeWithText("Photopher shows you the photos that are already on your computer.").assertExists()
        onNodeWithText("It never moves, changes or deletes them.").assertExists()
        onNodeWithText("Where are your photos?").assertExists()
        onNodeWithText("We found these folders on your computer. Tick the ones you'd like Photopher to look in.").assertExists()
        for (suggestion in threeSuggestions) {
            onNodeWithText(suggestion.name).assertExists()
            onNodeWithText(suggestion.path.toString()).assertExists()
        }
        onNodeWithText("Not now").assertExists()
        onAllNodes(isToggleable()).assertCountEquals(3)
        for (i in 0 until 3) onAllNodes(isToggleable())[i].assertIsOff()
    }

    @Test
    fun `the main button counts the ticks with the right plural and is greyed out with none`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(threeSuggestions))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Look for photos in 0 folders").assertExists().assertIsNotEnabled()
        onNodeWithText("Pictures").performClick()
        onNodeWithText("Look for photos in 1 folder").assertExists().assertIsEnabled()
        onNodeWithText("Desktop").performClick()
        onNodeWithText("Look for photos in 2 folders").assertExists().assertIsEnabled()
        onNodeWithText("Pictures").performClick()
        onNodeWithText("Desktop").performClick()
        onNodeWithText("Look for photos in 0 folders").assertExists().assertIsNotEnabled()
    }

    @Test
    fun `ticking a row ticks only that row and a second click unticks it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(threeSuggestions))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Desktop").performClick()
        val rows = onAllNodes(isToggleable())
        rows[0].assertIsOff()
        rows[1].assertIsOn()
        rows[2].assertIsOff()
        onNodeWithText("Desktop").performClick()
        onAllNodes(isToggleable())[1].assertIsOff()
    }

    @Test
    fun `not now opens My photos with the no photos yet state`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(threeSuggestions))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Not now").performClick()
        awaitUntil("the empty state") { shows("No photos yet.") }

        assertEquals(1, rig.welcome.skipped)
        onNodeWithText("Tell Photopher which folder your photos are in.").assertExists()
        onAllNodesWithText("My photos").assertCountEquals(2)
        onAllNodesWithText("Welcome to Photopher").assertCountEquals(0)
    }

    @Test
    fun `pressing the main button opens My photos`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(threeSuggestions))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Pictures").performClick()
        onNodeWithText("Downloads").performClick()
        onNodeWithText("Look for photos in 2 folders").performClick()
        awaitUntil("My photos") { shows("My photos") }

        assertEquals(listOf(listOf(threeSuggestions[0], threeSuggestions[2])), rig.welcome.completed)
        onAllNodesWithText("Welcome to Photopher").assertCountEquals(0)
    }

    @Test
    fun `a full disk keeps the welcome screen and lets the buttons work again`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(threeSuggestions))
        var answers = 0
        rig.welcome.onComplete = { if (answers++ == 0) SaveResult.DiskFull else SaveResult.Ok(Unit) }
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Pictures").performClick()
        onNodeWithText("Look for photos in 1 folder").performClick()
        waitForIdle()
        onNodeWithText("Welcome to Photopher").assertExists()
        onNodeWithText("Look for photos in 1 folder").assertIsEnabled()

        onNodeWithText("Look for photos in 1 folder").performClick()
        awaitUntil("My photos after the second try") { !shows("Welcome to Photopher") }
        assertEquals(2, rig.welcome.completed.size)
    }

    @Test
    fun `with no suggestions the welcome screen asks for a folder, with Not now`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(emptyList()))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Welcome to Photopher").assertExists()
        onNodeWithText("Choose a folder where your photos are").assertExists()
        onNodeWithText("Choose a folder…").assertExists()
        onNodeWithText("Not now").assertExists()
        onAllNodes(androidx.compose.ui.test.hasText("Look for photos", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `while the suggestions load the welcome screen shows only its title and lead`() = runDesktopComposeUiTest(1024, 640) {
        val gate = CompletableDeferred<Unit>()
        val rig = Rig(tracking = FakeTracking(threeSuggestions, gate))
        showApp(rig, startOnWelcome = true)
        waitForIdle()

        onNodeWithText("Welcome to Photopher").assertExists()
        onNodeWithText("It never moves, changes or deletes them.").assertExists()
        onAllNodesWithText("Not now").assertCountEquals(0)
        onAllNodesWithText("Where are your photos?").assertCountEquals(0)

        gate.complete(Unit)
        awaitUntil("the suggestions") { shows("Where are your photos?") }
    }

    @Test
    fun `the app opens on My photos when told Welcome is done`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig()
        showApp(rig, startOnWelcome = false)
        awaitUntil("the empty state") { shows("No photos yet.") }
        onAllNodesWithText("Welcome to Photopher").assertCountEquals(0)
    }

    @Test
    fun `pressing the main button never shows the nothing found state before the lock`() = runDesktopComposeUiTest(1024, 640) {
        // A real work queue whose runner waits until it is released, so the lock stays on as long as the test wants.
        val release = CompletableDeferred<Unit>()
        val runner = object : JobRunner {
            override val kinds = setOf(LockKind.FIRST_SCAN)
            override suspend fun run(job: LockJob, progress: LockProgress): JobResult {
                release.await()
                return JobResult.Done(ScanResult.Finished(emptyList(), emptyList(), 0, 0))
            }
        }
        val queue = WorkQueue(listOf(runner), SystemClock)
        val queueScope = CoroutineScope(Job())
        queue.start(queueScope) { UpToDateLibrary(LibrarySnapshot.EMPTY, emptyList()) }
        val rig = Rig(tracking = FakeTracking(threeSuggestions), lock = kotlinx.coroutines.flow.MutableStateFlow(LockState.Idle))
        val seen = java.util.concurrent.CopyOnWriteArrayList<BrowseView>()
        val recorderScope = CoroutineScope(Job())
        try {
            // Completing Welcome tracks the folder (the library publishes it a moment later) and sends the job.
            rig.welcome.onComplete = { chosen ->
                queue.send(LockJob.FirstScan(listOf(TrackedFolderId(1))))
                SaveResult.Ok(Unit)
            }
            // The window watches the work queue's own lock.
            val windowRig = Rig(
                tracking = rig.tracking, welcome = rig.welcome, snapshot = rig.snapshot, store = rig.store,
                lock = rig.lock,
            )
            recorderScope.launch { queue.lockState.collect { windowRig.lock.value = it } }

            showApp(windowRig, startOnWelcome = true)
            waitForIdle()
            val recorder = BrowseState(navOver(windowRig.snapshot, recorderScope).shown, queue.lockState, recorderScope)
            recorderScope.launch { recorder.view.collect { seen += it } }

            onNodeWithText("Pictures").performClick()
            // Only what the recorder sees from the press on counts; what it saw before is the state of a fresh start.
            seen.clear()
            onNodeWithText("Look for photos in 1 folder").performClick()
            awaitUntil("My photos") { !shows("Welcome to Photopher") && shows("My photos") }

            // The library has not yet published the new tracked folder; the lock is already on.
            assertFalse(shows("We didn't find any photos", substring = true), "the nothing found state showed while the scan was still to run")
            assertFalse(shows("No photos yet."), "the no folders state showed while the scan was still to run")

            // The library now publishes the tracked folder, still with no photos, while the job is still running.
            windowRig.snapshot.value = snapshotOf(2, tracked = listOf(trackedFolder(1, "C:\\Users\\test\\Pictures", "Pictures")))
            // Wait for the new snapshot to be worked out: a probe with no lock on reaches NothingFound only once it has been.
            val probe = BrowseState(
                navOver(windowRig.snapshot, recorderScope).shown, kotlinx.coroutines.flow.MutableStateFlow(LockState.Idle), recorderScope,
            )
            awaitUntil("the new snapshot to be worked out") { probe.view.value == BrowseView.NothingFound(0) }
            awaitUntil("a frame after it") { true }
            assertFalse(shows("We didn't find any photos", substring = true), "the nothing found state showed before the runner was released")
            assertFalse(seen.any { it == BrowseView.NothingFound(0) || it == BrowseView.NoFolders }, "views seen: $seen")

            release.complete(Unit)
            awaitUntil("the nothing found state after the lock") { shows("We didn't find any photos", substring = true) }
        } finally {
            recorderScope.cancel()
            queueScope.cancel()
        }
    }

    /** A place in My photos of its own over [snapshot], working out levels on the default context. */
    private fun navOver(snapshot: kotlinx.coroutines.flow.StateFlow<photopher.core.library.LibrarySnapshot>, scope: CoroutineScope) =
        photopher.ui.nav.NavState(snapshot, Grouping(Locale.getDefault()), kotlinx.coroutines.Dispatchers.Default, scope, ShowBy.FOLDER)
}
