package photopher.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import photopher.app.start.StartProblem
import photopher.core.concurrency.AppDispatchers
import photopher.core.grouping.Grouping
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.Clipboard
import photopher.core.ports.Clock
import photopher.core.ports.DriveInfo
import photopher.core.ports.FolderPicker
import photopher.core.ports.FileSystemPort
import photopher.core.ports.KnownFolders
import photopher.core.ports.SystemClock
import photopher.core.ports.TargetSize
import photopher.core.work.LockJob
import photopher.data.AppDirs
import photopher.data.settings.SettingsJsonFile
import photopher.services.gone.GoneFile
import photopher.services.library.Library
import photopher.services.photo.CatalogPhotoFacts
import photopher.services.photo.PhotoAccess
import photopher.services.photo.PictureReader
import photopher.services.photo.Share
import photopher.services.album.Albums
import photopher.services.review.Marks
import photopher.services.review.PhotoPreviews
import photopher.services.review.Review
import photopher.services.scan.Reachability
import photopher.services.settings.Prefs
import photopher.services.tracking.AllowedPlaceSet
import photopher.services.tracking.Tracking
import photopher.services.welcome.Welcome
import photopher.services.work.WorkQueue
import photopher.ui.app.UiParts
import java.util.Locale

/** What [AppRoot.open] made. */
sealed interface RootOpenResult {
    /** Everything opened and started; [parts] is what the window shows. */
    data class Opened(val parts: UiParts) : RootOpenResult

    /** Something could not be opened; the window shows [problem]. */
    data class Failed(val problem: StartProblem) : RootOpenResult
}

/**
 * The platform pieces the root wires; tests pass fakes. [files] builds the guarded file port for the given
 * allowed places. [clipboard] is where copied pictures go. [viewTarget] is the size the photo view decodes
 * pictures to (see [WindowSizing.pictureTarget]).
 */
data class PlatformParts(
    val files: (AllowedPlaces) -> FileSystemPort,
    val drives: DriveInfo,
    val knownFolders: KnownFolders,
    val clipboard: Clipboard,
    val viewTarget: TargetSize,
    val picker: FolderPicker,
)

/**
 * The composition root: the only place that knows the concrete classes. It opens the stores, wires the services
 * and the scan, and starts the library and the work queue.
 *
 * [open] and [close] are meant for the start-up thread, one after the other (no concurrent use).
 *
 * @param features the edition's parts (its analyzers run in the scan); none by default
 * @param saves keeps what the user changes in the window being saved when it closes; whoever closes the window waits for it
 * @param workers how many workers each context has, which sizes the scan's processing stage
 */
