package photopher.services.library

import kotlin.test.Test
import kotlin.test.assertEquals

class PublicationThrottleTest {
    private val throttle = PublicationThrottle()

    @Test
    fun `publishes now when no lock is on`() {
        val decision = throttle.onChange(nowMillis = 1_050, lastPublishedAtMillis = 1_000, locked = false, scheduled = false)

        assertEquals(PublishDecision.PublishNow, decision)
    }

    @Test
    fun `publishes now when no lock is on even with a publication waiting`() {
        val decision = throttle.onChange(nowMillis = 1_050, lastPublishedAtMillis = 1_000, locked = false, scheduled = true)

        assertEquals(PublishDecision.PublishNow, decision)
    }

    @Test
    fun `publishes now during a lock when three hundred milliseconds have passed`() {
        val decision = throttle.onChange(nowMillis = 1_500, lastPublishedAtMillis = 1_000, locked = true, scheduled = false)

        assertEquals(PublishDecision.PublishNow, decision)
    }

    @Test
    fun `publishes now during a lock at exactly three hundred milliseconds`() {
        val decision = throttle.onChange(nowMillis = 1_300, lastPublishedAtMillis = 1_000, locked = true, scheduled = false)

        assertEquals(PublishDecision.PublishNow, decision)
    }

    @Test
    fun `publishes now during a lock when three hundred milliseconds have passed even with a publication waiting`() {
        val decision = throttle.onChange(nowMillis = 1_400, lastPublishedAtMillis = 1_000, locked = true, scheduled = true)

        assertEquals(PublishDecision.PublishNow, decision)
    }

    @Test
    fun `schedules one publication at the last publication plus three hundred milliseconds otherwise`() {
        val decision = throttle.onChange(nowMillis = 1_100, lastPublishedAtMillis = 1_000, locked = true, scheduled = false)

        assertEquals(PublishDecision.ScheduleAt(1_300), decision)
    }

    @Test
    fun `schedules for the end of the interval just before it ends`() {
        val decision = throttle.onChange(nowMillis = 1_299, lastPublishedAtMillis = 1_000, locked = true, scheduled = false)

        assertEquals(PublishDecision.ScheduleAt(1_300), decision)
    }

    @Test
    fun `does not schedule a second publication while one is waiting`() {
        val decision = throttle.onChange(nowMillis = 1_200, lastPublishedAtMillis = 1_000, locked = true, scheduled = true)

        assertEquals(PublishDecision.NoAction, decision)
    }

    @Test
    fun `publishes now when the lock ends with a change pending`() {
        assertEquals(PublishDecision.PublishNow, throttle.onLockEnded(changedSincePublication = true))
    }

    @Test
    fun `does nothing when the lock ends with nothing pending`() {
        assertEquals(PublishDecision.NoAction, throttle.onLockEnded(changedSincePublication = false))
    }

    @Test
    fun `a different interval moves the scheduled time`() {
        val decision = PublicationThrottle(intervalMillis = 500)
            .onChange(nowMillis = 1_100, lastPublishedAtMillis = 1_000, locked = true, scheduled = false)

        assertEquals(PublishDecision.ScheduleAt(1_500), decision)
    }
}
