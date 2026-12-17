package photopher.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import photopher.core.ports.TargetSize
import java.awt.Dimension
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowSizingTest {
    @Test
    fun `opens at 1280 by 800 on a screen with room`() {
        assertEquals(DpSize(1280.dp, 800.dp), WindowSizing.opening(DpSize(1920.dp, 1040.dp)))
    }

    @Test
    fun `opens at the usable height when the screen is not tall enough`() {
        assertEquals(DpSize(1280.dp, 728.dp), WindowSizing.opening(DpSize(1920.dp, 728.dp)))
    }

    @Test
    fun `opens at the usable width when the screen is not wide enough`() {
        assertEquals(DpSize(1100.dp, 800.dp), WindowSizing.opening(DpSize(1100.dp, 1000.dp)))
    }

    @Test
    fun `the smallest window is the smallest content plus the frame`() {
        assertEquals(Dimension(1040, 679), WindowSizing.minimum(16, 39, Dimension(1920, 1040)))
    }

    @Test
    fun `the smallest window never exceeds the usable area`() {
        assertEquals(Dimension(1000, 600), WindowSizing.minimum(16, 39, Dimension(1000, 600)))
        assertEquals(Dimension(1040, 600), WindowSizing.minimum(16, 39, Dimension(1500, 600)))
    }

    @Test
    fun `pictures for the photo view are decoded to fit the screen in real pixels`() {
        assertEquals(TargetSize.FitWithin(2880, 1620), WindowSizing.pictureTarget(listOf(ScreenSize(1920, 1080, 1.5))))
    }

    @Test
    fun `with several screens pictures are decoded for the largest`() {
        val screens = listOf(ScreenSize(1920, 1080, 1.0), ScreenSize(1280, 720, 2.0))
        assertEquals(TargetSize.FitWithin(2560, 1440), WindowSizing.pictureTarget(screens))
    }

    @Test
    fun `with no screen known pictures are decoded for an ordinary full HD screen`() {
        assertEquals(TargetSize.FitWithin(1920, 1080), WindowSizing.pictureTarget(emptyList()))
    }
}

