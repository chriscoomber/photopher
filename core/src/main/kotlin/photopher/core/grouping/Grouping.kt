package photopher.core.grouping

import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/** One part of the "where am I" path: the words on its button and the level it goes to. A chain is one part. */
data class PathPart(val name: String, val key: GroupKey)

/**
 * One group tile. [key] is the level the tile opens; [name] is what it is called (a chain's parts joined by
 * " › "); [photoCount] counts every photo in the group, sub-groups included; [collage] holds 1 to 4 photo IDs in
 * collage order; [place] is the full path on the computer of the folder it opens (null for a group that is no folder).
 */
data class GroupTile(
    val key: GroupKey,
    val name: String,
    val photoCount: Int,
    val collage: List<PhotoId>,
    val place: String?,
)

/**
 * A folder she chose, as the list of folders shows it. [photoCount] is how many photos it holds, sub-folders included, but
 * not those of another chosen folder that it doesn't reach (one inside a hidden folder of it): the same number as on its
 * tile, when it has one. [insideOf] is the name in Photopher of the nearest chosen folder around it, when its photos are
 * shown inside that one already; null when it is a top-level group of its own.
 */
data class ChosenFolder(val folder: TrackedFolder, val photoCount: Int, val insideOf: String?)

/**
 * A heading among a level's photos: it goes before the photo at index [at] and stands over those up to the next heading.
 * [month] is the month they were taken in; null for photos whose date is not known.
 */
data class MonthHeading(val at: Int, val month: YearMonth?)

/**
 * What one level of My photos shows: its group [tiles] in their order, then its [photos] in the fixed photo order.
 * [key] says which level it is, and so what its photos are: the group's own, or loose ones whose date, camera or
 * model is not known. [path] is the parts after "My photos" (empty at the top level); [place] is the full path on the
 * computer of the level's folder (null at a top level and for a group that is no folder). [headings], in order, say where
 * headings go among the photos: only the list of all photos has them, the first at its first photo. Every other level has
 * at most one heading over its photos, which its [key] tells.
 */
data class GroupLevel(
    val key: GroupKey,
    val tiles: List<GroupTile>,
    val photos: List<PhotoId>,
    val path: List<PathPart> = emptyList(),
    val place: String? = null,
    val headings: List<MonthHeading> = emptyList(),
)

/**
 * Turns a library snapshot into what each level of My photos shows, by folder, by date taken, by camera or as one list, and puts
 * the albums and their photos in order. Pure and free of I/O.
 *
 * The work that grows with the library is done once per snapshot and way of showing (the first call that needs it for
 * a new snapshot object) and kept for the last snapshot only; reading one level after that costs only as much as the
 * level itself. So call it on the CPU context. Thread-safe: concurrent calls for different snapshots each work out
 * their own.
 *
 * One instance per UI language, because names are put in that language's A to Z order and months have its names.
 *
 * @param locale the UI language
 */
class Grouping(private val locale: Locale) {
    private val nameOrder = NameOrder.forLocale(locale)
    private val last = AtomicReference<Indexes?>(null)

    /** The groups of one [snapshot], each way of showing worked out when it is first asked for. */
    private inner class Indexes(val snapshot: LibrarySnapshot) {
        private val photosInOrder by lazy { snapshot.photosInOrder() }

        /** Each photo's place in the one photo order, so a set of photos is put in it without sorting the library again. */
        val placeInOrder by lazy {
            HashMap<PhotoId, Int>(photosInOrder.size * 2).apply { photosInOrder.forEachIndexed { place, photo -> put(photo.summary.id, place) } }
        }
        val folders by lazy { FolderIndex(snapshot, photosInOrder, nameOrder) }
        val dates by lazy { DateIndex(photosInOrder) { it.getDisplayName(TextStyle.FULL_STANDALONE, locale) } }
        val cameras by lazy { CameraIndex(photosInOrder, nameOrder) }
        val allPhotos by lazy { AllPhotosIndex(photosInOrder) }
    }

