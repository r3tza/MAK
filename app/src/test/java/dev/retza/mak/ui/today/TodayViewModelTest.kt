package dev.retza.mak.ui.today

import dev.retza.mak.data.entity.FreeDayEntity
import dev.retza.mak.data.entity.StudyProgramEntity
import dev.retza.mak.domain.ActivePlanProvider
import dev.retza.mak.domain.PlanDisplaySettings
import dev.retza.mak.ui.CurrentMoment
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.activePlanSource
import dev.retza.mak.settings.InMemorySettingsPreferences
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()
    private val zone = ZoneId.of("Europe/Warsaw")

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    @Test
    fun todayStateMapsActiveSemesterPlan() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.classes += repository.classes.single().copy(
            id = 2L,
            name = "Analiza",
            startTime = LocalTime.of(11, 1),
            endTime = LocalTime.of(12, 0)
        )
        val viewModel = todayViewModel(repository)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        val state = viewModel.today.value
        assertEquals("Poniedziałek, 21 września", state.dateLabel)
        assertEquals("Semestr", state.semesterLabel)
        assertTrue(state.weekLabel.startsWith("Tydzień"))
        assertEquals(2, state.classCount)
        assertEquals(0, state.collisionCount)
        assertEquals(1, state.gapCount)
        assertEquals(listOf("Programowanie", "Analiza"), state.items.map { it.name })
    }

    @Test
    fun newDayUpdatesTheDate() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val clock = MutableClock(Instant.parse("2026-09-21T08:00:00Z"), zone)
        val currentMoment = CurrentMoment(clock)
        val viewModel = todayViewModel(repository, currentMoment = currentMoment)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()
        assertEquals("Poniedziałek, 21 września", viewModel.today.value.dateLabel)

        clock.advanceTo(Instant.parse("2026-09-22T08:00:00Z"))
        currentMoment.refresh()
        advanceUntilIdle()

        assertEquals("Wtorek, 22 września", viewModel.today.value.dateLabel)
    }

    @Test
    fun currentOccurrenceUpdatesOnRefreshAndStopsAtItsEnd() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val clock = MutableClock(Instant.parse("2026-09-21T07:30:00Z"), zone)
        val currentMoment = CurrentMoment(clock)
        val viewModel = todayViewModel(repository, currentMoment = currentMoment)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.today.value.items.single().isCurrent)
        clock.advanceTo(Instant.parse("2026-09-21T08:30:00Z"))
        currentMoment.refresh()
        advanceUntilIdle()

        assertFalse(viewModel.today.value.items.single().isCurrent)
    }

    @Test
    fun minimumBreakTurnsShortBreakIntoCollision() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.classes += repository.classes.single().copy(
            id = 2L,
            name = "Analiza",
            startTime = LocalTime.of(10, 35),
            endTime = LocalTime.of(12, 0)
        )
        val preferences = InMemorySettingsPreferences()
        val viewModel = todayViewModel(repository, preferences = preferences)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()
        assertEquals(0, viewModel.today.value.collisionCount)

        preferences.setMinimumBreakMinutes(5)
        advanceUntilIdle()

        assertEquals(1, viewModel.today.value.collisionCount)
    }

    @Test
    fun hiddenProgramIsNamedInTheHintAndItsClassesAreLeftOut() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val management = repository.saveStudyProgramAssignment(1L, StudyProgramEntity(name = "Zarządzanie", color = "#334FCE"), 1L)
        repository.classes += repository.classes.single().copy(
            id = 2L,
            semesterProgramId = management.semesterProgramId,
            name = "Marketing",
            startTime = LocalTime.of(12, 0),
            endTime = LocalTime.of(13, 0)
        )
        val preferences = InMemorySettingsPreferences()
        preferences.setStudyProgramHidden(management.studyProgramId, hidden = true)
        val viewModel = todayViewModel(repository, preferences = preferences)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        val state = viewModel.today.value
        assertEquals(listOf("Zarządzanie"), state.hiddenProgramNames)
        assertFalse(state.allProgramsHidden)
        assertEquals(listOf("Programowanie"), state.items.map { it.name })
    }

    @Test
    fun hidingEveryProgramKeepsTheWeekAndMarksAllHidden() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val preferences = InMemorySettingsPreferences()
        preferences.setStudyProgramHidden(1L, hidden = true)
        val viewModel = todayViewModel(repository, preferences = preferences)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        val state = viewModel.today.value
        assertTrue(state.allProgramsHidden)
        assertTrue(state.weekLabel.startsWith("Tydzień"))
        assertEquals(0, state.classCount)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun startsInLoadingStateInsteadOfEmptyState() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.clearActiveSemester()
        val viewModel = todayViewModel(repository)

        assertTrue(viewModel.today.value.isLoading)
        assertEquals("", viewModel.today.value.dateLabel)

        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        assertFalse(viewModel.today.value.isLoading)
        assertEquals("Brak aktywnego semestru", viewModel.today.value.dateLabel)
    }

    @Test
    fun withoutActiveSemesterShowsEmptyState() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.clearActiveSemester()
        val viewModel = todayViewModel(repository)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        assertEquals("Brak aktywnego semestru", viewModel.today.value.dateLabel)
        assertTrue(viewModel.today.value.items.isEmpty())
        assertFalse(viewModel.today.value.hasActiveSemester)
    }

    @Test
    fun freeDayShowsNoteAndSkipsRecurringClasses() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.freeDays += FreeDayEntity(
            id = 1L,
            semesterId = 1L,
            academicCalendarId = 1L,
            startDate = LocalDate.of(2026, 9, 21),
            endDate = LocalDate.of(2026, 9, 25),
            name = "Rekolekcje"
        )
        val viewModel = todayViewModel(repository)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        val state = viewModel.today.value
        assertEquals("Rekolekcje", state.freeDay?.title)
        assertTrue(state.freeDay!!.subtitle.contains("21 wrz - 25 wrz"))
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun showsTomorrowAfterSwitchTimeAndRefresh() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.classes += repository.classes.single().copy(
            id = 2L,
            name = "Analiza",
            dayOfWeek = DayOfWeek.TUESDAY
        )
        val clock = MutableClock(Instant.parse("2026-09-21T08:00:00Z"), zone)
        val currentMoment = CurrentMoment(clock)
        val viewModel = todayViewModel(repository, currentMoment = currentMoment)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()
        assertEquals("Poniedziałek, 21 września", viewModel.today.value.dateLabel)
        assertFalse(viewModel.today.value.isTomorrow)

        // 13:00 in Warsaw is after 12:30, two hours after the Monday class ends at 10:30.
        clock.advanceTo(Instant.parse("2026-09-21T11:00:00Z"))
        currentMoment.refresh()
        advanceUntilIdle()

        val state = viewModel.today.value
        assertTrue(state.dateLabel.startsWith("Jutro, "))
        assertTrue(state.isTomorrow)
        assertEquals(listOf("Analiza"), state.items.map { it.name })
        assertTrue(state.items.all { !it.isCurrent })
    }

    @Test
    fun keepsTodayAfterSwitchTimeWhenTomorrowIsTurnedOff() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val preferences = InMemorySettingsPreferences()
        preferences.setShowTomorrowInEvening(false)
        val clock = Clock.fixed(Instant.parse("2026-09-21T11:00:00Z"), zone)
        val viewModel = todayViewModel(repository, currentMoment = CurrentMoment(clock), preferences = preferences)
        backgroundScope.launch { viewModel.today.collect {} }
        advanceUntilIdle()

        val state = viewModel.today.value
        assertEquals("Poniedziałek, 21 września", state.dateLabel)
        assertFalse(state.isTomorrow)
    }

    private fun todayViewModel(
        repository: FakeRepository,
        currentMoment: CurrentMoment = CurrentMoment(Clock.fixed(Instant.parse("2026-09-21T08:00:00Z"), zone)),
        preferences: InMemorySettingsPreferences = InMemorySettingsPreferences()
    ) = TodayViewModel(
        activePlanSource(repository, preferences),
        currentMoment,
        ActivePlanProvider()
    )
}

private class MutableClock(
    private var current: Instant,
    private val zone: ZoneId
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(current, zone)

    override fun instant(): Instant = current

    fun advanceTo(instant: Instant) {
        current = instant
    }
}
