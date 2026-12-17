package photopher.ui.app

import kotlin.test.Test
import kotlin.test.assertEquals

class WindowScreenStateTest {
    @Test
    fun `starts on Welcome when told to`() {
        assertEquals(WindowScreen.Welcome, WindowScreenState(startOnWelcome = true).screen.value)
    }

    @Test
    fun `starts on My photos otherwise`() {
        assertEquals(WindowScreen.MyPhotos, WindowScreenState(startOnWelcome = false).screen.value)
    }

    @Test
    fun `leaving Welcome switches to My photos`() {
        val state = WindowScreenState(startOnWelcome = true)
        state.leaveWelcome()
        assertEquals(WindowScreen.MyPhotos, state.screen.value)
    }

    @Test
    fun `leaving Welcome again changes nothing`() {
        val state = WindowScreenState(startOnWelcome = true)
        state.leaveWelcome()
        state.leaveWelcome()
        assertEquals(WindowScreen.MyPhotos, state.screen.value)
    }

    @Test
    fun `leaving Welcome when already on My photos changes nothing`() {
        val state = WindowScreenState(startOnWelcome = false)
        state.leaveWelcome()
        assertEquals(WindowScreen.MyPhotos, state.screen.value)
    }
}
