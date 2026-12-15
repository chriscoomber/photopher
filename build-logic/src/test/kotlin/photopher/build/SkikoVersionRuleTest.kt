package photopher.build

import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class SkikoVersionRuleTest {
    private val pinned = "0.9.1"

    private fun request(requestedBy: String, requested: String, selected: String = requested) =
        SkikoRequest(requestedBy, "org.jetbrains.skiko:skiko-awt", requested, selected)

    @Test
    fun `passes when every Skiko request is the pinned version`() {
        val requests = listOf(request("project :media", pinned), request("compose-desktop:1.0", pinned))
        assertEquals(emptyList(), SkikoVersionRule.violations(requests, pinned))
    }

    @Test
    fun `fails when a library asks for another Skiko version`() {
        val lines = SkikoVersionRule.violations(listOf(request("project :media", pinned), request("compose-desktop:1.0", "0.9.2", pinned)), pinned)
        assertEquals(1, lines.size)
        assertContains(lines.single(), "compose-desktop:1.0")
        assertContains(lines.single(), "0.9.2")
    }

    @Test
    fun `fails when another Skiko version is selected`() {
        val lines = SkikoVersionRule.violations(listOf(request("project :media", pinned, "0.9.3")), pinned)
        assertEquals(1, lines.size)
        assertContains(lines.single(), "selected 0.9.3")
    }

    @Test
    fun `fails when no Skiko module is on the classpath`() {
        assertContains(SkikoVersionRule.violations(emptyList(), pinned).single(), "No Skiko module")
    }
}
