package dev.retza.mak.ui

import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.annotation.Single

private const val MINUTE_MILLIS = 60_000L

/** The current moment shared by the plan screens. It moves only while [followClock] runs or after [refresh]. */
@Single
class CurrentMoment(private val clock: Clock) {
    private val mutableMoment = MutableStateFlow(LocalDateTime.now(clock))
    val moment: StateFlow<LocalDateTime> = mutableMoment

    fun refresh() {
        mutableMoment.value = LocalDateTime.now(clock)
    }

    /** Refreshes the moment at once and then at every full minute, until cancelled. */
    suspend fun followClock() {
        while (true) {
            // Read before the refresh: a minute that starts in between must not be skipped.
            val untilNextMinute = MINUTE_MILLIS - Math.floorMod(clock.millis(), MINUTE_MILLIS)
            refresh()
            delay(untilNextMinute)
        }
    }
}
