package dev.retza.mak.ui.subject

import androidx.lifecycle.SavedStateHandle
import dev.retza.mak.data.entity.OccurrenceChangeEntity
import dev.retza.mak.data.entity.OccurrenceChangeKind
import dev.retza.mak.domain.ActivePlanProvider
import dev.retza.mak.settings.InMemorySettingsPreferences
import dev.retza.mak.settings.SettingsPreferences
import dev.retza.mak.ui.CurrentMoment
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.activePlanSource
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The lecture of [FakeRepository] has eight Monday terms, from 7 September to 26 October 2026. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SubjectTermsViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private val repository = FakeRepository()

    @Test
    fun countsLeaveOutCancelledTermsAndKeepTheOneInProgress() = runTest(mainDispatcher) {
        cancel(LocalDate.of(2026, 9, 7))
        cancel(LocalDate.of(2026, 9, 28))

        val viewModel = openedViewModel()

        assertEquals("Pozostałe terminy: 5 z 6", viewModel.state.value.countLabel)
    }

    @Test
    fun chosenTypeLimitsTheListAndTheCounts() = runTest(mainDispatcher) {
        addLaboratory()
        val viewModel = openedViewModel()
        assertEquals(listOf("Wykład", "Laboratorium"), viewModel.state.value.typeOptions)

        viewModel.selectType("Laboratorium")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.terms().all { it.id.startsWith("2:") })
        assertEquals("Pozostałe terminy: 6 z 9", state.countLabel)
    }

    @Test
    fun oneTypeGivesNoTypeOptions() = runTest(mainDispatcher) {
        assertEquals(emptyList<String>(), openedViewModel().state.value.typeOptions)
    }

    @Test
    fun listSurvivesDeletionOfTheClassItWasOpenedFrom() = runTest(mainDispatcher) {
        addLaboratory()
        val viewModel = openedViewModel()

        repository.classes.removeAll { it.id == 1L }
        repository.notifyDataChanged()
        advanceUntilIdle()

        val terms = viewModel.state.value.terms()
        assertEquals(9, terms.size)
        assertTrue(terms.all { it.id.startsWith("2:") })
    }

    @Test
    fun listFollowsTheNewNameOfTheSubject() = runTest(mainDispatcher) {
        val viewModel = openedViewModel()

        val renamed = repository.classes.single().copy(name = "Nowa nazwa")
        repository.classes.clear()
        repository.classes += renamed
        repository.notifyDataChanged()
        advanceUntilIdle()

        assertEquals("Nowa nazwa", viewModel.state.value.subjectName)
    }

    @Test
    fun listOpensAtTheNearestTermThatIsNotCancelled() = runTest(mainDispatcher) {
        cancel(LocalDate.of(2026, 9, 21))

        val state = openedViewModel().state.value

        assertEquals("1:2026-09-28", (state.items[state.firstShownIndex] as SubjectTermsItem.Term).id)
    }

    @Test
    fun listOpensAtTheMonthHeadingOfItsFirstTerm() = runTest(mainDispatcher) {
        val state = openedViewModel(now = "2026-09-30T08:00:00Z").state.value

        assertEquals(SubjectTermsItem.Month("Październik 2026"), state.items[state.firstShownIndex])
    }

    @Test
    fun listOpensAtItsEndWhenEveryTermIsPast() = runTest(mainDispatcher) {
        val state = openedViewModel(now = "2026-11-10T08:00:00Z").state.value

        assertEquals(state.items.lastIndex, state.firstShownIndex)
    }

    @Test
    fun movedTermNamesItsOriginalDate() = runTest(mainDispatcher) {
        repository.occurrenceChanges += change(LocalDate.of(2026, 9, 28), OccurrenceChangeKind.MODIFIED)
            .copy(targetDate = LocalDate.of(2026, 9, 30))

        val term = openedViewModel().state.value.terms().single { it.id == "1:2026-09-28" }

        assertEquals("30 śr.", "${term.dayLabel} ${term.weekdayLabel}")
        assertEquals("Przeniesione, pierwotnie pon., 28 wrz", term.statusLabel)
    }

    @Test
    fun termInProgressIsMarkedAsCurrent() = runTest(mainDispatcher) {
        val marked = openedViewModel().state.value.terms().single { it.nearestLabel != null }

        assertEquals("1:2026-09-21" to "Teraz", marked.id to marked.nearestLabel)
    }

    @Test
    fun nearestTermIsMarkedOutsideClassHours() = runTest(mainDispatcher) {
        cancel(LocalDate.of(2026, 9, 28))

        val marked = openedViewModel(now = "2026-09-21T10:00:00Z").state.value.terms()
            .single { it.nearestLabel != null }

        assertEquals("1:2026-10-05" to "Najbliższy termin", marked.id to marked.nearestLabel)
    }

    @Test
    fun screenReaderHearsThatTheTermIsNearest() = runTest(mainDispatcher) {
        val marked = openedViewModel().state.value.terms().single { it.nearestLabel != null }

        assertTrue(marked.description, marked.description.startsWith("Teraz, "))
    }

    @Test
    fun noTermIsMarkedWhenEveryTermIsPast() = runTest(mainDispatcher) {
        val terms = openedViewModel(now = "2026-11-10T08:00:00Z").state.value.terms()

        assertTrue(terms.all { it.nearestLabel == null })
    }

    @Test
    fun progressLeavesOutCancelledTerms() = runTest(mainDispatcher) {
        cancel(LocalDate.of(2026, 9, 7))
        cancel(LocalDate.of(2026, 9, 28))

        assertEquals(1f / 6f, openedViewModel().state.value.pastFraction)
    }

    @Test
    fun progressIsAbsentWhenEveryTermIsCancelled() = runTest(mainDispatcher) {
        repeat(8) { week -> cancel(LocalDate.of(2026, 9, 7).plusWeeks(week.toLong())) }

        assertNull(openedViewModel().state.value.pastFraction)
    }

    @Test
    fun headerNamesTheProgramInItsColor() = runTest(mainDispatcher) {
        val state = openedViewModel().state.value

        assertEquals("Informatyka" to "#137B71", state.courseName to state.courseColor)
    }

    @Test
    fun termsOpenedFromTheActiveSemesterOpenTheirDetails() = runTest(mainDispatcher) {
        val state = openedViewModel(semesterId = "1").state.value

        assertEquals(8 to true, state.terms().size to state.opensDetails)
    }

    @Test
    fun termsOfAnInactiveSemesterAreListedWithoutDetails() = runTest(mainDispatcher) {
        repository.setActiveSemester(2L)

        val state = openedViewModel(semesterId = "1").state.value

        assertEquals(8 to false, state.terms().size to state.opensDetails)
    }

    @Test
    fun termsOfAHiddenProgramAreListedInItsSemesterWithoutDetails() = runTest(mainDispatcher) {
        val preferences = InMemorySettingsPreferences()
        preferences.setStudyProgramHidden(1L, true)

        val state = openedViewModel(semesterId = "1", preferences = preferences).state.value

        assertEquals(8 to false, state.terms().size to state.opensDetails)
    }

    // By default the lecture of 21 September, 9:00-10:30, is in progress.
    private fun TestScope.openedViewModel(
        now: String = "2026-09-21T08:00:00Z",
        semesterId: String? = null,
        preferences: SettingsPreferences = InMemorySettingsPreferences()
    ): SubjectTermsViewModel {
        val viewModel = SubjectTermsViewModel(
            activePlanSource(repository, preferences),
            CurrentMoment(Clock.fixed(Instant.parse(now), ZoneId.of("Europe/Warsaw"))),
            ActivePlanProvider(),
            SavedStateHandle(mapOf("classId" to 1L, "semesterId" to semesterId))
        )
        backgroundScope.launch { viewModel.state.collect {} }
        advanceUntilIdle()
        return viewModel
    }

    /** Nine Tuesday terms, from 1 September to 27 October. */
    private fun addLaboratory() {
        repository.classes += repository.classes.single()
            .copy(id = 2L, type = "Laboratorium", dayOfWeek = DayOfWeek.TUESDAY)
    }

    private fun cancel(date: LocalDate) {
        repository.occurrenceChanges += change(date, OccurrenceChangeKind.CANCELLED)
    }

    private fun change(date: LocalDate, kind: OccurrenceChangeKind) = OccurrenceChangeEntity(
        id = date.toEpochDay(),
        semesterId = 1L,
        classId = 1L,
        originalDate = date,
        kind = kind,
        targetDate = null,
        newStartTime = null,
        newEndTime = null,
        newRoom = null,
        newBuilding = null,
        newTeacherName = null,
        newNote = null
    )

    private fun SubjectTermsUiState.terms() = items.filterIsInstance<SubjectTermsItem.Term>()
}
