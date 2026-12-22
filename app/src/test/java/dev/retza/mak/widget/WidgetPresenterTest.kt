package dev.retza.mak.widget

import dev.retza.mak.domain.ActivePlanData
import dev.retza.mak.domain.ActivePlanProvider
import dev.retza.mak.domain.ClassItem
import dev.retza.mak.domain.OccurrencePhase
import dev.retza.mak.domain.PlanDisplaySettings
import dev.retza.mak.domain.StudyProgram
import dev.retza.mak.domain.WeekStatus
import androidx.compose.ui.unit.dp
import dev.retza.mak.ui.components.parseHexColor
import dev.retza.mak.ui.freeDayDetail
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPresenterTest {
    private val date = LocalDate.of(2026, 9, 21)
    private val semester = dev.retza.mak.domain.Semester(id = 1L, name = "Semestr")
    private val calendar = dev.retza.mak.domain.AcademicCalendar(
        id = 1L,
        startDate = date,
        endDate = date.plusDays(7),
        firstWeekType = dev.retza.mak.domain.WeekType.A
    )
    private val course = StudyProgram(1L, "Informatyka", "#137B71")
    private val assignment = dev.retza.mak.domain.SemesterProgram(
        1L,
        semester.id,
        course.id,
        calendar.id
    )

    @Test
    fun presenterReturnsEmptyAndOutsideSemesterStates() {
        val provider = ActivePlanProvider()
        val presenter = WidgetPresenter()
        val emptyPlan = provider.resolve(
            ActivePlanData(semester = semester, classes = emptyList(), courses = listOf(course), semesterPrograms = listOf(assignment), calendars = listOf(calendar)),
            date,
            PlanDisplaySettings.DEFAULT
        )
        val outsideDate = date.minusDays(1)
        val outsidePlan = provider.resolve(
            ActivePlanData(semester = semester, classes = emptyList(), courses = listOf(course), semesterPrograms = listOf(assignment), calendars = listOf(calendar)),
            outsideDate,
            PlanDisplaySettings.DEFAULT
        )

        assertTrue(presenter.present(date, semester.name, emptyPlan, LocalTime.of(0, 0)) is WidgetUiState.EmptyDay)
        assertTrue(
            presenter.present(outsideDate, semester.name, outsidePlan, LocalTime.of(0, 0)) is WidgetUiState.OutsideSemester
        )
    }

    @Test
    fun freeDayWithoutClassesShowsFreeDayState() {
        val christmasEve = LocalDate.of(2026, 12, 24)
        val longCalendar = dev.retza.mak.domain.AcademicCalendar(
            id = 1L,
            startDate = date,
            endDate = LocalDate.of(2027, 2, 7),
            firstWeekType = dev.retza.mak.domain.WeekType.A
        )
        val plan = ActivePlanProvider().resolve(
            ActivePlanData(
                semester = semester,
                classes = emptyList(),
                courses = listOf(course),
                semesterPrograms = listOf(assignment),
                calendars = listOf(longCalendar),
                freeDays = listOf(
                    dev.retza.mak.domain.FreeDay(
                        id = 1L,
                        academicCalendarId = longCalendar.id,
                        startDate = LocalDate.of(2026, 12, 23),
                        endDate = LocalDate.of(2027, 1, 1),
                        name = "Przerwa świąteczna"
                    )
                )
            ),
            christmasEve,
            PlanDisplaySettings.DEFAULT
        )

        val state = WidgetPresenter().present(christmasEve, semester.name, plan, LocalTime.of(10, 0))
        assertTrue(state is WidgetUiState.FreeDay)
        assertEquals("Przerwa świąteczna, do 1 sty", (state as WidgetUiState.FreeDay).detail)
    }

    @Test
    fun freeDayWithOneOffClassShowsFreeDayLineAboveClasses() {
        val christmasEve = LocalDate.of(2026, 12, 24)
        val longCalendar = calendar.copy(endDate = LocalDate.of(2027, 2, 7))
        val exam = classItem(id = 1L, name = "Egzamin", start = LocalTime.of(10, 0), end = LocalTime.of(11, 0))
            .copy(dayOfWeek = DayOfWeek.THURSDAY, recurrence = dev.retza.mak.domain.Recurrence.ONCE, date = christmasEve)
        val plan = ActivePlanProvider().resolve(
            ActivePlanData(
                semester = semester,
                classes = listOf(exam),
                courses = listOf(course),
                semesterPrograms = listOf(assignment),
                calendars = listOf(longCalendar),
                freeDays = listOf(
                    dev.retza.mak.domain.FreeDay(
                        id = 1L,
                        academicCalendarId = longCalendar.id,
                        startDate = LocalDate.of(2026, 12, 23),
                        endDate = LocalDate.of(2027, 1, 1),
                        name = "Przerwa świąteczna"
                    )
                )
            ),
            christmasEve,
            PlanDisplaySettings.DEFAULT
        )

        val state = WidgetPresenter().present(christmasEve, semester.name, plan, LocalTime.of(9, 0))
        assertTrue(state is WidgetUiState.Ready)
        state as WidgetUiState.Ready
        assertEquals("Dzień wolny: Przerwa świąteczna, do 1 sty", state.freeDayLabel)
        assertEquals(listOf("Egzamin"), state.items.map { it.name })
    }

    @Test
    fun freeDayDetailNamesLastDayAndCapitalizesUnnamedRange() {
        val named = dev.retza.mak.domain.FreeDay(1L, 1L, LocalDate.of(2026, 12, 23), LocalDate.of(2027, 1, 1), "Przerwa świąteczna")
        assertEquals("Przerwa świąteczna", freeDayDetail(named, LocalDate.of(2027, 1, 1)))

        val unnamed = named.copy(name = null)
        assertEquals("Do 1 sty", freeDayDetail(unnamed, LocalDate.of(2026, 12, 31)))

        val singleDay = dev.retza.mak.domain.FreeDay(2L, 1L, date, date, null)
        assertNull(freeDayDetail(singleDay, date))
    }

    @Test
    fun tomorrowStateHasTomorrowLabelAndNoCurrentOrNextPhase() {
        val classes = listOf(
            classItem(1L, "first", LocalTime.of(9, 0), LocalTime.of(10, 0)),
            classItem(2L, "second", LocalTime.of(10, 30), LocalTime.of(11, 30))
        )
        val plan = ActivePlanProvider().resolve(
            ActivePlanData(semester, classes, courses = listOf(course), semesterPrograms = listOf(assignment), calendars = listOf(calendar)),
            date,
            PlanDisplaySettings.DEFAULT
        )

        val state = WidgetPresenter().present(date, semester.name, plan, now = null, isTomorrow = true) as WidgetUiState.Ready

        assertTrue(state.dateLabel.startsWith("Jutro, "))
        assertEquals("Jutro, " + widgetDateLabel(date), state.dateLabel)
        assertEquals(listOf("1:$date", "2:$date"), state.items.map { it.id })
        assertTrue(state.items.all { it.phase == OccurrencePhase.UPCOMING })
    }

    @Test
    fun tomorrowEmptyDayIsMarkedAsTomorrow() {
        val emptyPlan = ActivePlanProvider().resolve(
            ActivePlanData(semester = semester, classes = emptyList(), courses = listOf(course), semesterPrograms = listOf(assignment), calendars = listOf(calendar)),
            date,
            PlanDisplaySettings.DEFAULT
        )

        val state = WidgetPresenter().present(date, semester.name, emptyPlan, now = null, isTomorrow = true)

        assertTrue(state is WidgetUiState.EmptyDay)
        assertEquals("Jutro, " + widgetDateLabel(date), state.dateLabel)
        assertTrue((state as WidgetUiState.EmptyDay).isTomorrow)
    }

    @Test
    fun presenterShowsPlanWhenActiveCalendarsHaveMixedWeekTypes() {
        val calendarA = dev.retza.mak.domain.AcademicCalendar(
            id = 1L,
            startDate = date,
            endDate = date.plusDays(7),
            firstWeekType = dev.retza.mak.domain.WeekType.A
        )
        val calendarB = dev.retza.mak.domain.AcademicCalendar(
            id = 2L,
            startDate = date,
            endDate = date.plusDays(7),
            firstWeekType = dev.retza.mak.domain.WeekType.B
        )
        val secondCourse = StudyProgram(2L, "Matematyka", "#2244AA")
        val programs = listOf(
            dev.retza.mak.domain.SemesterProgram(1L, semester.id, course.id, calendarA.id),
            dev.retza.mak.domain.SemesterProgram(2L, semester.id, secondCourse.id, calendarB.id)
        )
        val classes = listOf(
            classItem(1L, "first", LocalTime.of(9, 0), LocalTime.of(10, 0), semesterProgramId = 1L),
            classItem(2L, "second", LocalTime.of(9, 30), LocalTime.of(10, 30), semesterProgramId = 2L)
        )
        val plan = ActivePlanProvider().resolve(
            ActivePlanData(
                semester = semester,
                classes = classes,
                courses = listOf(course, secondCourse),
                semesterPrograms = programs,
                calendars = listOf(calendarA, calendarB)
            ),
            date,
            PlanDisplaySettings.DEFAULT
        )
        assertEquals(WeekStatus.Mixed, plan.schedule.weekStatus)

        val state = WidgetPresenter().present(date, semester.name, plan, LocalTime.of(0, 0)) as WidgetUiState.Ready

        assertEquals("Różne tygodnie", state.weekLabel)
        assertEquals(2, state.items.size)
    }

    @Test
    fun presenterMapsSortedDeduplicatedConflictsToBothOccurrences() {
        val classes = listOf(
            classItem(1L, "first", LocalTime.of(9, 0), LocalTime.of(11, 0), "Stała notatka"),
            classItem(2L, "second", LocalTime.of(9, 30), LocalTime.of(10, 0)),
            classItem(3L, "third", LocalTime.of(10, 15), LocalTime.of(10, 45))
        )
        val resolved = ActivePlanProvider().resolve(
            ActivePlanData(semester, classes, courses = listOf(course), semesterPrograms = listOf(assignment), calendars = listOf(calendar)),
            date,
            PlanDisplaySettings.DEFAULT
        )
        val duplicatedPlan = resolved.copy(
            collisions = resolved.collisions + resolved.collisions.first()
        )
        val state = WidgetPresenter().present(
            date,
            semester.name,
            duplicatedPlan,
            LocalTime.of(0, 0)
        ) as WidgetUiState.Ready

        assertEquals(listOf("1:$date", "2:$date", "3:$date"), state.items.map { it.id })
        assertEquals(2, state.collisionCount)
        assertEquals(
            "Kolizje: 09:30-10:00, 10:15-10:45",
            state.items[0].conflictLabel
        )
        assertEquals("Kolizja 09:30-10:00", state.items[1].conflictLabel)
        assertEquals("Kolizja 10:15-10:45", state.items[2].conflictLabel)
        assertEquals("Stała notatka", state.items[0].classNote)
        assertNull(state.items[0].occurrenceNote)
        assertEquals("Sala niepodana", state.items[0].roomLabel)
    }

    @Test
    fun presenterMarksCurrentAndPastPhasesWithoutNext() {
        val classes = listOf(
            classItem(1L, "first", LocalTime.of(8, 0), LocalTime.of(9, 0)),
            classItem(2L, "second", LocalTime.of(9, 30), LocalTime.of(10, 30)),
            classItem(3L, "third", LocalTime.of(11, 0), LocalTime.of(12, 0))
        )
        val plan = ActivePlanProvider().resolve(
            ActivePlanData(semester, classes, courses = listOf(course), semesterPrograms = listOf(assignment), calendars = listOf(calendar)),
            date,
            PlanDisplaySettings.DEFAULT
        )

        val state = WidgetPresenter().present(
            date,
            semester.name,
            plan,
            LocalTime.of(9, 45)
        ) as WidgetUiState.Ready

        assertEquals(OccurrencePhase.PAST, state.items.first { it.id == "1:$date" }.phase)
        assertEquals(OccurrencePhase.CURRENT, state.items.first { it.id == "2:$date" }.phase)
        assertEquals(OccurrencePhase.UPCOMING, state.items.first { it.id == "3:$date" }.phase)
    }

    @Test
    fun layoutPolicyClassifiesResponsiveSizesAndKeepsRowsIndependentOfWidth() {
        val sizes = listOf(
            180.dp to 110.dp,
            240.dp to 110.dp,
            180.dp to 175.dp,
            240.dp to 175.dp,
            180.dp to 240.dp,
            240.dp to 240.dp,
            180.dp to 340.dp,
            240.dp to 340.dp
        )
        val modes = sizes.map { (width, height) -> widgetLayoutMode(width, height) }

        assertEquals(8, MakWidgetSizes.responsiveSizes.size)
        assertEquals(
            listOf(
                WidgetHeightMode.Compact,
                WidgetHeightMode.Compact,
                WidgetHeightMode.Medium,
                WidgetHeightMode.Medium,
                WidgetHeightMode.Large,
                WidgetHeightMode.Large,
                WidgetHeightMode.ExtraLarge,
                WidgetHeightMode.ExtraLarge
            ),
            modes.map { it.height }
        )
        assertEquals(
            listOf(
                WidgetWidthMode.Narrow,
                WidgetWidthMode.Wide,
                WidgetWidthMode.Narrow,
                WidgetWidthMode.Wide,
                WidgetWidthMode.Narrow,
                WidgetWidthMode.Wide,
                WidgetWidthMode.Narrow,
                WidgetWidthMode.Wide
            ),
            modes.map { it.width }
        )
        assertEquals(28f, widgetLayoutPolicy(modes[0]).accentHeight.value, 0f)
        assertEquals(42f, widgetLayoutPolicy(modes[2]).accentHeight.value, 0f)
        assertEquals(52f, widgetLayoutPolicy(modes[4]).accentHeight.value, 0f)
        assertEquals(4, widgetLayoutPolicy(modes[2]).rowSpacing.value.toInt())
        assertEquals(6, widgetLayoutPolicy(modes[4]).rowSpacing.value.toInt())
        assertEquals(1, widgetNameMaxLines(modes[4]))
        assertEquals(2, widgetNameMaxLines(modes[5]))
        assertEquals(2, widgetNameMaxLines(modes[7]))
        assertEquals(WidgetStatusMode.ConflictOnly, widgetLayoutPolicy(modes[0]).statusMode)
        assertEquals(WidgetStatusMode.Primary, widgetLayoutPolicy(modes[2]).statusMode)
        assertEquals(WidgetStatusMode.All, widgetLayoutPolicy(modes[4]).statusMode)
        assertEquals(WidgetStatusMode.All, widgetLayoutPolicy(modes[6]).statusMode)
        assertEquals(
            widgetLayoutPolicy(modes[2]).nameCharacterLimit,
            widgetLayoutPolicy(modes[3]).nameCharacterLimit - 8
        )
        assertEquals(
            widgetLayoutPolicy(modes[2]).metadataCharacterLimit,
            widgetLayoutPolicy(modes[3]).metadataCharacterLimit - 8
        )
    }

    @Test
    fun metadataUsesWidthToShowTeacher() {
        val item = WidgetOccurrenceUi(
            id = "class:date",
            startTime = "09:00",
            endTime = "10:00",
            name = "Algebra",
            courseName = "Matematyka",
            courseColor = "#137B71",
            roomLabel = "Sala 101",
            teacherName = "Jan Kowalski",
            conflictLabel = null,
            classNote = "Przeczytać rozdział"
        )

        assertEquals(
            "Matematyka, Sala 101",
            widgetMetadataLabel(item, widgetLayoutPolicy(widgetLayoutMode(180.dp, 175.dp)))
        )
        assertEquals(
            "Matematyka, Sala 101, Jan Kowalski",
            widgetMetadataLabel(item, widgetLayoutPolicy(widgetLayoutMode(240.dp, 175.dp)))
        )
        assertEquals(
            "Matematyka, Sala 101",
            widgetMetadataLabel(item, widgetLayoutPolicy(widgetLayoutMode(180.dp, 240.dp)))
        )
        assertEquals(
            "Matematyka, Sala 101, Jan Kowalski",
            widgetMetadataLabel(item, widgetLayoutPolicy(widgetLayoutMode(240.dp, 240.dp)))
        )
    }

    @Test
    fun statusPolicyPrioritizesConflictInMediumAndShowsBothInLarge() {
        val item = WidgetOccurrenceUi(
            id = "class:date",
            startTime = "09:00",
            endTime = "10:00",
            name = "Algebra",
            courseName = "Matematyka",
            courseColor = "#137B71",
            roomLabel = "Sala 101",
            teacherName = "Jan Kowalski",
            conflictLabel = "Kolizja 09:30-10:00",
            classNote = "Przeczytać rozdział"
        )

        val compactPolicy = widgetLayoutPolicy(widgetLayoutMode(180.dp, 110.dp))
        val mediumPolicy = widgetLayoutPolicy(widgetLayoutMode(180.dp, 175.dp))
        val largePolicy = widgetLayoutPolicy(widgetLayoutMode(180.dp, 240.dp))
        assertTrue(widgetShouldShowConflict(item))
        assertFalse(widgetShouldShowNotes(item, compactPolicy))
        assertFalse(widgetShouldShowNotes(item, mediumPolicy))
        assertTrue(widgetShouldShowNotes(item, largePolicy))
    }

    @Test
    fun stableItemIdIsDerivedFromOccurrenceId() {
        assertEquals(widgetOccurrenceItemId("class:2026-09-21"), widgetOccurrenceItemId("class:2026-09-21"))
        assertTrue(
            widgetOccurrenceItemId("class:2026-09-21") !=
                widgetOccurrenceItemId("class:2026-09-22")
        )
    }

    @Test
    fun invalidColorAndLongTextAreHandledWithoutBreakingWidgetText() {
        assertNull(parseHexColor("#not-a-color"))
        assertNotNull(parseHexColor("#137B71"))
        assertEquals("abcd…", truncateWidgetText("abcdefgh", 5))
        assertEquals("short", truncateWidgetText("short", 5))
    }

    private fun classItem(
        id: Long,
        name: String,
        start: LocalTime,
        end: LocalTime,
        note: String? = null,
        semesterProgramId: Long = assignment.id
    ) = ClassItem(
        id = id,
        semesterId = semester.id,
        name = name,
        type = "Wykład",
        semesterProgramId = semesterProgramId,
        dayOfWeek = DayOfWeek.MONDAY,
        startTime = start,
        endTime = end,
        classNote = note
    )
}
