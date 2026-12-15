package photopher.core.place

/** Which drive a file is on (an identity that survives the drive letter changing). */
@JvmInline
value class DriveIdentity(val value: String)

/** The comparison key of a path (see [PathKeyPolicy]). */
@JvmInline
value class PathKey(val value: String)

/** Drive identity plus the file's path key; stored beside previews. */
@JvmInline
value class LocationKey(val value: String)

/** Where an image file is: its drive, its folder's path as given by the OS, its file name. */
data class ImageLocation(val drive: DriveIdentity, val folderPath: String, val fileName: String)

/** The comparison key of a path. Pure. */
fun interface PathKeyPolicy {
    /** The key two paths share when the OS treats them as the same path. */
    fun keyOf(path: String): PathKey
}

/** Windows: each UTF-16 unit through [Character.toUpperCase]; no normalisation. */
object UpperCaseUtf16PathKeys : PathKeyPolicy {
    override fun keyOf(path: String): PathKey =
        PathKey(String(CharArray(path.length) { Character.toUpperCase(path[it]) }))
}

/** Case-sensitive platforms: the path unchanged. */
object UnchangedPathKeys : PathKeyPolicy {
    override fun keyOf(path: String): PathKey = PathKey(path)
}

/** "<drive identity>|<folder path key>/<file name key>". File names never contain '/'. */
fun PathKeyPolicy.locationKeyOf(location: ImageLocation): LocationKey =
    LocationKey("${location.drive.value}|${keyOf(location.folderPath).value}/${keyOf(location.fileName).value}")