    /**
     * The top level of [showBy]. By folder: one tile per top-level tracked folder that holds photos, a combined chain
     * as one tile. By date taken: one per year, newest first, then the photos with no date. By camera: one per make,
     * A to Z, then the photos with no make. As one list: every photo, with a heading for each month.
     */
    fun topLevel(snapshot: LibrarySnapshot, showBy: ShowBy): GroupLevel = when (showBy) {
        ShowBy.FOLDER -> indexesOf(snapshot).folders.topLevel()
        ShowBy.DATE_TAKEN -> indexesOf(snapshot).dates.topLevel()
        ShowBy.CAMERA -> indexesOf(snapshot).cameras.topLevel()
        ShowBy.ALL_PHOTOS -> indexesOf(snapshot).allPhotos.topLevel()
    }

    /**
     * The key of tracked folder [tracked]'s tile at the top level (for a combined chain, the chain's last folder),
     * or null when it has no top-level tile: it is reached by an outer tracked folder's walk, holds no photos, or
     * is not in [snapshot].
     */
    fun topLevelKeyOf(snapshot: LibrarySnapshot, tracked: TrackedFolderId): GroupKey? = indexesOf(snapshot).folders.topLevelKeyOf(tracked)

    /**
     * The level that [key] opens, or null when it is not a level in [snapshot]: no photo has that date or camera, or
     * its folder is gone, holds no photos at any depth, lies inside a combined chain, or is under no top-level tile. A
     * top level always exists.
     */
    fun level(snapshot: LibrarySnapshot, key: GroupKey): GroupLevel? = when (key) {
        is GroupKey.Top -> topLevel(snapshot, key.showBy)
        is GroupKey.Folder -> indexesOf(snapshot).folders.folderLevel(key.folder)
        is GroupKey.Year -> indexesOf(snapshot).dates.yearLevel(key)
        is GroupKey.Month -> indexesOf(snapshot).dates.monthLevel(key)
        is GroupKey.CameraMake -> indexesOf(snapshot).cameras.makeLevel(key)
        is GroupKey.CameraModel -> indexesOf(snapshot).cameras.modelLevel(key)
    }

    /**
     * The deepest key of [place] (path keys from the top down) that is still a level in [snapshot], or null when none
     * is, which means the top level.
     */
    fun nearestExisting(snapshot: LibrarySnapshot, place: List<GroupKey>): GroupKey? =
        place.asReversed().firstOrNull { level(snapshot, it) != null }

    /**
     * The level of [place]'s last key, or of its nearest existing key when that is gone; the top level of [showBy] for
     * an empty place. The keys of [place] belong to [showBy].
     */
    fun levelOrNearest(snapshot: LibrarySnapshot, showBy: ShowBy, place: List<GroupKey>): GroupLevel {
        for (key in place.asReversed()) level(snapshot, key)?.let { return it }
        return topLevel(snapshot, showBy)
    }

    /**
     * The photos a photo opened from the level of [key] steps through: the level's photos (its own, or its loose
     * ones), in the order shown, not those of its sub-groups. Empty when [key] is not a level.
     */
    fun photoSequence(snapshot: LibrarySnapshot, key: GroupKey): List<PhotoId> = level(snapshot, key)?.photos.orEmpty()

    /**
     * How many of [photos] each group holds, sub-groups included, as [GroupTile.photoCount] counts them all. It covers the
     * groups of every level and way of showing, so going to another level needs nothing worked out again. Groups that hold
     * none are left out, and so are photos that are not in [snapshot]. Its cost grows with [photos], not with the library.
     */
    fun countPerGroup(snapshot: LibrarySnapshot, photos: Set<PhotoId>): Map<GroupKey, Int> {
        val counts = HashMap<GroupKey, Int>()
        fun count(key: GroupKey, more: Int = 1) { counts.merge(key, more, Int::plus) }
        val perFolder = HashMap<FolderId, Int>()
        for (id in photos) {
            val photo = snapshot.photos[id] ?: continue
            perFolder.merge(photo.folder, 1, Int::plus)
            dateAndCameraGroupsOf(photo).forEach { count(it) }
        }
        for ((folder, own) in perFolder) {
            for (group in indexesOf(snapshot).folders.fromTopDownTo(folder)) count(GroupKey.Folder(group), own)
        }
        return counts
    }

