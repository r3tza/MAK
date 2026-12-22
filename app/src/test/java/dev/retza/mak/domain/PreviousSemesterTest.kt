package dev.retza.mak.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviousSemesterTest {
    private val start = LocalDate.of(2027, 2, 22)

    private fun semester(id: Long, start: LocalDate, hasPrograms: Boolean = true) =
        SemesterStart(id, start, hasPrograms)

    @Test
    fun latestEarlierSemesterIsChosen() {
        val semesters = listOf(
            semester(1, LocalDate.of(2026, 10, 1)),
            semester(2, LocalDate.of(2026, 2, 23))
        )

        assertEquals(1L, previousSemester(semesters, configuredId = null, start = start))
    }

    @Test
    fun equalStartsChooseTheHigherId() {
        val semesters = listOf(
            semester(5, LocalDate.of(2026, 10, 1)),
            semester(3, LocalDate.of(2026, 10, 1))
        )

        assertEquals(5L, previousSemester(semesters, configuredId = null, start = start))
    }

    @Test
    fun semesterStartingOnTheSameDayOrLaterIsNotOffered() {
        val semesters = listOf(semester(1, start), semester(2, start.plusDays(1)))

        assertNull(previousSemester(semesters, configuredId = null, start = start))
    }

    @Test
    fun semesterWithoutProgramsIsSkipped() {
        val semesters = listOf(
            semester(1, LocalDate.of(2026, 2, 23)),
            semester(2, LocalDate.of(2026, 10, 1), hasPrograms = false)
        )

        assertEquals(1L, previousSemester(semesters, configuredId = null, start = start))
    }

    @Test
    fun configuredSemesterIsNotItsOwnPrevious() {
        val semesters = listOf(semester(1, LocalDate.of(2026, 10, 1)))

        assertNull(previousSemester(semesters, configuredId = 1L, start = start))
    }
}
