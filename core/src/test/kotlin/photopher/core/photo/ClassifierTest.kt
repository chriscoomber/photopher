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
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(facts))
        assertEquals(Judgement.PHOTO, Classifier.classify(facts.copy(camera = Camera("Apple", "iPhone 12"))))
        assertEquals(Judgement.PHOTO, Classifier.classify(facts.copy(camera = Camera("Canon", null))))
        assertEquals(Judgement.PHOTO, Classifier.classify(facts.copy(camera = Camera(null, "EOS 450D"))))
    }

    @ParameterizedTest
    @EnumSource(ImageFormat::class)
    fun `an image with details only a camera records is a photo, even with no make or model`(format: ImageFormat) {
        val facts = everySign(format)
        assertEquals(Judgement.PHOTO, Classifier.classify(facts.copy(signs = facts.signs.copy(hasCaptureDetails = true))))
    }

    // ---- Clear signs ----

    @Test
    fun `an image that records that it is a screenshot is left out, whatever its name`() {
        val facts = png(1170, 2532, RecordedSigns(markedAsScreenshot = true), name = "IMG_0042.PNG")
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(facts))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "Screenshot (12).png", "Screenshot 2024-03-02 101530.png", "Screenshot_20231201-123456.png", "Screenshot.png",
            "Screenshot_20231201-123456_Facebook.jpg", "Screen Shot 2019-08-01 at 10.15.30.png", "screenshot-3.webp", "SCREENSHOT1.PNG",
        ],
    )
    fun `an image named as computers and phones name screenshots is left out`(name: String) {
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(plain.copy(fileName = name)))
    }

    @ParameterizedTest
    @ValueSource(strings = ["Screenshots wall.jpg", "My screenshot.png", "Screening.jpg", "Screen.png", "IMG_0042.PNG", "Bildschirmfoto 2024.png"])
    fun `a name that only resembles a screenshot's is no sign`(name: String) {
        assertEquals(Judgement.PHOTO, Classifier.classify(plain.copy(fileName = name)))
    }

    @ParameterizedTest
    @CsvSource("16,16", "64,64", "728,64", "1,900", "64,65")
    fun `an image at most 64 pixels on its shorter side is left out, in any format`(width: Int, height: Int) {
        for (format in ImageFormat.entries) {
            assertEquals(Judgement.LEFT_OUT, Classifier.classify(plain.copy(format = format, pixelSize = PixelSize(width, height))), "$format")
        }
    }

    @Test
    fun `a small image that is not tiny is a photo when nothing else marks it`() {
        assertEquals(Judgement.PHOTO, Classifier.classify(plain.copy(pixelSize = PixelSize(65, 65))))
        assertEquals(Judgement.PHOTO, Classifier.classify(plain.copy(pixelSize = PixelSize(160, 120))))
        assertEquals(Judgement.PHOTO, Classifier.classify(png(256, 256)))
    }

    @ParameterizedTest
    @CsvSource("128,128,true", "256,256,true", "256,100,true", "257,200,false", "200,257,false", "257,257,false", "400,400,false", "512,512,false")
    fun `a PNG that may be see-through is worth a look only up to 256 pixels a side, and one with few colours is left out there`(
        width: Int, height: Int, iconSized: Boolean,
    ) {
        assertEquals(if (iconSized) Judgement.LEFT_OUT_IF_SEE_THROUGH else Judgement.PHOTO, Classifier.classify(png(width, height, seeThrough)))
        assertEquals(if (iconSized) Judgement.LEFT_OUT else Judgement.PHOTO, Classifier.classify(png(width, height, fewColours)))
    }

    @ParameterizedTest
    @CsvSource(
        "256,256,true", "256,100,true", "257,257,true", "512,512,true", "513,513,false", "512,511,false", "511,512,false", "257,200,false",
    )
    fun `a WebP that may be see-through is worth a look up to 256 pixels a side, and up to 512 when square, as stickers are`(
        width: Int, height: Int, worthALook: Boolean,
    ) {
        val webp = png(width, height, seeThrough, name = "STK-20240102-WA0003.webp").copy(format = ImageFormat.WEBP)
        assertEquals(if (worthALook) Judgement.LEFT_OUT_IF_SEE_THROUGH else Judgement.PHOTO, Classifier.classify(webp))
        assertEquals(Judgement.PHOTO, Classifier.classify(webp.copy(signs = RecordedSigns.NONE)), "never see-through")
    }

    @Test
    fun `an image that may be see-through needs no look when anything else settles it`() {
        val icon = png(128, 128, seeThrough)
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(icon.copy(pixelSize = PixelSize(128, 64))), "tiny")
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(icon.copy(signs = seeThrough.copy(hasFewColours = true))), "few colours")
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(icon.copy(signs = seeThrough.copy(markedAsScreenshot = true))), "marked")
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(icon.copy(fileName = "Screenshot (3).png")), "named")
        assertEquals(Judgement.PHOTO, Classifier.classify(icon.copy(camera = Camera("Apple", null))), "a camera")
        assertEquals(Judgement.PHOTO, Classifier.classify(icon.copy(signs = seeThrough.copy(hasCaptureDetails = true))), "an exposure")
    }

    @Test
    fun `a PNG over 256 pixels is still left out when marked or named as a screenshot`() {
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(png(400, 400, seeThrough.copy(markedAsScreenshot = true))))
        assertEquals(Judgement.LEFT_OUT, Classifier.classify(png(400, 400, seeThrough, name = "Screenshot (3).png")))
    }

    @Test
    fun `a square with few colours over 256 pixels is a photo, as it may be a scan`() {
        assertEquals(Judgement.PHOTO, Classifier.classify(png(512, 512, fewColours)))
    }

    // ---- In doubt ----

    @Test
    fun `an image with nothing recorded and no clear sign is a photo`() {
        assertEquals(Judgement.PHOTO, Classifier.classify(plain))
        assertEquals(Judgement.PHOTO, Classifier.classify(png(1920, 1080)))
        assertEquals(Judgement.PHOTO, Classifier.classify(png(2480, 3508, fewColours, name = "scan0001.png")))
        assertEquals(Judgement.PHOTO, Classifier.classify(png(1600, 1200, seeThrough, name = "holiday-edited.png")))
    }

    @Test
    fun `an image whose size is not known is not judged by its size`() {
        assertEquals(Judgement.PHOTO, Classifier.classify(plain.copy(pixelSize = null, signs = seeThrough)))
    }
}
