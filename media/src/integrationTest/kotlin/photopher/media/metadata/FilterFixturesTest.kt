package photopher.media.metadata

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.photo.Classifier
import photopher.core.photo.ImageFacts
import photopher.core.photo.Verdict
import photopher.core.ports.MetadataResult
import photopher.media.Fixtures
import photopher.media.cpu
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The filter on whole files: what is read from each fixture, judged with the name it has (or another one). */
class FilterFixturesTest {
    private fun judge(path: String, name: String = path.substringAfterLast('/')): Verdict {
        val read = assertIs<MetadataResult.Read>(runBlocking { ExifMetadataReader(cpu).read(Fixtures.bytes(path)) })
        return Classifier.classify(ImageFacts(name, read.format, read.details.camera, read.details.pixelSize, read.signs))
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
            "icon-512.png", "STK-20240102-WA0003.webp",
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

    /** Pinned so a change of the rules shows what else it changes. The last four rows are known mistakes. */
    @ParameterizedTest
    @CsvSource(
        "IMG-20240102-WA0001.jpg,PHOTO", "signal-2024-01-02-101530.jpeg,PHOTO", "scan0001.jpg,PHOTO", "scan0002.png,PHOTO",
        "holiday-edited.png,PHOTO", "holiday-cropped.jpg,PHOTO",
        "IMG_0043.PNG,PHOTO", "Bildschirmfoto 2024-01-02 101530.png,PHOTO",
        "logo.png,PHOTO", "banner.jpg,PHOTO", "round-portrait.png,LEFT_OUT", "cut-out.png,LEFT_OUT",
    )
    fun `images in doubt are shown as photos, but for small see-through ones`(name: String, expected: Verdict) {
        assertEquals(expected, judge("filter/doubt/$name"))
    }
}