    /**
     * Whether any of [photos] belongs to the group [key], sub-groups included, by the folders of [snapshot]. The photos need not be in it, so
     * this also answers for photos that have gone. A folder inside a combined chain holds photos though it is no [level]. False for a top level, which is no group.
     */
    fun holdsAny(snapshot: LibrarySnapshot, key: GroupKey, photos: Collection<PhotoSummary>): Boolean {
        if (key !is GroupKey.Folder) return photos.any { key in dateAndCameraGroupsOf(it) }
        val folders = indexesOf(snapshot).folders
        return photos.mapTo(HashSet()) { it.folder }.any { key.folder in folders.fromTopDownTo(it) }
    }

    /** The groups [photo] is in by date taken and by camera, from the top down. */
    private fun dateAndCameraGroupsOf(photo: PhotoSummary): List<GroupKey> = buildList {
        photo.takenAt?.let {
            add(GroupKey.Year(it.year))
            add(GroupKey.Month(it.year, it.month))
        }
        val (make, model) = photo.camera
        if (make != null) {
            add(GroupKey.CameraMake(make))
            if (model != null) add(GroupKey.CameraModel(make, model))
        }
    }

    /**
     * The real names of the folders from the top-level tracked folder down to [folder], both included: never the
     * tracked folder's name in Photopher, and every part of a combined chain on its own. This is how a photo's
     * folder is named in its details. Null when [folder] is under no top-level group.
     */
    fun folderNames(snapshot: LibrarySnapshot, folder: FolderId): List<String>? = indexesOf(snapshot).folders.realNamesDownTo(folder)

    /**
     * How the list of left-out images names [folder]: the friendly name of the tracked folder whose top-level group it
     * belongs to, then the real folder names below it. The folder needs no photos. Null when it is under no top-level
     * tracked folder.
     */
    fun folderHeading(snapshot: LibrarySnapshot, folder: FolderId): List<String>? = indexesOf(snapshot).folders.headingOf(folder)

    /** Every folder she chose, A to Z by its name in Photopher, also those with no photos. Names that compare equal are in the order of their exact text. */
    fun chosenFolders(snapshot: LibrarySnapshot): List<ChosenFolder> = indexesOf(snapshot).folders.chosenFolders()

    /** Every album, A to Z. Names that compare equal are in the order of their exact text. */
    fun albums(snapshot: LibrarySnapshot): List<Album> =
        snapshot.albums.values.sortedWith(compareBy(nameOrder, Album::name).thenBy(Album::name))

    /** The photos of album [id], in the same order as everywhere, or null when there is no such album. */
    fun albumPhotos(snapshot: LibrarySnapshot, id: AlbumId): List<PhotoId>? {
        val album = snapshot.albums[id] ?: return null
        val places = indexesOf(snapshot).placeInOrder
        // A photo with no place in the order has no folder row (a bug): left out here as it is everywhere.
        return album.photos.filter(places::containsKey).sortedBy(places::getValue)
    }

    private fun indexesOf(snapshot: LibrarySnapshot): Indexes {
        last.get()?.let { if (it.snapshot === snapshot) return it }
        // Snapshots are immutable, so two threads that both miss simply work out the same groups.
        return Indexes(snapshot).also { last.set(it) }
    }

    companion object {
        /** What joins folder names shown as one: "Scans › Family". */
        const val NAME_JOINER = " › "
    }
}
