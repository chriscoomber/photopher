package photopher.media.metadata

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.photo.Classifier
import photopher.core.photo.ImageFacts
import photopher.core.photo.Judgement
import photopher.core.photo.Verdict
import photopher.core.ports.MetadataResult
import photopher.core.ports.SeeThroughLook
import photopher.media.Fixtures
import photopher.media.cpu
import photopher.media.decode.PixelSeeThroughCheck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The filter on whole files: what is read from each fixture, judged with the name it has (or another one), and the
 * picture looked at when that is not enough, as the scan does.
 */
class FilterFixturesTest {
    private fun classify(path: String, name: String = path.substringAfterLast('/')): Judgement {
        val read = assertIs<MetadataResult.Read>(runBlocking { ExifMetadataReader(cpu).read(Fixtures.bytes(path)) })
        return Classifier.classify(ImageFacts(name, read.format, read.details.camera, read.details.pixelSize, read.signs))
    }

    private fun judge(path: String, name: String = path.substringAfterLast('/')): Verdict = when (classify(path, name)) {
        Judgement.PHOTO -> Verdict.PHOTO
        Judgement.LEFT_OUT -> Verdict.LEFT_OUT
        Judgement.LEFT_OUT_IF_SEE_THROUGH ->
            if (runBlocking { PixelSeeThroughCheck(cpu).look(Fixtures.bytes(path)) } == SeeThroughLook.SEE_THROUGH) Verdict.LEFT_OUT else Verdict.PHOTO
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "filter/camera/small.jpg", "filter/camera/small.png", "filter/camera/small.webp", "filter/camera/aperture-only.jpg",
            "formats/pattern-lower.jpg", "formats/pattern-lower.heic",
        ],
    )
    fun `an image with camera details is a photo in every format, even tiny or named like a screenshot`(path: String) {
        assertEquals(Verdict.PHOTO, judge(path))
        assertEquals(Verdict.PHOTO, judge(path, name = "Screenshot (1).png"))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "favicon.png", "toolbar-icon.png", "button.webp", "divider.jpg", "icon-128.png", "icon-few-colours.png",
            "STK-20240102-WA0003.webp",
        ],
    )
    fun `typical icons and interface graphics are left out`(name: String) {
        assertEquals(Verdict.LEFT_OUT, judge("filter/clear/$name"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["IMG_0042.PNG", "plan of the garden.png", "Screenshot (12).png", "Screenshot_20240102-101530.jpg"])
    fun `clearly marked screenshots are left out`(name: String) {
        assertEquals(Verdict.LEFT_OUT, judge("filter/clear/$name"))
    }

    /**
     * Pinned so a change of the rules shows what else it changes. The unmarked screenshots, the logo, the banner and the
     * 512 pixel icon are known mistakes, and so is the small round portrait: a photo cut out, just as an icon is.
     */
    @ParameterizedTest
    @CsvSource(
        "IMG-20240102-WA0001.jpg,PHOTO", "signal-2024-01-02-101530.jpeg,PHOTO", "scan0001.jpg,PHOTO", "scan0002.png,PHOTO",
        "holiday-edited.png,PHOTO", "holiday-cropped.jpg,PHOTO",
        "holiday-small.png,PHOTO", "holiday-thumbnail.png,PHOTO", "holiday-square.png,PHOTO", "cut-out.png,PHOTO",
        "IMG_0043.PNG,PHOTO", "Bildschirmfoto 2024-01-02 101530.png,PHOTO",
        "logo.png,PHOTO", "banner.jpg,PHOTO", "icon-512.png,PHOTO", "round-portrait.png,LEFT_OUT",
    )
    fun `images in doubt are shown as photos, but for icon-sized ones with see-through parts`(name: String, expected: Verdict) {
        assertEquals(expected, judge("filter/doubt/$name"))
    }

    @Test
    fun `only small images and stickers that may be see-through need a look at the picture`() {
        val looked = Fixtures.names("filter").filter { classify(it) == Judgement.LEFT_OUT_IF_SEE_THROUGH }.map { it.substringAfterLast('/') }
        assertEquals(
            setOf("icon-128.png", "STK-20240102-WA0003.webp", "holiday-small.png", "holiday-thumbnail.png", "round-portrait.png"),
            looked.toSet(),
        )
    }
}
