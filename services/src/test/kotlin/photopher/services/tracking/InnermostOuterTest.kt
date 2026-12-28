package photopher.services.tracking

import photopher.core.place.DriveIdentity
import photopher.core.place.UpperCaseUtf16PathKeys
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

class InnermostOuterTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("outer-test")
    private val drive = DriveIdentity("d")

    private fun at(vararg parts: String, on: DriveIdentity = drive): OuterCandidate {
        val path = parts.fold(base) { p, part -> p.resolve(part) }
        return OuterCandidate(on, UpperCaseUtf16PathKeys.keyOf(path.toString()), path)
    }

    @Test
    fun `the innermost of several surrounding folders is chosen`() {
        val outer = at("Photos")
        val middle = at("Photos", "Pictures")
        assertSame(middle, InnermostOuter.of(at("Photos", "Pictures", "Holidays"), listOf(outer, middle)))
    }

    @Test
    fun `the folder itself is not around itself`() {
        assertNull(InnermostOuter.of(at("Photos"), listOf(at("PHOTOS"))))
    }

    @Test
    fun `a folder whose name only starts the same is not around it`() {
        assertNull(InnermostOuter.of(at("PicsOld"), listOf(at("Pics"))))
    }

    @Test
    fun `a folder on another drive is not around it`() {
        assertNull(InnermostOuter.of(at("Photos", "Holidays"), listOf(at("Photos", on = DriveIdentity("other")))))
    }
}
