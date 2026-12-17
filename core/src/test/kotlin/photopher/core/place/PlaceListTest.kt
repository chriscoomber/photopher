package photopher.core.place

import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaceListTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("place-list-test")
    private val pictures: Path = base.resolve("Pictures")

    @Test
    fun `allows a file inside an allowed place`() {
        val places = PlaceList(listOf(pictures), UpperCaseUtf16PathKeys)
        assertTrue(places.allows(pictures.resolve("2020").resolve("a.jpg")))
    }

    @Test
    fun `allows the allowed place itself`() {
        val places = PlaceList(listOf(pictures), UpperCaseUtf16PathKeys)
        assertTrue(places.allows(pictures))
    }

    @Test
    fun `refuses a folder whose name only starts like an allowed place`() {
        val places = PlaceList(listOf(pictures), UpperCaseUtf16PathKeys)
        assertFalse(places.allows(base.resolve("Pictures2")))
        assertFalse(places.allows(base.resolve("Pictures-old").resolve("a.jpg")))
    }

    @Test
    fun `refuses a path outside every place`() {
        val places = PlaceList(listOf(pictures, base.resolve("Desktop")), UpperCaseUtf16PathKeys)
        assertFalse(places.allows(base.resolve("Documents").resolve("a.jpg")))
        assertFalse(places.allows(base))
    }

    @Test
    fun `compares with the path key policy, so capitals do not matter on Windows`() {
        val places = PlaceList(listOf(pictures), UpperCaseUtf16PathKeys)
        assertTrue(places.allows(base.resolve("PICTURES").resolve("A.JPG")))
        val caseSensitive = PlaceList(listOf(pictures), UnchangedPathKeys)
        assertFalse(caseSensitive.allows(base.resolve("PICTURES").resolve("A.JPG")))
    }

    @Test
    fun `an empty list refuses everything`() {
        val places = PlaceList(emptyList(), UpperCaseUtf16PathKeys)
        assertFalse(places.allows(pictures))
        assertFalse(places.allows(base))
    }

    @Test
    fun `a drive top allows everything on it`() {
        val top = base.root
        val places = PlaceList(listOf(top), UpperCaseUtf16PathKeys)
        assertTrue(places.allows(pictures.resolve("a.jpg")))
    }
}
