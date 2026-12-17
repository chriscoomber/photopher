package photopher.services.photo

import kotlinx.coroutines.test.runTest
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CatalogPhotoFactsTest {
    private val catalog = FakePhotoCatalog()

    @Test
    fun `the facts are the date, camera, file name and folder the catalog recorded`() = runTest {
        val taken = LocalDateTime.of(2019, 12, 25, 10, 41)
        catalog.add(4, "IMG_1234.JPG", taken, Camera("Canon", "Canon EOS 450D"), folder = "C:\\Users\\Mum\\Pictures\\Christmas 2019")
        assertEquals(
            PhotoFacts(taken, Camera("Canon", "Canon EOS 450D"), "IMG_1234.JPG", "C:\\Users\\Mum\\Pictures\\Christmas 2019"),
            CatalogPhotoFacts(catalog).facts(PhotoId(4)),
        )
    }

    @Test
    fun `a photo the catalog no longer has has no facts`() = runTest {
        assertNull(CatalogPhotoFacts(catalog).facts(PhotoId(4)))
    }
}
