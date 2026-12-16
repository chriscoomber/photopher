package photopher.tools.perfdata.plan

import photopher.core.photo.Camera
import photopher.core.photo.Orientation
import photopher.core.photo.PixelSize
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.random.Random

/** What a file is for the harness. */
enum class FileKind { PHOTO, NON_PHOTO, DAMAGED }

/** What picture the file holds. */
enum class PictureKind { JPEG_PHOTO, HEIC_PHOTO, ICON_PNG, SCREENSHOT_PNG, GRAPHIC_PNG, DAMAGED_JPEG }

/** A position in degrees. */
data class Gps(val latitude: Double, val longitude: Double)

/** The details a photo records. */
data class PlannedDetails(val takenAt: LocalDateTime?, val camera: Camera, val orientation: Orientation, val gps: Gps?)

/** One file of the generated library, fully decided. */
data class PlannedFile(
    val index: Int,
    /** From the library folder, '/' separated. */
    val relativePath: String,
    /** Folders (from the library folder, '/' separated) on this file's path that must be hidden. */
    val hiddenFolders: List<String>,
    val kind: FileKind,
    val picture: PictureKind,
    val details: PlannedDetails,
    /** Whole seconds, as epoch milliseconds. */
    val modifiedAtMillis: Long,
    val pictureSeed: Long,
    /** HEIC only: pad the camera text with spaces instead of NULs, so a changed file has new bytes and the same read-back text. */
    val spacePadded: Boolean = false,
)

/**
 * The whole generated library as a pure function: every file depends only on (generator version, seed,
 * index), never on the file count or the order of generation. Pure.
 */
class LibraryPlan(val seed: Long, val photoSize: PixelSize = PixelSize(4000, 3000)) {
    /** The plan of file [index]. */
    fun file(index: Int): PlannedFile {
        fun random(aspect: Aspect): Random = Mixing.random(GENERATOR_VERSION, seed, index.toLong(), aspect)
        val u = random(Aspect.KIND).nextDouble()
        val n6 = index.toString().padStart(6, '0')
        val n7 = index.toString().padStart(7, '0')
        val none = PlannedDetails(null, Camera.NOT_RECORDED, Orientation.NORMAL, null)
        val pictureSeed = Mixing.mix(GENERATOR_VERSION, seed, index.toLong(), Aspect.PICTURE.code)

        fun nonPhoto(picture: PictureKind, path: String, kind: FileKind = FileKind.NON_PHOTO): PlannedFile =
            PlannedFile(index, path, emptyList(), kind, picture, none, nonPhotoModified(random(Aspect.MODIFIED)), pictureSeed)

        return when {
            u < 0.001 -> nonPhoto(PictureKind.DAMAGED_JPEG, "Downloads/broken-$index.jpg", FileKind.DAMAGED)
            u < 0.051 -> {
                val sub = random(Aspect.SUB_KIND).nextDouble()
                when {
                    sub < 0.4 -> nonPhoto(PictureKind.ICON_PNG, "Downloads/icons/icon-$index.png")
                    sub < 0.8 -> nonPhoto(PictureKind.SCREENSHOT_PNG, "Pictures/Screenshots/Screenshot $index.png")
                    else -> nonPhoto(PictureKind.GRAPHIC_PNG, "Downloads/graphic-$index.png")
                }
            }
            u < 0.131 -> photo(index, n6, n7, heic = true, pictureSeed)
            else -> photo(index, n6, n7, heic = false, pictureSeed)
        }
    }

