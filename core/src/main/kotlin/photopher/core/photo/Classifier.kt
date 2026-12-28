package photopher.core.photo

/**
 * What an image's own data says, beyond its camera and size, that helps tell a photo from other images. Read from the
 * file's header and recorded details only, never from the decoded picture.
 */
data class RecordedSigns(
    /** Something only a camera or phone records when taking a picture: exposure, aperture, focal length, lens or position. */
    val hasCaptureDetails: Boolean = false,
    /** The image's own comment says it is a screenshot, as iPhones, Macs and some Android phones write it. */
    val markedAsScreenshot: Boolean = false,
    /** Its header says it can have see-through parts. */
    val hasTransparency: Boolean = false,
    /** Its header says it is drawn from a small palette of colours (at most 256). */
    val hasFewColours: Boolean = false,
) {
    companion object {
        /** Nothing recorded and nothing special about the header. */
        val NONE = RecordedSigns()
    }
}

/** What the classifier judges an image by. [pixelSize] is null when the header gives no size. */
data class ImageFacts(
    val fileName: String,
    val format: ImageFormat,
    val camera: Camera,
    val pixelSize: PixelSize?,
    val signs: RecordedSigns,
)

/**
 * Decides whether an image is a photo or is left out of My photos, in this order:
 *
 * 1. an image with camera details recorded in it is always a photo;
 * 2. otherwise it is left out only on a **clear sign** that it is a screenshot, an icon or an interface graphic;
 * 3. in doubt it is a photo. Leaving out a real photo is the worse mistake, so photos from messaging apps, scans and
 *    edited pictures, which carry no camera details, must never meet one of the signs by being what they are.
 *
 * Best effort: a screenshot with no clear sign is shown as a photo. Pure; gives [Verdict.PHOTO] or [Verdict.LEFT_OUT].
 */
object Classifier {
    /** The verdict on the image with these [facts]. */
    fun classify(facts: ImageFacts): Verdict = when {
        facts.camera != Camera.NOT_RECORDED || facts.signs.hasCaptureDetails -> Verdict.PHOTO
        isScreenshot(facts) || isTiny(facts) || isIcon(facts) -> Verdict.LEFT_OUT
        else -> Verdict.PHOTO
    }

    /**
     * Marked as one by whatever took it, or named as Windows, Android and older Macs name them in English. The word must
     * be the first one and end there, so "Screenshots wall.jpg" is no sign.
     */
    private fun isScreenshot(facts: ImageFacts): Boolean =
        facts.signs.markedAsScreenshot || SCREENSHOT_NAME.containsMatchIn(facts.fileName)

    /** Too small on its shorter side to be worth looking at as a photo: small icons, buttons, lines and bars. */
    private fun isTiny(facts: ImageFacts): Boolean {
        val size = facts.pixelSize ?: return false
        return minOf(size.width, size.height) <= TINY_SIDE_PX
    }

    /**
     * Icon-sized and drawn as icons are. The format alone is no sign, because small photos are saved as PNG too, and
     * larger pictures only count when square and see-through (app icons, stickers): editing programs save ordinary
     * photos with a transparency channel, and scans with few colours.
     */
    private fun isIcon(facts: ImageFacts): Boolean {
        val size = facts.pixelSize ?: return false
        val longest = maxOf(size.width, size.height)
        val signs = facts.signs
        return (longest <= ICON_SIDE_PX && (signs.hasTransparency || signs.hasFewColours)) ||
            (longest <= STICKER_SIDE_PX && size.width == size.height && signs.hasTransparency)
    }

    private val SCREENSHOT_NAME = Regex("^screen ?shot(?!\\p{L})", RegexOption.IGNORE_CASE)

    /** The largest common size of small icons. The smallest thumbnails programs make of photos are larger. */
    private const val TINY_SIDE_PX = 64

    /** The largest icon size Windows draws. */
    private const val ICON_SIDE_PX = 256

    /** The size of app store icons and of messaging apps' stickers. */
    private const val STICKER_SIDE_PX = 512
}
