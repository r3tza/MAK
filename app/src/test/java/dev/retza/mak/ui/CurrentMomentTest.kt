package dev.retza.mak.ui

import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CurrentMomentTest {
    private val start = LocalDateTime.of(2026, 9, 21, 8, 0, 30)

    @Test
    fun followingTheClockChangesTheMomentAtFullMinutesOnly() = runTest {
        val currentMoment = CurrentMoment(VirtualClock(start, testScheduler))
        backgroundScope.launch { currentMoment.followClock() }

        advanceTimeBy(29_999)
        runCurrent()
        assertEquals(start, currentMoment.moment.value)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 9, 21, 8, 1), currentMoment.moment.value)

        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 9, 21, 8, 2), currentMoment.moment.value)
    }

    @Test
    fun followingTheClockReplacesAnOldMomentAtOnce() = runTest {
        val currentMoment = CurrentMoment(VirtualClock(start, testScheduler))
        advanceTimeBy(86_400_000)

        backgroundScope.launch { currentMoment.followClock() }
        runCurrent()

        assertEquals(start.plusDays(1), currentMoment.moment.value)
    }

    private class VirtualClock(
        private val start: LocalDateTime,
        private val scheduler: TestCoroutineScheduler
    ) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = start.toInstant(ZoneOffset.UTC).plusMillis(scheduler.currentTime)
    }
}