    private fun photo(index: Int, n6: String, n7: String, heic: Boolean, pictureSeed: Long): PlannedFile {
        fun random(aspect: Aspect): Random = Mixing.random(GENERATOR_VERSION, seed, index.toLong(), aspect)
        val placement = random(Aspect.PLACEMENT).nextDouble()
        val undated = random(Aspect.UNDATED).nextDouble() < UNDATED_PROBABILITY
        val inEvent = !heic && placement >= 0.215
        val event = index / EVENT_SIZE
        val takenAt: LocalDateTime? = when {
            undated -> null
            inEvent -> eventDay(event).atTime(9, 0).plusSeconds(random(Aspect.EVENT_OFFSET).nextLong(0, EIGHT_HOURS))
            else -> LocalDateTime.of(2006, 1, 1, 0, 0, 0).plusSeconds(random(Aspect.DATE).nextLong(0, TWENTY_YEARS_SECONDS))
        }
        val camera = CAMERAS[random(Aspect.CAMERA).nextInt(CAMERAS.size)]
        val orientation = if (heic) Orientation.NORMAL else drawOrientation(random(Aspect.ORIENTATION))
        val gps = if (heic) null else random(Aspect.GPS).let { r ->
            if (r.nextDouble() < 0.6) Gps(round6(r.nextDouble(-60.0, 70.0)), round6(r.nextDouble(-180.0, 180.0))) else null
        }
        val year = takenAt?.year?.toString() ?: "Unsorted"
        val hidden = mutableListOf<String>()
        val path = when {
            heic -> "iPhone/DCIM/${100 + (index / 1000) % 5}APPLE/IMG_$n6.HEIC"
            placement < 0.10 -> "Camera roll/IMG_$n6.jpg"
            placement < 0.18 -> "Phone backup/DCIM/Camera/IMG_$n6.jpg"
            placement < 0.21 -> "Old disk/Backup/Pictures/$year/DSC$n6.JPG"
            placement < 0.215 -> "Photos/$year/.thumbnails/$n6.jpg".also { hidden += "Photos/$year/.thumbnails" }
            else -> {
                val day = eventDay(event)
                val word = EVENT_WORDS[Mixing.random(GENERATOR_VERSION, seed, event.toLong(), Aspect.EVENT_WORD).nextInt(EVENT_WORDS.size)]
                val name = if (random(Aspect.NAME).nextDouble() < 0.6) "IMG_$n6.jpg" else "P$n7.jpeg"
                "Photos/${day.year}/$day $word/$name"
            }
        }
        val modified = if (takenAt != null) takenAt.toEpochSecond(ZoneOffset.UTC) + random(Aspect.MODIFIED).nextLong(0, 3601)
        else UNDATED_MODIFIED_BASE + random(Aspect.MODIFIED).nextLong(0, 3650) * DAY_SECONDS
        return PlannedFile(
            index, path, hidden, FileKind.PHOTO, if (heic) PictureKind.HEIC_PHOTO else PictureKind.JPEG_PHOTO,
            PlannedDetails(takenAt, camera, orientation, gps), modified * 1000, pictureSeed,
        )
    }

    /** The day of event [event]: uniform over the twenty years, the same for every photo of the event. */
    private fun eventDay(event: Int): LocalDate =
        LocalDate.of(2006, 1, 1).plusDays(Mixing.random(GENERATOR_VERSION, seed, event.toLong(), Aspect.EVENT_DATE).nextLong(0, TWENTY_YEARS_DAYS))

    private fun nonPhotoModified(random: Random): Long =
        (NON_PHOTO_MODIFIED_BASE + random.nextLong(0, 1825) * DAY_SECONDS) * 1000

    private fun drawOrientation(random: Random): Orientation {
        val u = random.nextDouble()
        val code = when {
            u < 0.70 -> 1
            u < 0.85 -> 6
            u < 0.92 -> 8
            u < 0.96 -> 3
            u < 0.97 -> 2
            u < 0.98 -> 4
            u < 0.99 -> 5
            else -> 7
        }
        return Orientation.fromExifCode(code)
    }

    private fun round6(value: Double): Double = Math.round(value * 1_000_000.0) / 1_000_000.0

    companion object {
        /** Changes whenever any plan, texture or maker changes, so a library made by older rules is made again. */
        const val GENERATOR_VERSION: Int = 1

        private const val UNDATED_PROBABILITY = 0.0105
        private const val EVENT_SIZE = 40
        private const val EIGHT_HOURS = 8L * 3600
        private const val DAY_SECONDS = 86_400L
        private const val TWENTY_YEARS_DAYS = 7305L
        private const val TWENTY_YEARS_SECONDS = 7305L * DAY_SECONDS
        private val UNDATED_MODIFIED_BASE = LocalDateTime.of(2015, 1, 1, 0, 0).toEpochSecond(ZoneOffset.UTC)
        private val NON_PHOTO_MODIFIED_BASE = LocalDateTime.of(2020, 1, 1, 0, 0).toEpochSecond(ZoneOffset.UTC)
        private val EVENT_WORDS = listOf("Birthday", "Holiday", "Garden", "Wedding", "Beach", "School play", "Christmas", "Walk", "Visit", "Party", "Trip", "Picnic")

        /** The 15 camera pairs, in the order the plan indexes them. */
        val CAMERAS: List<Camera> = listOf(
            "Canon" to "Canon EOS 80D", "Canon" to "Canon PowerShot G7 X", "NIKON CORPORATION" to "NIKON D750",
            "NIKON" to "COOLPIX P1000", "SONY" to "ILCE-7M3", "SONY" to "DSC-RX100M5", "FUJIFILM" to "X-T3",
            "OLYMPUS CORPORATION" to "E-M10MarkIII", "Panasonic" to "DMC-TZ70", "Apple" to "iPhone 12",
            "Apple" to "iPhone 8", "samsung" to "SM-G991B", "Google" to "Pixel 6", "HUAWEI" to "ELE-L29", "Xiaomi" to "M2101K6G",
        ).map { (make, model) -> Camera(make, model) }
    }
}
