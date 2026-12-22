package dev.retza.mak.ui.schedule

import dev.retza.mak.data.entity.FreeDayEntity
import dev.retza.mak.data.entity.OccurrenceChangeEntity
import dev.retza.mak.data.entity.OccurrenceNoteEntity
import dev.retza.mak.data.entity.WeekOverrideEntity
import dev.retza.mak.data.entity.WeekOverrideScope
import dev.retza.mak.data.entity.WeekType
import dev.retza.mak.domain.ActivePlanProvider
import dev.retza.mak.ui.CurrentMoment
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.FakeSemesterRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.feedback.UiFeedbackKind
import dev.retza.mak.ui.activePlanSource
import dev.retza.mak.settings.InMemorySettingsPreferences
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ScheduleViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()
    private val clock = Clock.fixed(
        Instant.parse("2026-09-21T08:00:00Z"),
        ZoneId.of("Europe/Warsaw")
    )

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private val feedback = mutableListOf<UiFeedback>()

    private fun viewModel(
        repository: FakeRepository,
        currentMoment: CurrentMoment = CurrentMoment(clock),
        preferences: InMemorySettingsPreferences = InMemorySettingsPreferences()
    ) = ScheduleViewModel(
        FakeSemesterRepository(repository),
        activePlanSource(repository, preferences),
        currentMoment,
        ActivePlanProvider(),
        feedbackSink = object : FeedbackSink {
            override fun publish(feedback: UiFeedback) {
                this@ScheduleViewModelTest.feedback += feedback
            }
        }
    )

    @Test
    fun newDayMovesUnchangedSelectionToNewDay() = runTest(mainDispatcher) {
        val clock = MutableClock(Instant.parse("2026-09-27T20:00:00Z"))
        val currentMoment = CurrentMoment(clock)
        val viewModel = viewModel(FakeRepository(), currentMoment)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        val sundayWeek = viewModel.schedule.value.weekRangeLabel

        clock.now = Instant.parse("2026-09-28T06:00:00Z")
        currentMoment.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.schedule.value.weekRangeLabel != sundayWeek)
        assertEquals("Bieżący tydzień", viewModel.schedule.value.weekSubtitle)
    }

    @Test
    fun newDayKeepsWeekChosenByUser() = runTest(mainDispatcher) {
        val clock = MutableClock(Instant.parse("2026-09-27T20:00:00Z"))
        val currentMoment = CurrentMoment(clock)
        val viewModel = viewModel(FakeRepository(), currentMoment)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        viewModel.changeWeek(2)
        advanceUntilIdle()
        val chosenWeek = viewModel.schedule.value.weekRangeLabel

        clock.now = Instant.parse("2026-09-28T06:00:00Z")
        currentMoment.refresh()
        advanceUntilIdle()

        assertEquals(chosenWeek, viewModel.schedule.value.weekRangeLabel)
    }

    @Test
    fun currentOccurrenceRefreshesAndSelectedOtherDayHasNoCurrentClass() = runTest(mainDispatcher) {
        val clock = MutableClock(Instant.parse("2026-09-21T07:30:00Z"))
        val currentMoment = CurrentMoment(clock)
        val repository = FakeRepository()
        repository.classes += repository.classes.first().copy(
            id = 2L,
            name = "Wtorkowe",
            dayOfWeek = java.time.DayOfWeek.TUESDAY,
            recurrence = dev.retza.mak.data.entity.Recurrence.ONCE,
            date = LocalDate.of(2026, 9, 22)
        )
        val viewModel = viewModel(repository, currentMoment)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        assertTrue(viewModel.schedule.value.items.single().isCurrent)

        viewModel.selectDay("2026-09-22")
        advanceUntilIdle()
        assertEquals(listOf("Wtorkowe"), viewModel.schedule.value.items.map { it.name })
        assertFalse(viewModel.schedule.value.items.single().isCurrent)

        viewModel.selectDay("2026-09-21")
        clock.now = Instant.parse("2026-09-21T08:30:00Z")
        currentMoment.refresh()
        advanceUntilIdle()
        assertFalse(viewModel.schedule.value.items.single().isCurrent)
    }

    @Test
    fun initialStateMapsActiveSemesterPlan() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        val state = viewModel.schedule.value
        assertEquals(ScheduleView.List, state.view)
        assertEquals(listOf(null, 1L), state.filters.map { it.id })
        assertTrue(state.filters.first { it.id == null }.isSelected)
        assertEquals(7, state.days.size)
        assertEquals("1 zajęcie", state.selectedDayCountLabel)
        assertEquals("Programowanie", state.items.single().name)
    }

    @Test
    fun hiddenStudyProgramIsNeitherFilterOptionNorClassNorMarker() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val preferences = InMemorySettingsPreferences()
        preferences.setStudyProgramHidden(1L, hidden = true)
        val viewModel = viewModel(repository, preferences = preferences)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectView(ScheduleView.Calendar)
        advanceUntilIdle()

        val state = viewModel.schedule.value
        assertEquals(listOf(null), state.filters.map { it.id })
        assertTrue(state.items.isEmpty())
        assertTrue(state.calendarDays.single { it.id == "2026-09-21" }.markers.isEmpty())
        assertTrue(state.allProgramsHidden)
        assertTrue(state.weekTypeLabel.isNotBlank())
    }

    @Test
    fun cancelledTermOfHiddenProgramIsNotShown() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.occurrenceChanges += OccurrenceChangeEntity(
            id = 1L,
            semesterId = 1L,
            classId = 1L,
            originalDate = LocalDate.of(2026, 9, 21),
            kind = dev.retza.mak.data.entity.OccurrenceChangeKind.CANCELLED,
            targetDate = null,
            newStartTime = null,
            newEndTime = null,
            newRoom = null,
            newBuilding = null,
            newTeacherName = null,
            newNote = null
        )
        val preferences = InMemorySettingsPreferences()
        preferences.setStudyProgramHidden(1L, hidden = true)
        val viewModel = viewModel(repository, preferences = preferences)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectView(ScheduleView.Calendar)
        viewModel.setShowCancelled(true)
        advanceUntilIdle()

        val state = viewModel.schedule.value
        assertTrue(state.items.isEmpty())
        assertTrue(state.calendarItems.isEmpty())
    }

    @Test
    fun changingSemesterDropsFilterThatNoLongerExists() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectCourseFilter(1L)
        advanceUntilIdle()
        assertTrue(viewModel.schedule.value.filters.any { it.id == 1L && it.isSelected })

        repository.setActiveSemester(2)
        advanceUntilIdle()

        val filters = viewModel.schedule.value.filters
        assertTrue(filters.any { it.id == null && it.isSelected })
        assertTrue(filters.none { it.id == 1L })
    }

    @Test
    fun allProgramsFilterIsNull() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectCourseFilter(1L)
        advanceUntilIdle()
        viewModel.selectCourseFilter(null)
        advanceUntilIdle()

        val state = viewModel.schedule.value
        assertTrue(state.filters.first { it.id == null }.isSelected)
        assertEquals("Programowanie", state.items.single().name)
    }

    @Test
    fun weekAndMonthNavigationUpdateTheState() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        val initialRange = viewModel.schedule.value.weekRangeLabel
        val initialMonth = viewModel.schedule.value.calendarMonthLabel

        viewModel.changeWeek(1)
        viewModel.changeMonth(1)
        advanceUntilIdle()

        assertTrue(viewModel.schedule.value.weekRangeLabel != initialRange)
        assertTrue(viewModel.schedule.value.calendarMonthLabel != initialMonth)
    }

    @Test
    fun cancelledItemKeepsOccurrenceNote() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.occurrenceChanges += OccurrenceChangeEntity(
            id = 1L,
            semesterId = 1L,
            classId = 1L,
            originalDate = LocalDate.of(2026, 9, 21),
            kind = dev.retza.mak.data.entity.OccurrenceChangeKind.CANCELLED,
            targetDate = null,
            newStartTime = null,
            newEndTime = null,
            newRoom = null,
            newBuilding = null,
            newTeacherName = null,
            newNote = null
        )
        repository.occurrenceNotes += OccurrenceNoteEntity(
            id = 1L,
            semesterId = 1L,
            classId = 1L,
            occurrenceDate = LocalDate.of(2026, 9, 21),
            body = "Na dziś"
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.setShowCancelled(true)
        advanceUntilIdle()

        assertEquals("Na dziś", viewModel.schedule.value.items.single().occurrenceNote)
    }

    @Test
    fun cancelledItemsFollowCourseFilterAndAreNotCounted() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val second = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(name = "Fizyka", color = "#000000"),
            sourceCalendarId = 1L
        )
        repository.classes += repository.classes.single().copy(
            id = 2L,
            semesterProgramId = second.semesterProgramId,
            name = "Mechanika",
            startTime = LocalTime.of(11, 0),
            endTime = LocalTime.of(12, 0)
        )
        listOf(1L, 2L).forEach { classId ->
            repository.occurrenceChanges += OccurrenceChangeEntity(
                id = classId,
                semesterId = 1L,
                classId = classId,
                originalDate = LocalDate.of(2026, 9, 21),
                kind = dev.retza.mak.data.entity.OccurrenceChangeKind.CANCELLED,
                targetDate = null,
                newStartTime = null,
                newEndTime = null,
                newRoom = null,
                newBuilding = null,
                newTeacherName = null,
                newNote = null
            )
        }
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectView(ScheduleView.Calendar)
        viewModel.setShowCancelled(true)
        viewModel.selectCourseFilter(second.semesterProgramId)
        advanceUntilIdle()

        val state = viewModel.schedule.value
        assertEquals(listOf("Mechanika"), state.items.map { it.name })
        assertEquals(listOf("Mechanika"), state.calendarItems.map { it.name })
        assertEquals("0 zajęć", state.selectedDayCountLabel)
    }

    @Test
    fun savingVisibleOverrideTargetsSelectedCourseCalendar() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val result = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(
                name = "Fizyka",
                color = "#000000"
            ),
            sourceCalendarId = 1L
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectCourseFilter(result.semesterProgramId)
        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()

        assertEquals(1, repository.weekOverrides.size)
        assertEquals(result.academicCalendarId, repository.weekOverrides.single().academicCalendarId)
    }

    @Test
    fun failedVisibleOverrideSaveReportsError() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val result = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(
                name = "Fizyka",
                color = "#000000"
            ),
            sourceCalendarId = 1L
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        viewModel.selectCourseFilter(result.semesterProgramId)

        repository.failSaves = true
        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()

        assertTrue(repository.weekOverrides.isEmpty())
        assertEquals(
            listOf(UiFeedback("Nie udało się zapisać korekty tygodnia.", UiFeedbackKind.Error)),
            feedback
        )
    }

    @Test
    fun weekCanBeCorrectedOnlyWithOneVisibleCalendar() = runTest(mainDispatcher) {
        val single = viewModel(FakeRepository())
        backgroundScope.launch { single.schedule.collect {} }
        advanceUntilIdle()
        assertTrue("one calendar, all courses", single.schedule.value.canCorrectWeek)

        val repository = FakeRepository()
        val second = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(name = "Fizyka", color = "#000000"),
            sourceCalendarId = 1L
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        assertFalse("two calendars, all courses", viewModel.schedule.value.canCorrectWeek)

        viewModel.selectCourseFilter(second.semesterProgramId)
        advanceUntilIdle()
        assertTrue("two calendars, one course", viewModel.schedule.value.canCorrectWeek)
    }

    @Test
    fun weekOutsideTheCalendarHasNoSourceHintOrCorrection() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        viewModel.changeWeek(10)
        advanceUntilIdle()

        val state = viewModel.schedule.value
        assertEquals("Poza semestrem", state.weekTypeLabel)
        assertFalse(state.canCorrectWeek)
        assertEquals("", state.weekSourceLabel)
        assertEquals(null, state.weekCorrectionHint)

        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()
        assertTrue(repository.weekOverrides.isEmpty())
    }

    @Test
    fun severalCalendarsInRangeHintToPickAProgram() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(name = "Fizyka", color = "#000000"),
            sourceCalendarId = 1L
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        assertEquals(
            "Wybierz kierunek w polu „Kierunek”, aby zmienić tydzień.",
            viewModel.schedule.value.weekCorrectionHint
        )

        viewModel.changeWeek(10)
        advanceUntilIdle()
        assertEquals("Poza semestrem", viewModel.schedule.value.weekTypeLabel)
        assertEquals("", viewModel.schedule.value.weekSourceLabel)
        assertEquals(null, viewModel.schedule.value.weekCorrectionHint)
    }

    @Test
    fun emptyDayMessageDependsOnTheFilter() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        assertEquals("Brak zajęć w tym dniu.", viewModel.schedule.value.emptyDayMessage)

        viewModel.selectCourseFilter(1L)
        advanceUntilIdle()
        assertEquals("Brak zajęć w tym dniu dla wybranego kierunku.", viewModel.schedule.value.emptyDayMessage)
    }

    @Test
    fun filteredProgramShowsTheWeekOfItsCalendar() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val second = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(name = "Fizyka", color = "#000000"),
            sourceCalendarId = 1L
        )
        repository.weekOverrides += WeekOverrideEntity(
            id = 50L,
            semesterId = 1L,
            academicCalendarId = second.academicCalendarId,
            weekStartDate = LocalDate.of(2026, 9, 21),
            weekType = WeekType.A,
            scope = WeekOverrideScope.ONE_WEEK
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        assertEquals("Różne tygodnie", viewModel.schedule.value.weekTypeLabel)
        assertEquals("Różne kalendarze", viewModel.schedule.value.weekSourceLabel)

        viewModel.selectCourseFilter(second.semesterProgramId)
        advanceUntilIdle()
        assertEquals("Tydzień A", viewModel.schedule.value.weekTypeLabel)
        assertEquals("Korekta ręczna", viewModel.schedule.value.weekSourceLabel)
        assertEquals(dev.retza.mak.domain.WeekType.A, viewModel.schedule.value.weekType)

        viewModel.selectCourseFilter(1L)
        advanceUntilIdle()
        assertEquals("Tydzień B", viewModel.schedule.value.weekTypeLabel)
        assertEquals("Wyliczony automatycznie", viewModel.schedule.value.weekSourceLabel)
    }

    @Test
    fun savingVisibleOverrideWithAllAndMultipleCalendarsIsIgnored() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(
                name = "Fizyka",
                color = "#000000"
            ),
            sourceCalendarId = 1L
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()

        assertTrue(repository.weekOverrides.isEmpty())
    }

    @Test
    fun selectCalendarDayUpdatesSelection() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.selectView(ScheduleView.Calendar)
        viewModel.selectCalendarDay("2026-10-05")
        advanceUntilIdle()

        assertEquals("Poniedziałek, 5 października 2026", viewModel.schedule.value.calendarSelectedDayLabel)
        // The description read by TalkBack keeps the formatter's lowercase weekday.
        val cell = viewModel.schedule.value.calendarDays.first { it.id == "2026-10-05" }
        assertTrue(cell.accessibilityLabel.startsWith("poniedziałek, 5 października 2026"))
    }

    @Test
    fun calendarShowsFiveMarkersAndFromSixClassesFourWithOverflow() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        addMondayClasses(repository, 5)
        val viewModel = viewModel(repository)
        viewModel.selectView(ScheduleView.Calendar)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        val five = viewModel.schedule.value.calendarDays.single { it.id == "2026-09-21" }
        assertEquals(5, five.markers.size)
        assertFalse(five.hasMoreMarkers)

        addMondayClass(repository, 6)
        repository.notifyDataChanged()
        advanceUntilIdle()

        val six = viewModel.schedule.value.calendarDays.single { it.id == "2026-09-21" }
        assertEquals(4, six.markers.size)
        assertTrue(six.hasMoreMarkers)
    }

    @Test
    fun calendarMarksChangedOccurrencesAndLeavesRegularOnesFilled() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        addMondayClasses(repository, 2)
        repository.occurrenceChanges += OccurrenceChangeEntity(
            id = 1L,
            semesterId = 1L,
            classId = 1L,
            originalDate = LocalDate.of(2026, 9, 21),
            kind = dev.retza.mak.data.entity.OccurrenceChangeKind.MODIFIED,
            targetDate = LocalDate.of(2026, 9, 21),
            newStartTime = LocalTime.of(10, 0),
            newEndTime = LocalTime.of(11, 30),
            newRoom = null,
            newBuilding = null,
            newTeacherName = null,
            newNote = null
        )
        val viewModel = viewModel(repository)
        viewModel.selectView(ScheduleView.Calendar)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        val markers = viewModel.schedule.value.calendarDays
            .single { it.id == "2026-09-21" }
            .markers
        assertEquals(
            mapOf("1:2026-09-21" to true, "2:2026-09-21" to false),
            markers.associate { it.id to it.isChanged }
        )
    }

    @Test
    fun calendarMarksCancelledOccurrencesAfterHeldOnes() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        addMondayClasses(repository, 2)
        repository.occurrenceChanges += cancelledChange(classId = 1L)
        val viewModel = viewModel(repository)
        viewModel.selectView(ScheduleView.Calendar)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        val state = viewModel.schedule.value
        val day = state.calendarDays.single { it.id == "2026-09-21" }
        assertEquals(listOf("2:2026-09-21", "1:2026-09-21"), day.markers.map { it.id })
        assertEquals(listOf(false, true), day.markers.map { it.isCancelled })
        assertEquals(listOf(false, false), day.markers.map { it.isChanged })
        assertTrue(day.accessibilityLabel.contains("odwołane"))
        assertTrue(day.accessibilityLabel.contains("1 zajęcie"))
        assertTrue(state.calendarLegend.any { it.label == "Odwołany termin" && it.isCancelled })
    }

    @Test
    fun calendarLegendHasNoCancelledEntryWithoutCancellations() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        viewModel.selectView(ScheduleView.Calendar)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.schedule.value.calendarLegend.none { it.isCancelled })
    }

    @Test
    fun calendarSkipsCancelledOccurrenceOfProgramOutsideFilter() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val second = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(name = "Fizyka", color = "#000000"),
            sourceCalendarId = 1L
        )
        repository.classes += repository.classes.single().copy(
            id = 2L,
            semesterProgramId = second.semesterProgramId,
            name = "Mechanika",
            startTime = LocalTime.of(11, 0),
            endTime = LocalTime.of(12, 0)
        )
        repository.occurrenceChanges += cancelledChange(classId = 1L)
        val viewModel = viewModel(repository)
        viewModel.selectView(ScheduleView.Calendar)
        viewModel.selectCourseFilter(second.semesterProgramId)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        val day = viewModel.schedule.value.calendarDays.single { it.id == "2026-09-21" }
        assertEquals(listOf("2:2026-09-21"), day.markers.map { it.id })
        assertTrue(day.markers.none { it.isCancelled })
    }

    @Test
    fun listViewDoesNotBuildTheCalendarGrid() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.schedule.value.calendarDays.isEmpty())
    }

    @Test
    fun selectingACalendarDayKeepsTheGrid() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        backgroundScope.launch { viewModel.schedule.collect {} }
        viewModel.selectView(ScheduleView.Calendar)
        advanceUntilIdle()
        val before = viewModel.schedule.value.calendarDays

        viewModel.selectCalendarDay("2026-09-22")
        advanceUntilIdle()

        val after = viewModel.schedule.value.calendarDays
        assertEquals(before.map { it.copy(isSelected = false) }, after.map { it.copy(isSelected = false) })
        assertEquals(listOf("2026-09-22"), after.filter { it.isSelected }.map { it.id })
    }

    @Test
    fun gridFollowsPlanChanges() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        viewModel.selectView(ScheduleView.Calendar)
        advanceUntilIdle()
        val markersBefore = viewModel.schedule.value.calendarDays.single { it.id == "2026-09-21" }.markers.size

        addMondayClasses(repository, markersBefore + 1)
        repository.notifyDataChanged()
        advanceUntilIdle()

        val markersAfter = viewModel.schedule.value.calendarDays.single { it.id == "2026-09-21" }.markers.size
        assertEquals(markersBefore + 1, markersAfter)
    }

    @Test
    fun openNewClassForSelectedDayInCalendarUsesTheCalendarDay() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        val effects = mutableListOf<ScheduleEffect>()
        backgroundScope.launch { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        viewModel.selectView(ScheduleView.Calendar)
        viewModel.selectCalendarDay("2026-10-05")
        viewModel.openNewClassForSelectedDay()
        advanceUntilIdle()

        assertEquals(listOf(ScheduleEffect.OpenNewClassEditor(LocalDate.of(2026, 10, 5))), effects)
    }

    @Test
    fun markSelectedDayFreeInCalendarUsesTheCalendarDay() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        val effects = mutableListOf<ScheduleEffect>()
        backgroundScope.launch { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        viewModel.selectView(ScheduleView.Calendar)
        viewModel.selectCalendarDay("2026-10-05")
        viewModel.markSelectedDayFree()
        advanceUntilIdle()

        assertEquals(
            listOf(ScheduleEffect.OpenFreeDayEditor(repository.activeSemesterId, LocalDate.of(2026, 10, 5))),
            effects
        )
    }

    @Test
    fun selectedDayActionsInListUseTheListDayNotTheCalendarDay() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        val effects = mutableListOf<ScheduleEffect>()
        backgroundScope.launch { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        viewModel.selectCalendarDay("2026-10-05")
        viewModel.selectDay("2026-09-23")
        viewModel.openNewClassForSelectedDay()
        viewModel.markSelectedDayFree()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ScheduleEffect.OpenNewClassEditor(LocalDate.of(2026, 9, 23)),
                ScheduleEffect.OpenFreeDayEditor(repository.activeSemesterId, LocalDate.of(2026, 9, 23))
            ),
            effects
        )
    }

    @Test
    fun weekOverrideSaveRunsOnceWhileTheFirstIsPending() = runTest(mainDispatcher) {
        val repository = FakeRepository().apply { saveGate = CompletableDeferred() }
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        repository.saveGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.events.count { it == "saveWeekOverride" })
    }

    @Test
    fun weekOverrideFailurePublishesErrorAndAllowsRetry() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        repository.failSaves = true
        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()
        assertEquals(
            listOf(UiFeedback("Nie udało się zapisać korekty tygodnia.", UiFeedbackKind.Error)),
            feedback
        )

        repository.failSaves = false
        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()
        assertTrue("saveWeekOverride" in repository.events)
    }

    @Test
    fun saveVisibleWeekOverrideWritesSelectedWeek() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()

        val saved = repository.weekOverrides.single()
        assertEquals(LocalDate.of(2026, 9, 21), saved.weekStartDate)
        assertEquals(WeekType.B, saved.weekType)
        assertEquals(WeekOverrideScope.ONE_WEEK, saved.scope)
    }

    @Test
    fun clearVisibleWeekOverrideDeletesExistingCorrection() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.weekOverrides += WeekOverrideEntity(
            id = 1L,
            semesterId = 1L,
            academicCalendarId = 1L,
            weekStartDate = LocalDate.of(2026, 9, 21),
            weekType = WeekType.B,
            scope = WeekOverrideScope.ONE_WEEK
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.clearVisibleWeekOverride(dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()

        assertTrue(repository.weekOverrides.isEmpty())
    }

    @Test
    fun clearingWeekOverrideDeletesByWeekAndScope() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()
        viewModel.saveVisibleWeekOverride(dev.retza.mak.domain.WeekType.B, dev.retza.mak.domain.WeekOverrideScope.FROM_WEEK)
        advanceUntilIdle()
        viewModel.clearVisibleWeekOverride(dev.retza.mak.domain.WeekOverrideScope.ONE_WEEK)
        advanceUntilIdle()

        assertEquals(listOf(WeekOverrideScope.FROM_WEEK), repository.weekOverrides.map { it.scope })
    }

    @Test
    fun freeDayMarksCalendarDaysAsBand() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.freeDays += FreeDayEntity(
            id = 1L,
            semesterId = 1L,
            academicCalendarId = 1L,
            startDate = LocalDate.of(2026, 9, 21),
            endDate = LocalDate.of(2026, 9, 23),
            name = "Rekolekcje"
        )
        val viewModel = viewModel(repository)
        viewModel.selectView(ScheduleView.Calendar)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()

        val days = viewModel.schedule.value.calendarDays
        val monday = days.single { it.id == "2026-09-21" }
        val tuesday = days.single { it.id == "2026-09-22" }
        val wednesday = days.single { it.id == "2026-09-23" }
        assertTrue(monday.isFreeDay && tuesday.isFreeDay && wednesday.isFreeDay)
        assertFalse(monday.joinsPrevious)
        assertTrue(monday.joinsNext)
        assertTrue(tuesday.joinsPrevious && tuesday.joinsNext)
        assertTrue(wednesday.joinsPrevious)
        assertFalse(wednesday.joinsNext)
        assertTrue(viewModel.schedule.value.calendarLegend.any { it.label == "Dzień wolny" })
    }

    @Test
    fun freeDayNoteFollowsTheFilter() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val second = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(name = "Fizyka", color = "#000000"),
            sourceCalendarId = 1L
        )
        repository.freeDays += FreeDayEntity(
            id = 1L,
            semesterId = 1L,
            academicCalendarId = 1L,
            startDate = LocalDate.of(2026, 9, 21),
            endDate = LocalDate.of(2026, 9, 25),
            name = "Rektorskie"
        )
        val viewModel = viewModel(repository)
        backgroundScope.launch { viewModel.schedule.collect {} }
        advanceUntilIdle()
        assertNull(viewModel.schedule.value.freeDay)

        viewModel.selectCourseFilter(second.semesterProgramId)
        advanceUntilIdle()
        assertNull(viewModel.schedule.value.freeDay)

        viewModel.selectCourseFilter(1L)
        advanceUntilIdle()
        assertEquals("Dzień wolny: Rektorskie", viewModel.schedule.value.freeDay?.title)
    }
}

private fun cancelledChange(classId: Long) = OccurrenceChangeEntity(
    id = classId,
    semesterId = 1L,
    classId = classId,
    originalDate = LocalDate.of(2026, 9, 21),
    kind = dev.retza.mak.data.entity.OccurrenceChangeKind.CANCELLED,
    targetDate = null,
    newStartTime = null,
    newEndTime = null,
    newRoom = null,
    newBuilding = null,
    newTeacherName = null,
    newNote = null
)

private fun addMondayClasses(repository: FakeRepository, count: Int) {
    (2..count).forEach { index -> addMondayClass(repository, index) }
}

private fun addMondayClass(repository: FakeRepository, index: Int) {
    repository.classes += repository.classes.first().copy(
        id = index.toLong(),
        name = "Zajęcia $index",
        startTime = LocalTime.of(8 + index, 0),
        endTime = LocalTime.of(9 + index, 0)
    )
}

private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneId.of("Europe/Warsaw")

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}