class AppRoot(
    private val dirs: AppDirs,
    private val dispatchers: AppDispatchers,
    private val pathKeys: PathKeyPolicy,
    private val openers: RootOpeners,
    private val platform: PlatformParts,
    private val features: EditionFeatures = EditionFeatures(emptyList()),
    private val workers: WorkerCounts = ProductionDispatchers.workerCounts(),
    private val clock: Clock = SystemClock,
    private val saves: UserSaves = UserSaves(),
) : AutoCloseable {
    private var parts: RootParts? = null

    /**
     * Loads the settings, opens the stores and libheif (see [RootParts.open]), wires everything, and starts the library, the preview
     * store's following of the catalog and the work queue in [appScope]. With any folder tracked it then sends the
     * startup check, so its lock is on before this returns (and so before the window first shows). A failure to
     * open closes whatever was already opened and returns the problem.
     *
     * Settings that can't be read never stop the start: the usual ones are used instead (see [Prefs.load]).
     *
     * The order matters: the allowed places are loaded before anything can read a user file, and the library
     * and the preview store subscribe before the work queue starts, so no change set is missed. Nothing writes
     * before they have.
     * If a catalog read at start-up throws (an `Exception` other than cancellation, or a `LinkageError`), the
     * stores are closed, a later [close] does nothing and the result is [RootOpenResult.Failed] with a
     * [StartProblem.CatalogUnusable]; any other `Error` and cancellation propagate.
     * Blocks on the stores; call it off the UI thread.
     */
    suspend fun open(appScope: CoroutineScope): RootOpenResult {
        val prefs = Prefs.load(KeptSettingsFile(SettingsJsonFile(dirs.settingsFile, dispatchers.io), saves))
        val opened = when (val result = RootParts.open(dirs, openers)) {
            is RootPartsResult.Opened -> result.parts
            is RootPartsResult.Failed -> return RootOpenResult.Failed(result.problem)
        }
        parts = opened

        val allowed = AllowedPlaceSet(pathKeys)
        val files = platform.files(allowed)
        val scan = ScanWiring.build(opened, files, platform.drives, features, pathKeys, dispatchers, workers, clock)
        val workQueue = WorkQueue(listOf(scan.scanner), clock)
        // After the work queue: adding a folder sends its first look there.
        val tracking = Tracking(
            platform.knownFolders, files, platform.drives, opened.catalog, opened.catalog, allowed, pathKeys, clock, dispatchers.io,
            workQueue,
        )
        val library = Library(opened.catalog, opened.catalog.changes, opened.catalog, workQueue.lockState, dispatchers.library)
        val welcome = Welcome(tracking, opened.catalog, opened.catalog, workQueue)

        // These three read the catalog. If one fails the stores are closed and nothing has been started in
        // [appScope]: the work queue starts last, and the library launches its collectors only after its own read.
        val (startOnWelcome, anyTracked) = try {
            tracking.loadAllowedPlaces()
            val onWelcome = !welcome.isCompleted()
            val tracked = opened.catalog.trackedFolders().isNotEmpty()
            library.start(appScope)
            opened.previews.followCatalog(opened.catalog.changes, appScope)
            onWelcome to tracked
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return failedToRead(e)
        } catch (e: LinkageError) {
            return failedToRead(e)
        }
        workQueue.start(appScope, library)
        // Every start with folders tracked checks them for changes; the lock is on as soon as this returns.
        if (anyTracked) workQueue.send(LockJob.StartupCheck)
        // The photo view and the left-out images read through the same guarded file port, metadata reader and decoder as
        // the scan.
        val reader = PictureReader(opened.catalog, files, scan.metadata, scan.decoder)
        val pictures = PhotoAccess(reader, files, appScope)
        val locale = Locale.getDefault()
        val marks = Marks(
            opened.catalog,
            PhotoPreviews(opened.catalog, files, scan.metadata, scan.previewMaker, opened.previews, pathKeys, appScope),
        )
        val review = Review(opened.catalog, library.snapshot, Grouping(locale), locale, reader, dispatchers.cpu)

        return RootOpenResult.Opened(
            UiParts(
                tracking = tracking,
                adding = KeptFolderAdding(tracking, saves),
                naming = keptFolderNaming(tracking, saves),
                stopping = KeptFolderStopping(tracking, saves),
                picker = platform.picker,
                pathKeys = pathKeys,
                welcome = KeptWelcomeActions(welcome, saves),
                lockState = workQueue.lockState,
                lockJobs = workQueue,
                outcomes = workQueue.outcomes,
                snapshot = library.snapshot,
                previews = opened.previews,
                dispatchers = dispatchers,
                clock = clock,
                startOnWelcome = startOnWelcome,
                pictures = pictures,
                facts = CatalogPhotoFacts(opened.catalog),
                sharing = Share(pictures, platform.clipboard),
                // Not a save she asked for: cut off as the window closes, the check at the next start finds the same.
                gone = GoneFile(opened.catalog, opened.catalog, files, Reachability(files, platform.drives), pathKeys),
                viewTarget = platform.viewTarget,
                prefs = prefs,
                review = review,
                marks = KeptImageMarks(marks, saves),
                albums = KeptAlbumChanges(Albums(opened.catalog, clock), saves),
            ),
        )
    }

    private fun failedToRead(cause: Throwable): RootOpenResult.Failed {
        close()
        return RootOpenResult.Failed(StartProblem.CatalogUnusable("could not read at start-up: $cause"))
    }

    /** Closes whatever is open, once; a second call does nothing. */
    override fun close() {
        parts?.close()
        parts = null
    }
}
