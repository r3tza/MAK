package dev.retza.mak.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectTermsTest {
    private val monday = LocalDate.of(2026, 9, 7)
    private val semester = Semester(id = 1L, name = "Semestr")
    private val calendar = AcademicCalendar(1L, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), WeekType.A)
    private val assignment = SemesterProgram(1L, semester.id, 1L, calendar.id)
    private val otherAssignment = SemesterProgram(2L, semester.id, 2L, calendar.id)
    private val lecture = ClassItem(
        id = 1L,
        semesterId = semester.id,
        semesterProgramId = assignment.id,
        name = "Analiza",
        type = "Wykład",
        dayOfWeek = DayOfWeek.MONDAY,
        startTime = LocalTime.of(9, 0),
        endTime = LocalTime.of(10, 30)
    )
    private val lectureDates = listOf(monday, monday.plusWeeks(1), monday.plusWeeks(2), monday.plusWeeks(3))

    private fun terms(
        vararg classes: ClassItem,
        changes: List<OccurrenceChange> = emptyList(),
        freeDays: List<FreeDay> = emptyList()
    ) = ActivePlanProvider().subjectTerms(
        ActivePlanData(
            semester = semester,
            classes = classes.toList(),
            semesterPrograms = listOf(assignment, otherAssignment),
            calendars = listOf(calendar),
            occurrenceChanges = changes,
            freeDays = freeDays
        ).visibleTo(PlanDisplaySettings.DEFAULT),
        lecture.subjectKey()
    )

    private fun moveOfFirstTerm(target: LocalDate) =
        OccurrenceChange(1L, lecture.id, monday, OccurrenceChangeKind.MODIFIED, targetDate = target)

    @Test
    fun typesOfOneNameAreTogether() {
        val laboratory = lecture.copy(
            id = 2L,
            name = " ANALIZA ",
            type = "Laboratorium",
            startTime = LocalTime.of(11, 0),
            endTime = LocalTime.of(12, 30)
        )

        val firstDay = terms(lecture, laboratory).take(2)

        assertEquals(listOf("Wykład", "Laboratorium"), firstDay.map { it.classItem.type })
    }

    @Test
    fun sameNameInAnotherProgramIsNotIncluded() {
        val other = lecture.copy(id = 2L, semesterProgramId = otherAssignment.id)

        assertEquals(setOf(lecture.id), terms(lecture, other).map { it.classId }.toSet())
    }

    @Test
    fun splitSeriesGivesOneContinuousList() {
        val split = monday.plusWeeks(2)

        val result = terms(lecture.copy(endsBefore = split), lecture.copy(id = 2L, startsOn = split))

        assertEquals(lectureDates, result.map { it.date })
    }

    @Test
    fun movedTermStandsOnceOnItsTargetDate() {
        val target = monday.plusDays(2)

        val result = terms(lecture, changes = listOf(moveOfFirstTerm(target)))

        assertEquals(listOf(target) + lectureDates.drop(1), result.map { it.date })
    }

    @Test
    fun termMovedAfterTheCalendarIsIncluded() {
        val target = calendar.endDate.plusDays(5)

        val result = terms(lecture, changes = listOf(moveOfFirstTerm(target)))

        assertEquals(lectureDates.drop(1) + target, result.map { it.date })
    }

    @Test
    fun cancelledTermIsIncluded() {
        val cancellation = OccurrenceChange(1L, lecture.id, monday, OccurrenceChangeKind.CANCELLED)

        val result = terms(lecture, changes = listOf(cancellation))

        assertEquals(lectureDates, result.map { it.date })
        assertEquals(OccurrenceStatus.CANCELLED, result.first().status)
    }

    @Test
    fun termOnFreeDayIsNotIncluded() {
        val result = terms(lecture, freeDays = listOf(FreeDay(1L, calendar.id, monday, monday)))

        assertEquals(lectureDates.drop(1), result.map { it.date })
    }
}
