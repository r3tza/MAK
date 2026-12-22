package dev.retza.mak.ui.semester

import androidx.lifecycle.SavedStateHandle
import dev.retza.mak.data.entity.ClassEntity
import dev.retza.mak.data.entity.Recurrence
import dev.retza.mak.data.entity.StudyProgramEntity
import dev.retza.mak.settings.InMemorySettingsPreferences
import dev.retza.mak.settings.SettingsPreferences
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.activePlanSource
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The active semester of [FakeRepository] has one class: „Programowanie”, a lecture on Mondays, 9:00-10:30. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SemesterClassesViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private val repository = FakeRepository()
    private val lecture = repository.classes.single()

    @Test
    fun classesOfOneNameShareARowInTypeOrder() = runTest(mainDispatcher) {
        repository.classes.add(
            0,
            lecture.copy(
                id = 2L,
                name = " programowanie ",
                type = "Laboratorium",
                dayOfWeek = DayOfWeek.WEDNESDAY,
                recurrence = Recurrence.A_WEEK
            )
        )

        assertEquals(
            listOf("Wykład, pon. 09:00-10:30", "Laboratorium, śr. 09:00-10:30, tydzień A"),
            shownSubjects().single().classLabels
        )
    }

    @Test
    fun subjectsFollowThePolishAlphabet() = runTest(mainDispatcher) {
        repository.classes += lecture.copy(id = 2L, name = "Łączność")
        repository.classes += lecture.copy(id = 3L, name = "Matematyka")

        assertEquals(listOf("Łączność", "Matematyka", "Programowanie"), shownSubjects().map { it.name })
    }

    @Test
    fun oneOffClassStandsLastWithItsDate() = runTest(mainDispatcher) {
        repository.classes.add(
            0,
            lecture.copy(
                id = 2L,
                type = "Egzamin",
                recurrence = Recurrence.ONCE,
                date = LocalDate.of(2026, 10, 28)
            )
        )

        assertEquals("Egzamin, 28 paź 2026, 09:00-10:30", shownSubjects().single().classLabels.last())
    }

    @Test
    fun splitSeriesWithTheSameTimeIsOneLine() = runTest(mainDispatcher) {
        split { it.copy(room = "A1") }

        assertEquals(listOf("Wykład, pon. 09:00-10:30"), shownSubjects().single().classLabels)
    }

    @Test
    fun splitSeriesWithAnotherTimeGivesThePeriods() = runTest(mainDispatcher) {
        split { it.copy(endTime = LocalTime.of(11, 0)) }

        assertEquals(
            listOf("Wykład, pon. 09:00-10:30, do 4 paź", "Wykład, pon. 09:00-11:00, od 5 paź"),
            shownSubjects().single().classLabels
        )
    }

    @Test
    fun inactiveSemesterShowsItsOwnClasses() = runTest(mainDispatcher) {
        val assignment = repository.saveStudyProgramAssignment(2L, repository.studyPrograms.single(), 2L)
        repository.classes += lecture.copy(
            id = 2L,
            semesterId = 2L,
            semesterProgramId = assignment.semesterProgramId,
            name = "Bazy danych"
        )

        assertEquals(listOf("Bazy danych"), shownSubjects(semesterId = "2").map { it.name })
    }

    @Test
    fun hiddenProgramStaysOnTheListAndIsNamed() = runTest(mainDispatcher) {
        val preferences = InMemorySettingsPreferences()
        preferences.setStudyProgramHidden(1L, true)

        assertEquals("1 przedmiot, ukryty na tym telefonie", shownState(preferences = preferences).programs.single().summary)
    }

    @Test
    fun programWithoutClassesIsNotListed() = runTest(mainDispatcher) {
        repository.saveStudyProgramAssignment(1L, StudyProgramEntity(0L, "Matematyka", "#2563EB"), 1L)

        assertEquals(listOf("Informatyka"), shownState().programs.map { it.name })
    }

    /** Splits the lecture on 5 October; [change] applies to the later part. */
    private fun split(change: (ClassEntity) -> ClassEntity) {
        val date = LocalDate.of(2026, 10, 5)
        repository.classes.clear()
        repository.classes += lecture.copy(endsBefore = date)
        repository.classes += change(lecture.copy(id = 2L, startsOn = date))
    }

    private fun TestScope.shownSubjects(semesterId: String = "1"): List<SubjectClassesUi> =
        shownState(semesterId).programs.single().subjects

    private fun TestScope.shownState(
        semesterId: String = "1",
        preferences: SettingsPreferences = InMemorySettingsPreferences()
    ): SemesterClassesUiState {
        val viewModel = SemesterClassesViewModel(
            activePlanSource(repository, preferences),
            SavedStateHandle(mapOf("semesterId" to semesterId))
        )
        backgroundScope.launch { viewModel.state.collect {} }
        advanceUntilIdle()
        return viewModel.state.value
    }
}
