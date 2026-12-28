package photopher.core.photo

/**
 * What an image's own data says, beyond its camera and size, that helps tell a photo from other images. Read from the
 * file's header and recorded details only, not from the decoded picture.
 */
data class RecordedSigns(
    /** Something only a camera or phone records when taking a picture: exposure, aperture, focal length, lens or position. */
    val hasCaptureDetails: Boolean = false,
    /** The image's own comment says it is a screenshot, as iPhones, Macs and some Android phones write it. */
    val markedAsScreenshot: Boolean = false,
    /**
     * Its header says it **may** have see-through parts. Many programs save every picture this way, solid photos
     * included, so only the decoded pixels tell whether it has any.
     */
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

/** What the classifier makes of an image from its [ImageFacts]. */
enum class Judgement {
    PHOTO,
    LEFT_OUT,

    /** An icon or a sticker if its pixels have see-through parts, and a photo if they are all solid or can't be decoded. */
    LEFT_OUT_IF_SEE_THROUGH,
}

/**
 * Decides whether an image is a photo or is left out of My photos, in this order:
 *
 * 1. an image with camera details recorded in it is always a photo;
 * 2. otherwise it is left out only on a **clear sign** that it is a screenshot, an icon or an interface graphic;
 * 3. in doubt it is a photo. Leaving out a real photo is the worse mistake, so photos from messaging apps, scans and
 *    edited pictures, which carry no camera details, must not meet one of the signs just by being what they are.
 *
 * Best effort: a screenshot with no clear sign is shown as a photo. Pure: when only see-through pixels would settle it,
 * it says so ([Judgement.LEFT_OUT_IF_SEE_THROUGH]) and the caller looks, so that few pictures are decoded to be judged.
 */
object Classifier {
    /** The judgement on the image with these [facts]. */
    fun classify(facts: ImageFacts): Judgement = when {
        facts.camera != Camera.NOT_RECORDED || facts.signs.hasCaptureDetails -> Judgement.PHOTO
        isScreenshot(facts) || isTiny(facts) || isDrawnIcon(facts) -> Judgement.LEFT_OUT
        facts.signs.hasTransparency && (isIconSized(facts) || isStickerShaped(facts)) -> Judgement.LEFT_OUT_IF_SEE_THROUGH
        else -> Judgement.PHOTO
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

    /** Icon-sized and with few colours, as icons are drawn. Larger pictures with few colours may be scans. */
    private fun isDrawnIcon(facts: ImageFacts): Boolean = isIconSized(facts) && facts.signs.hasFewColours

    /** Not over 256 pixels: larger app icons get through, as programs save photos of those sizes with a transparency channel. */
    private fun isIconSized(facts: ImageFacts): Boolean {
        val size = facts.pixelSize ?: return false
        return maxOf(size.width, size.height) <= ICON_SIDE_PX
    }

    /** As messaging apps' stickers are: a square WebP, which is not how photos are saved. */
    private fun isStickerShaped(facts: ImageFacts): Boolean {
        val size = facts.pixelSize ?: return false
        return facts.format == ImageFormat.WEBP && size.width == size.height && size.width <= STICKER_SIDE_PX
    }

    private val SCREENSHOT_NAME = Regex("^screen ?shot(?!\\p{L})", RegexOption.IGNORE_CASE)

    /** The largest common size of small icons. The smallest thumbnails programs make of photos are larger. */
    private const val TINY_SIDE_PX = 64

    /** The largest icon size Windows draws. */
    private const val ICON_SIDE_PX = 256

    /** The size of messaging apps' stickers. */
    private const val STICKER_SIDE_PX = 512
}
