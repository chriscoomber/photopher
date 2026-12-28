package photopher.core.photo

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals

class ClassifierTest {
    /** An ordinary picture with nothing recorded in it, as a messaging app leaves a photo; tests change what they are about. */
    private val plain = ImageFacts(
        fileName = "IMG-20240102-WA0001.jpg",
        format = ImageFormat.JPEG,
        camera = Camera.NOT_RECORDED,
        pixelSize = PixelSize(1600, 1200),
        signs = RecordedSigns.NONE,
    )

    private fun png(width: Int, height: Int, signs: RecordedSigns = RecordedSigns.NONE, name: String = "picture.png") =
        plain.copy(fileName = name, format = ImageFormat.PNG, pixelSize = PixelSize(width, height), signs = signs)

    private val seeThrough = RecordedSigns(hasTransparency = true)
    private val fewColours = RecordedSigns(hasFewColours = true)

    /** Everything that says "not a photo" at once. */
    private fun everySign(format: ImageFormat) = ImageFacts(
        "Screenshot (1).png", format, Camera.NOT_RECORDED, PixelSize(16, 16),
        RecordedSigns(markedAsScreenshot = true, hasTransparency = true, hasFewColours = true),
    )

    // ---- Camera details first ----

    @ParameterizedTest
    @EnumSource(ImageFormat::class)
    fun `an image with a camera recorded is a photo, whatever its name, size and signs`(format: ImageFormat) {
        val facts = everySign(format)
        assertEquals(Verdict.LEFT_OUT, Classifier.classify(facts))
        assertEquals(Verdict.PHOTO, Classifier.classify(facts.copy(camera = Camera("Apple", "iPhone 12"))))
        assertEquals(Verdict.PHOTO, Classifier.classify(facts.copy(camera = Camera("Canon", null))))
        assertEquals(Verdict.PHOTO, Classifier.classify(facts.copy(camera = Camera(null, "EOS 450D"))))
    }

    @ParameterizedTest
    @EnumSource(ImageFormat::class)
    fun `an image with details only a camera records is a photo, even with no make or model`(format: ImageFormat) {
        val facts = everySign(format)
        assertEquals(Verdict.PHOTO, Classifier.classify(facts.copy(signs = facts.signs.copy(hasCaptureDetails = true))))
    }

    // ---- Clear signs ----

    @Test
    fun `an image that records that it is a screenshot is left out, whatever its name`() {
        val facts = png(1170, 2532, RecordedSigns(markedAsScreenshot = true), name = "IMG_0042.PNG")
        assertEquals(Verdict.LEFT_OUT, Classifier.classify(facts))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "Screenshot (12).png", "Screenshot 2024-03-02 101530.png", "Screenshot_20231201-123456.png", "Screenshot.png",
            "Screenshot_20231201-123456_Facebook.jpg", "Screen Shot 2019-08-01 at 10.15.30.png", "screenshot-3.webp", "SCREENSHOT1.PNG",
        ],
    )
    fun `an image named as computers and phones name screenshots is left out`(name: String) {
        assertEquals(Verdict.LEFT_OUT, Classifier.classify(plain.copy(fileName = name)))
    }

    @ParameterizedTest
    @ValueSource(strings = ["Screenshots wall.jpg", "My screenshot.png", "Screening.jpg", "Screen.png", "IMG_0042.PNG", "Bildschirmfoto 2024.png"])
    fun `a name that only resembles a screenshot's is no sign`(name: String) {
        assertEquals(Verdict.PHOTO, Classifier.classify(plain.copy(fileName = name)))
    }

    @ParameterizedTest
    @CsvSource("16,16", "64,64", "728,64", "1,900", "64,65")
    fun `an image at most 64 pixels on its shorter side is left out, in any format`(width: Int, height: Int) {
        for (format in ImageFormat.entries) {
            assertEquals(Verdict.LEFT_OUT, Classifier.classify(plain.copy(format = format, pixelSize = PixelSize(width, height))), "$format")
        }
    }

    @Test
    fun `a small image that is not tiny is a photo when nothing else marks it`() {
        assertEquals(Verdict.PHOTO, Classifier.classify(plain.copy(pixelSize = PixelSize(65, 65))))
        assertEquals(Verdict.PHOTO, Classifier.classify(plain.copy(pixelSize = PixelSize(160, 120))))
        assertEquals(Verdict.PHOTO, Classifier.classify(png(256, 256)))
    }

    @ParameterizedTest
    @CsvSource("128,128,LEFT_OUT", "256,256,LEFT_OUT", "256,100,LEFT_OUT", "257,200,PHOTO", "200,257,PHOTO")
    fun `an image of at most 256 pixels a side that is see-through or has few colours is left out`(width: Int, height: Int, expected: Verdict) {
        assertEquals(expected, Classifier.classify(png(width, height, seeThrough)))
        assertEquals(expected, Classifier.classify(png(width, height, fewColours)))
    }

    @ParameterizedTest
    @CsvSource("512,512,LEFT_OUT", "300,300,LEFT_OUT", "513,513,PHOTO", "512,511,PHOTO")
    fun `a see-through square of at most 512 pixels is left out, as app icons and stickers are`(side: Int, height: Int, expected: Verdict) {
        assertEquals(expected, Classifier.classify(png(side, height, seeThrough)))
        assertEquals(expected, Classifier.classify(png(side, height, seeThrough).copy(format = ImageFormat.WEBP)))
    }

    @Test
    fun `a square with few colours over 256 pixels is a photo, as it may be a scan`() {
        assertEquals(Verdict.PHOTO, Classifier.classify(png(512, 512, fewColours)))
    }

    // ---- In doubt ----

    @Test
    fun `an image with nothing recorded and no clear sign is a photo`() {
        assertEquals(Verdict.PHOTO, Classifier.classify(plain))
        assertEquals(Verdict.PHOTO, Classifier.classify(png(1920, 1080)))
        assertEquals(Verdict.PHOTO, Classifier.classify(png(2480, 3508, fewColours, name = "scan0001.png")))
        assertEquals(Verdict.PHOTO, Classifier.classify(png(1600, 1200, seeThrough, name = "holiday-edited.png")))
    }

    @Test
    fun `an image whose size is not known is not judged by its size`() {
        assertEquals(Verdict.PHOTO, Classifier.classify(plain.copy(pixelSize = null, signs = seeThrough)))
    }
}
