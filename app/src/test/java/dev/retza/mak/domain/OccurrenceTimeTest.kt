package dev.retza.mak.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OccurrenceTimeTest {
    private val date = LocalDate.of(2026, 11, 11)
    private val midnight = date.plusDays(1).atStartOfDay()
    private val occurrence = occurrence(date)

    @Test
    fun phaseIncludesStartAndExcludesEnd() {
        assertEquals(OccurrencePhase.UPCOMING, occurrence.phaseAt(date.atTime(8, 59)))
        assertEquals(OccurrencePhase.CURRENT, occurrence.phaseAt(date.atTime(9, 0)))
        assertEquals(OccurrencePhase.CURRENT, occurrence.phaseAt(date.atTime(9, 59, 59)))
        assertEquals(OccurrencePhase.PAST, occurrence.phaseAt(date.atTime(10, 0)))
    }

    @Test
    fun occurrenceOnAnEarlierDateIsPastAtAnyHour() {
        assertEquals(OccurrencePhase.PAST, occurrence.phaseAt(date.plusDays(1).atTime(8, 0)))
        assertEquals(OccurrencePhase.PAST, occurrence.phaseAt(date.plusDays(1).atTime(9, 30)))
    }

    @Test
    fun occurrenceOnALaterDateIsUpcomingAtAnyHour() {
        assertEquals(OccurrencePhase.UPCOMING, occurrence.phaseAt(date.minusDays(1).atTime(9, 30)))
        assertEquals(OccurrencePhase.UPCOMING, occurrence.phaseAt(date.minusDays(1).atTime(11, 0)))
    }

    @Test
    fun cancelledOccurrenceIsNotCurrent() {
        val cancelled = occurrence.copy(
            occurrenceChange = OccurrenceChange(7, 1, date, OccurrenceChangeKind.CANCELLED)
        )
        assertFalse(cancelled.isOccurrenceCurrent(date.atTime(9, 30)))
    }

    @Test
    fun movedOccurrenceUsesItsEffectiveDate() {
        val moved = occurrence.copy(
            date = date.plusDays(1),
            originalDate = date,
            occurrenceChange = OccurrenceChange(8, 1, date, OccurrenceChangeKind.MODIFIED, targetDate = date.plusDays(1))
        )
        assertEquals(OccurrencePhase.UPCOMING, moved.phaseAt(date.atTime(9, 30)))
        assertEquals(OccurrencePhase.CURRENT, moved.phaseAt(date.plusDays(1).atTime(9, 30)))
    }

    @Test
    fun overlappingOccurrencesCanBothBeCurrent() {
        val second = occurrence(date).copy(
            classItem = occurrence(date).classItem.copy(id = 2, name = "Second"),
            startTime = LocalTime.of(9, 15),
            endTime = LocalTime.of(10, 15)
        )
        val moment = date.atTime(9, 30)
        assertTrue(occurrence.isOccurrenceCurrent(moment))
        assertTrue(second.isOccurrenceCurrent(moment))
    }

    @Test
    fun nextRefreshIsTheNearestClassStartOrEnd() {
        assertEquals(date.atTime(9, 0), nextPlanRefresh(date.atTime(7, 30), listOf(occurrence), true))
        assertEquals(date.atTime(10, 0), nextPlanRefresh(date.atTime(9, 0), listOf(occurrence), true))
    }

    @Test
    fun cancelledClassDoesNotPlanARefresh() {
        val cancelled = occurrence.copy(
            startTime = LocalTime.of(8, 0),
            occurrenceChange = OccurrenceChange(7, 1, date, OccurrenceChangeKind.CANCELLED)
        )

        assertEquals(date.atTime(9, 0), nextPlanRefresh(date.atTime(7, 30), listOf(cancelled, occurrence), true))
    }

    @Test
    fun nextRefreshAfterTheLastClassIsTheSwitchToTomorrow() {
        assertEquals(date.atTime(12, 0), nextPlanRefresh(date.atTime(10, 0), listOf(occurrence), true))
    }

    @Test
    fun nextRefreshIsMidnightOnceTomorrowIsShown() {
        assertEquals(midnight, nextPlanRefresh(date.atTime(12, 0), listOf(occurrence), true))
    }

    @Test
    fun nextRefreshAfterTheLastClassIsMidnightWhenTheSwitchIsOff() {
        assertEquals(midnight, nextPlanRefresh(date.atTime(10, 0), listOf(occurrence), false))
    }

    @Test
    fun nextRefreshAfterAClassTooLateForTheSwitchIsMidnight() {
        val late = occurrence.copy(startTime = LocalTime.of(20, 0), endTime = LocalTime.of(22, 0))

        assertEquals(midnight, nextPlanRefresh(date.atTime(22, 0), listOf(late), true))
    }

    private fun occurrence(date: LocalDate) = PlannedOccurrence(
        classItem = ClassItem(1, 1, 1, "Class", "Lecture", dayOfWeek = DayOfWeek.WEDNESDAY,
            startTime = LocalTime.of(9, 0), endTime = LocalTime.of(10, 0)),
        date = date,
        originalDate = date,
        startTime = LocalTime.of(9, 0),
        endTime = LocalTime.of(10, 0),
        room = null,
        building = null,
        teacherName = null,
        studyProgram = null,
        classNote = null,
        occurrenceNote = null
    )
}
