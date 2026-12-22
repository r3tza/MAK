package dev.retza.mak.ui.edit

import androidx.lifecycle.SavedStateHandle
import dev.retza.mak.data.entity.OccurrenceNoteEntity
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.FakeSemesterRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.activePlanSource
import dev.retza.mak.ui.feedback.FeedbackController
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.feedback.UiFeedbackKind
import dev.retza.mak.settings.InMemorySettingsPreferences
import java.time.DayOfWeek
import java.time.LocalDate
import dev.retza.mak.sync.PlanEditTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ClassEditViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private val preferences = InMemorySettingsPreferences()

    private fun viewModel(repository: FakeRepository, savedState: SavedStateHandle = SavedStateHandle()) =
        ClassEditViewModel(FakeSemesterRepository(repository), repository, FeedbackController(), savedState, activePlanSource(repository, preferences), PlanEditTracker(CoroutineScope(UnconfinedTestDispatcher())))

    private fun recordingViewModel(repository: FakeRepository, sink: RecordingFeedbackSink) =
        ClassEditViewModel(FakeSemesterRepository(repository), repository, sink, SavedStateHandle(), activePlanSource(repository, preferences), PlanEditTracker(CoroutineScope(UnconfinedTestDispatcher())))

    @Test
    fun hiddenStudyProgramStaysAnOptionMarkedAsHidden() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        preferences.setStudyProgramHidden(1L, hidden = true)
        val viewModel = viewModel(repository)
        viewModel.openNewFromFreshPlan()
        advanceUntilIdle()

        val option = viewModel.editor.value.courseOptions.single()
        assertEquals("Informatyka", option.label)
        assertTrue(option.isHidden)
    }

    @Test
    fun newClassDraftSurvivesRecreationFromSavedState() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        val first = viewModel(repository, savedState)
        advanceUntilIdle()
        first.openNewFromFreshPlan()
        first.update { it.copy(name = "Algebra", room = "C12", teacher = "dr Nowak", startTime = "08:15") }
        first.update { it.copy(recurrence = Recurrence.A_WEEK) }
        advanceUntilIdle()

        val restored = viewModel(repository, savedState)
        advanceUntilIdle()

        val editor = restored.editor.value
        assertEquals("Algebra", editor.name)
        assertEquals("C12", editor.room)
        assertEquals("dr Nowak", editor.teacher)
        assertEquals("08:15", editor.startTime)
        assertEquals(Recurrence.A_WEEK, editor.recurrence)
        assertEquals(listOf("Informatyka"), editor.courseOptions.map { it.label }.take(1))
    }

    @Test
    fun oldDraftWithRecurrenceIdIsRestored() = runTest(mainDispatcher) {
        val savedState = SavedStateHandle(
            mapOf(
                "class_edit_draft" to true,
                "class_edit_draft.recurrenceId" to "b_week"
            )
        )
        val viewModel = viewModel(FakeRepository(), savedState)
        advanceUntilIdle()

        assertEquals(Recurrence.B_WEEK, viewModel.editor.value.recurrence)
    }

    @Test
    fun editDraftSurvivesRecreationFromSavedState() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        val first = viewModel(repository, savedState)
        advanceUntilIdle()
        first.openEditFromFreshPlan(1L)
        advanceUntilIdle()
        first.update { it.copy(name = "Programowanie obiektowe") }
        advanceUntilIdle()

        val restored = viewModel(repository, savedState)
        advanceUntilIdle()

        assertEquals("Edytuj zajęcia", restored.editor.value.title)
        assertEquals("Programowanie obiektowe", restored.editor.value.name)
    }

    @Test
    fun freshRouteOpenDoesNotExposePreviousDraftWhenClassWasDeleted() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        advanceUntilIdle()
        viewModel.update { it.copy(name = "Nieaktualny szkic") }
        repository.classes.clear()

        val opened = viewModel.openEditFromFreshPlan(1L)

        assertFalse(opened)
        assertEquals("Dodaj zajęcia", viewModel.editor.value.title)
        assertEquals("", viewModel.editor.value.name)
    }

    @Test
    fun freshRouteOpenUsesRoomDataForTheSubsequentSave() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        repository.classes[0] = repository.classes[0].copy(name = "Zmienione w Room")
        repository.saveStudyProgram(
            repository.studyPrograms.single().copy(name = "Kierunek świeży")
        )
        repository.saveCalendar(
            repository.calendars.first { it.id == 1L }.copy(startDate = LocalDate.of(2026, 10, 1))
        )

        assertTrue(viewModel.openEditFromFreshPlan(1L))
        assertEquals("Kierunek świeży", viewModel.editor.value.courseOptions.single().label)
        assertEquals("2026-10-01", viewModel.editor.value.semesterStartDate)
        viewModel.update { it.copy(name = "Zapis po odświeżeniu") }
        viewModel.save()
        advanceUntilIdle()

        assertEquals("Zapis po odświeżeniu", repository.classes.single().name)
    }

    @Test
    fun openOnceLoadsTheClassFromArguments() = runTest(mainDispatcher) {
        val viewModel = viewModel(
            FakeRepository(),
            SavedStateHandle(mapOf("classId" to "1", "date" to "2026-09-21"))
        )
        advanceUntilIdle()

        viewModel.openOnce()

        assertEquals(ClassEditOpenState.Open, viewModel.opened.value)
        assertEquals("Programowanie", viewModel.editor.value.name)
    }

    @Test
    fun openOnceKeepsARestoredDraft() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle(mapOf("classId" to "1", "date" to "2026-09-21"))
        val first = viewModel(repository, savedState)
        advanceUntilIdle()
        first.openOnce()
        first.update { it.copy(name = "Szkic po obrocie") }
        advanceUntilIdle()

        val restored = viewModel(repository, savedState)
        advanceUntilIdle()
        restored.openOnce()

        assertEquals(ClassEditOpenState.Open, restored.opened.value)
        assertEquals("Szkic po obrocie", restored.editor.value.name)
    }

    @Test
    fun openOnceForMissingClassReportsMissing() = runTest(mainDispatcher) {
        val viewModel = viewModel(
            FakeRepository(),
            SavedStateHandle(mapOf("classId" to "999", "date" to "2026-09-21"))
        )
        advanceUntilIdle()

        viewModel.openOnce()

        assertEquals(ClassEditOpenState.Missing, viewModel.opened.value)
    }

    private fun repositoryWithNoteOnMonday(): FakeRepository = FakeRepository().apply {
        occurrenceNotes += OccurrenceNoteEntity(
            id = 1L,
            semesterId = 1L,
            classId = 1L,
            occurrenceDate = LocalDate.of(2026, 9, 21),
            body = "Kolokwium"
        )
    }

    @Test
    fun editFromSelectedDateWarnsOnlyAboutLaterNotesAndSavesWithBoundary() = runTest(mainDispatcher) {
        val boundary = LocalDate.of(2026, 9, 28)
        val repository = repositoryWithNoteOnMonday().apply {
            occurrenceNotes += occurrenceNotes.single().copy(id = 2, occurrenceDate = boundary)
        }
        val savedState = SavedStateHandle(mapOf("classId" to "1", "date" to "$boundary", "fromDate" to "$boundary"))
        val first = viewModel(repository, savedState)
        first.openOnce()
        first.update { it.copy(dayLabel = "Wtorek") }
        advanceUntilIdle()

        val restored = viewModel(repository, savedState)
        restored.openOnce()
        assertEquals(boundary, restored.editor.value.editFromDate)
        restored.save()
        advanceUntilIdle()
        assertEquals(HiddenDataWarningUi(changeCount = 0, noteCount = 1), restored.editor.value.pendingHiddenData)
        assertFalse("editClassFrom" in repository.events)

        restored.confirmSaveWithHiddenData()
        advanceUntilIdle()

        val (edited, from) = checkNotNull(repository.classEditFrom)
        assertEquals(boundary, from)
        assertEquals(java.time.DayOfWeek.TUESDAY, edited.dayOfWeek)
        assertEquals(1, repository.events.count { it == "editClassFrom" })
        assertFalse("saveClass" in repository.events)
    }

    @Test
    fun editFromSelectedDateRejectsOneOffDateBeforeBoundary() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val editor = viewModel(
            repository,
            SavedStateHandle(mapOf("classId" to "1", "date" to "2026-09-28", "fromDate" to "2026-09-28"))
        )
        editor.openOnce()
        editor.selectRecurrence(Recurrence.ONCE)
        editor.update { it.copy(occurrenceDate = "2026-09-27") }

        editor.save()
        advanceUntilIdle()

        assertNotNull(editor.editor.value.errors[ClassEditField.Date])
        assertFalse("editClassFrom" in repository.events)
    }

    /** Saves the form opened from the details of the Monday 2026-09-21 and returns the closing effects. */
    private suspend fun kotlinx.coroutines.test.TestScope.effectsOfSavingFromDetails(
        fromDate: String? = null,
        repository: FakeRepository = FakeRepository(),
        edit: ClassEditViewModel.() -> Unit
    ): List<ClassEditEffect> {
        val arguments = mapOf("classId" to "1", "date" to "2026-09-21") +
            (fromDate?.let { mapOf("fromDate" to it) }.orEmpty())
        val viewModel = viewModel(repository, SavedStateHandle(arguments))
        viewModel.openOnce()
        val effects = closeEffects(viewModel)
        viewModel.edit()
        viewModel.save()
        advanceUntilIdle()
        return effects
    }

    @Test
    fun splitClosesTheDetailsBelowTheForm() = runTest(mainDispatcher) {
        val effects = effectsOfSavingFromDetails(fromDate = "2026-09-21") { update { it.copy(room = "C1") } }

        assertEquals(listOf(ClassEditEffect.CloseEditorAndDetails), effects)
    }

    @Test
    fun weekdayChangeClosesTheDetailsOfTheRemovedTerm() = runTest(mainDispatcher) {
        val effects = effectsOfSavingFromDetails { update { it.copy(dayLabel = "Wtorek") } }

        assertEquals(listOf(ClassEditEffect.CloseEditorAndDetails), effects)
    }

    @Test
    fun editThatKeepsTheTermReturnsToItsDetails() = runTest(mainDispatcher) {
        val effects = effectsOfSavingFromDetails { update { it.copy(room = "C1") } }

        assertEquals(listOf(ClassEditEffect.CloseEditor), effects)
    }

    @Test
    fun movedOneOffDateClosesTheDetailsOfTheOldDate() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val index = repository.classes.indexOfFirst { it.id == 1L }
        repository.classes[index] = repository.classes[index].copy(
            recurrence = dev.retza.mak.data.entity.Recurrence.ONCE,
            date = LocalDate.of(2026, 9, 21)
        )

        val effects = effectsOfSavingFromDetails(repository = repository) {
            update { it.copy(occurrenceDate = "2026-09-22") }
        }

        assertEquals(listOf(ClassEditEffect.CloseEditorAndDetails), effects)
    }

    @Test
    fun editHidingNoteAsksForConfirmationBeforeSaving() = runTest(mainDispatcher) {
        val repository = repositoryWithNoteOnMonday()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        advanceUntilIdle()

        viewModel.update { it.copy(dayLabel = "Wtorek") }
        viewModel.save()
        advanceUntilIdle()

        assertEquals(HiddenDataWarningUi(changeCount = 0, noteCount = 1), viewModel.editor.value.pendingHiddenData)
        assertFalse("saveClass" in repository.events)
    }

    @Test
    fun confirmingHiddenDataSavesAndKeepsNote() = runTest(mainDispatcher) {
        val repository = repositoryWithNoteOnMonday()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        advanceUntilIdle()
        viewModel.update { it.copy(dayLabel = "Wtorek") }
        viewModel.save()
        advanceUntilIdle()

        viewModel.confirmSaveWithHiddenData()
        advanceUntilIdle()

        assertEquals(1, repository.events.count { it == "saveClass" })
        assertEquals(java.time.DayOfWeek.TUESDAY, repository.classes.first { it.id == 1L }.dayOfWeek)
        assertEquals(1, repository.occurrenceNotes.size)
    }

    @Test
    fun dismissingHiddenDataKeepsFormWithoutSaving() = runTest(mainDispatcher) {
        val repository = repositoryWithNoteOnMonday()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        advanceUntilIdle()
        viewModel.update { it.copy(dayLabel = "Wtorek") }
        viewModel.save()
        advanceUntilIdle()

        viewModel.dismissHiddenData()
        advanceUntilIdle()

        assertEquals(null, viewModel.editor.value.pendingHiddenData)
        assertEquals("Wtorek", viewModel.editor.value.dayLabel)
        assertFalse("saveClass" in repository.events)
    }

    @Test
    fun changingOnlyTimeSavesWithoutWarning() = runTest(mainDispatcher) {
        val repository = repositoryWithNoteOnMonday()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        advanceUntilIdle()

        viewModel.update { it.copy(startTime = "08:00") }
        viewModel.save()
        advanceUntilIdle()

        assertEquals(null, viewModel.editor.value.pendingHiddenData)
        assertEquals(1, repository.events.count { it == "saveClass" })
    }

    @Test
    fun hiddenDataMessageInflectsCounts() {
        assertEquals(
            "Po zapisie przestaną być widoczne dane przypięte do dotychczasowych terminów: " +
                "2 zmiany terminów i 5 notatek. Dane zostaną zachowane i wrócą, jeśli przywrócisz poprzedni termin.",
            hiddenDataMessage(HiddenDataWarningUi(changeCount = 2, noteCount = 5))
        )
        assertTrue(hiddenDataMessage(HiddenDataWarningUi(changeCount = 0, noteCount = 1)).contains(": 1 notatka."))
        assertTrue(hiddenDataMessage(HiddenDataWarningUi(changeCount = 12, noteCount = 0)).contains(": 12 zmian terminów."))
    }

    @Test
    fun openNewUsesWeeklyRecurrence() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.openNewFromFreshPlan()

        val editor = viewModel.editor.value
        assertEquals("Dodaj zajęcia", editor.title)
        assertEquals(Recurrence.EVERY_WEEK, editor.recurrence)
        assertEquals("", editor.occurrenceDate)
        assertEquals(listOf("Informatyka"), editor.courseOptions.map { it.label })
        assertEquals("2026-09-01", editor.semesterStartDate)
        assertEquals("2026-10-31", editor.semesterEndDate)
    }

    @Test
    fun openNewOneOffSetsDateAndRecurrence() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))

        val editor = viewModel.editor.value
        assertEquals(Recurrence.ONCE, editor.recurrence)
        assertEquals("2026-09-25", editor.occurrenceDate)
    }

    @Test
    fun openEditLoadsBaseClass() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.openEditFromFreshPlan(1L)

        val editor = viewModel.editor.value
        assertEquals("Edytuj zajęcia", editor.title)
        assertEquals("Programowanie", editor.name)
        assertEquals("Informatyka", editor.courseName)
        assertEquals("Poniedziałek", editor.dayLabel)
        assertEquals("09:00", editor.startTime)
        assertEquals("10:30", editor.endTime)
        assertEquals("L204", editor.room)
        assertEquals("Wspólna", editor.note)
    }

    @Test
    fun openEditWaitsForFirstSemesterDataEmission() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.occurrenceDataGate = kotlinx.coroutines.CompletableDeferred()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        val opening = launch { viewModel.openEditFromFreshPlan(1L) }
        advanceUntilIdle()
        assertEquals("", viewModel.editor.value.name)

        repository.occurrenceDataGate?.complete(Unit)
        opening.join()

        assertEquals("Edytuj zajęcia", viewModel.editor.value.title)
        assertEquals("Programowanie", viewModel.editor.value.name)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.closeEffects(viewModel: ClassEditViewModel): List<ClassEditEffect> {
        val effects = mutableListOf<ClassEditEffect>()
        backgroundScope.launch(mainDispatcher) { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()
        return effects
    }

    @Test
    fun closingUntouchedNewFormOrOneWithOnlySpacesInNameAsksNothing() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        val effects = closeEffects(viewModel)

        viewModel.requestClose()
        viewModel.update { it.copy(name = "   ") }
        viewModel.requestClose()
        advanceUntilIdle()

        assertFalse(viewModel.editor.value.showDiscardConfirmation)
        assertEquals(listOf(ClassEditEffect.CloseEditor, ClassEditEffect.CloseEditor), effects)
    }

    @Test
    fun closingNewFormWithTypedNameAsksBeforeDiscarding() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        val effects = closeEffects(viewModel)
        viewModel.update { it.copy(name = "A") }

        viewModel.requestClose()
        advanceUntilIdle()

        assertTrue(viewModel.editor.value.showDiscardConfirmation)
        assertTrue(effects.isEmpty())

        viewModel.dismissDiscard()
        assertFalse(viewModel.editor.value.showDiscardConfirmation)
        viewModel.requestClose()
        viewModel.confirmDiscard()
        advanceUntilIdle()
        assertFalse(viewModel.editor.value.showDiscardConfirmation)
        assertEquals(listOf(ClassEditEffect.CloseEditor), effects)
    }

    @Test
    fun closingEditedFormWithoutChangesOrWithRestoredValueAsksNothing() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        val effects = closeEffects(viewModel)
        val originalRoom = viewModel.editor.value.room

        viewModel.requestClose()
        viewModel.update { it.copy(room = "Z999") }
        viewModel.update { it.copy(room = originalRoom) }
        viewModel.requestClose()
        advanceUntilIdle()

        assertFalse(viewModel.editor.value.showDiscardConfirmation)
        assertEquals(2, effects.size)
    }

    @Test
    fun closingUntouchedOneOffFormAsksNothing() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))
        val effects = closeEffects(viewModel)

        viewModel.requestClose()
        advanceUntilIdle()

        assertFalse(viewModel.editor.value.showDiscardConfirmation)
        assertEquals(listOf(ClassEditEffect.CloseEditor), effects)
    }

    @Test
    fun typedChangeStillAsksAfterRecreationFromSavedState() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        val first = viewModel(repository, savedState)
        advanceUntilIdle()
        first.openNewFromFreshPlan()
        first.update { it.copy(name = "Algebra") }
        advanceUntilIdle()

        val restored = viewModel(repository, savedState)
        advanceUntilIdle()
        restored.requestClose()

        assertTrue(restored.editor.value.showDiscardConfirmation)
    }

    @Test
    fun saveRejectsInvalidTime() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Wykład",
                dayLabel = "Poniedziałek",
                startTime = "11:00",
                endTime = "10:30"
            )
        }
        advanceUntilIdle()

        val effects = mutableListOf<ClassEditEffect>()
        backgroundScope.launch(mainDispatcher) { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertNotNull(viewModel.editor.value.errors[ClassEditField.EndTime])
        assertEquals(1, repository.classes.size)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun saveRejectsOneOffDateOutsideCalendar() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 12, 1))
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Wykład",
                dayLabel = "Wtorek",
                startTime = "12:00",
                endTime = "13:30"
            )
        }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertNotNull(viewModel.editor.value.errors[ClassEditField.Date])
        assertEquals(1, repository.classes.size)
    }

    @Test
    fun examAndCreditTestAreAlwaysOfferedBeforeOther() {
        assertEquals(
            listOf("Wykład", "Ćwiczenia", "Laboratorium", "Projekt", "Seminarium", "Egzamin", "Zaliczenie", "Inne"),
            classTypeOptions
        )
    }

    @Test
    fun choosingExamSwitchesToOneOffAndAnotherTypeRestoresRecurrence() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        advanceUntilIdle()
        viewModel.selectRecurrence(Recurrence.A_WEEK)
        viewModel.selectType("Wykład")

        viewModel.selectType("Egzamin")
        assertEquals(Recurrence.ONCE, viewModel.editor.value.recurrence)
        viewModel.selectType("Zaliczenie")
        assertEquals(Recurrence.ONCE, viewModel.editor.value.recurrence)
        viewModel.selectType("Projekt")

        assertEquals("Projekt", viewModel.editor.value.type)
        assertEquals(Recurrence.A_WEEK, viewModel.editor.value.recurrence)
    }

    @Test
    fun examChosenForOneOffClassKeepsOneOffAfterAnotherType() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))
        advanceUntilIdle()

        viewModel.selectType("Egzamin")
        viewModel.selectType("Inne")

        assertEquals(Recurrence.ONCE, viewModel.editor.value.recurrence)
    }

    @Test
    fun saveRejectsExamTypeForRecurringClass() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Egzamin",
                dayLabel = "Piątek",
                startTime = "12:00",
                endTime = "13:30",
                recurrence = Recurrence.EVERY_WEEK
            )
        }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            "Egzamin może być tylko zajęciami jednorazowymi.",
            viewModel.editor.value.errors[ClassEditField.Type]?.message
        )
        assertEquals(1, repository.classes.size)
    }

    @Test
    fun saveAcceptsExamTypeForOneOffClass() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Egzamin",
                dayLabel = "Piątek",
                startTime = "12:00",
                endTime = "13:30"
            )
        }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(2, repository.classes.size)
        assertEquals("Egzamin", repository.classes.last().type)
    }

    @Test
    fun oneOffClassTakesWeekdayFromDateWithoutDayField() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        // 2026-09-25 is a Friday; the stale "Poniedziałek" must not be saved.
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))
        viewModel.update {
            it.copy(name = "Analiza", semesterProgramId = 1L, type = "Egzamin", dayLabel = "Poniedziałek", startTime = "12:00", endTime = "13:30")
        }
        viewModel.update { it.copy(dayLabel = "") }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(2, repository.classes.size)
        assertEquals(DayOfWeek.FRIDAY, repository.classes.last().dayOfWeek)
    }

    @Test
    fun leavingOneOffRecurrenceSetsWeekdayFromDate() = runTest(mainDispatcher) {
        val viewModel = viewModel(FakeRepository())
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan(LocalDate.of(2026, 9, 25))
        advanceUntilIdle()

        viewModel.selectRecurrence(Recurrence.A_WEEK)

        assertEquals(Recurrence.A_WEEK, viewModel.editor.value.recurrence)
        assertEquals("Piątek", viewModel.editor.value.dayLabel)
    }

    @Test
    fun invalidCourseSelectionDoesNotInsert() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        viewModel.update {
            it.copy(
                name = "Analiza",
                type = "Wykład",
                dayLabel = "Poniedziałek",
                startTime = "10:00",
                endTime = "11:30"
            )
        }
        viewModel.selectCourse(999L)
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertFalse("saveClass" in repository.events)
        assertEquals(1, repository.classes.size)
    }

    @Test
    fun savePersistsNewClassResetsEditorAndPublishesAddedMessage() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val sink = RecordingFeedbackSink()
        val viewModel = recordingViewModel(repository, sink)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Wykład",
                dayLabel = "Poniedziałek",
                startTime = "12:00",
                endTime = "13:30"
            )
        }
        advanceUntilIdle()

        val effects = mutableListOf<ClassEditEffect>()
        backgroundScope.launch(mainDispatcher) { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(2, repository.classes.size)
        assertEquals("Analiza", repository.classes.last().name)
        assertEquals("Dodaj zajęcia", viewModel.editor.value.title)
        assertEquals("", viewModel.editor.value.name)
        assertEquals(listOf(ClassEditEffect.CloseEditor), effects)
        assertEquals(listOf(UiFeedback("Dodano zajęcia", UiFeedbackKind.Success)), sink.published)
    }

    @Test
    fun saveRunsOnceAndEmitsCloseEffectOnce() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Wykład",
                dayLabel = "Poniedziałek",
                startTime = "12:00",
                endTime = "13:30"
            )
        }
        advanceUntilIdle()

        val effects = mutableListOf<ClassEditEffect>()
        backgroundScope.launch(mainDispatcher) { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        repository.saveGate = CompletableDeferred()
        viewModel.save()
        viewModel.save()
        advanceUntilIdle()
        repository.saveGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.events.count { it == "saveClass" })
        assertEquals(listOf(ClassEditEffect.CloseEditor), effects)
        assertFalse(viewModel.editor.value.isSaving)
    }

    @Test
    fun saveEditPublishesUpdatedMessage() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val sink = RecordingFeedbackSink()
        val viewModel = recordingViewModel(repository, sink)
        advanceUntilIdle()
        viewModel.openEditFromFreshPlan(1L)
        advanceUntilIdle()
        viewModel.update { it.copy(name = "Programowanie zaawansowane") }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            listOf(UiFeedback("Zapisano zmiany zajęć", UiFeedbackKind.Success)),
            sink.published
        )
        assertEquals("Programowanie zaawansowane", repository.classes.single().name)
    }

    @Test
    fun selectCourseUsesAssignmentCalendarDates() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val result = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(
                name = "Fizyka",
                color = "#000000"
            ),
            sourceCalendarId = 1L
        )
        repository.saveCalendar(
            repository.calendars.first { it.id == result.academicCalendarId }
                .copy(endDate = LocalDate.of(2026, 12, 20))
        )
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        advanceUntilIdle()

        viewModel.selectCourse(result.semesterProgramId)
        advanceUntilIdle()

        assertEquals("2026-12-20", viewModel.editor.value.semesterEndDate)
    }

    @Test
    fun openEditUsesAssignmentCalendarDates() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val result = repository.addSeparatedSemesterProgram(
            semesterId = 1L,
            studyProgram = dev.retza.mak.data.entity.StudyProgramEntity(
                name = "Fizyka",
                color = "#000000"
            ),
            sourceCalendarId = 1L
        )
        repository.saveCalendar(
            repository.calendars.first { it.id == result.academicCalendarId }
                .copy(endDate = LocalDate.of(2026, 12, 20))
        )
        repository.classes += repository.classes.single().copy(
            id = 2L,
            semesterProgramId = result.semesterProgramId,
            name = "Fizyka zajęcia"
        )
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.openEditFromFreshPlan(2L)
        advanceUntilIdle()

        assertEquals("2026-12-20", viewModel.editor.value.semesterEndDate)
    }

    @Test
    fun saveKeepsSelectedAssignmentWhenProgramNamesMatch() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val secondProgramId = repository.saveStudyProgram(
            dev.retza.mak.data.entity.StudyProgramEntity(name = "Informatyka", color = "#222222")
        )
        val secondAssignmentId = repository.saveSemesterProgram(
            dev.retza.mak.data.entity.SemesterProgramEntity(
                semesterId = 1L,
                studyProgramId = secondProgramId,
                academicCalendarId = 1L
            )
        )
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        val secondOption = viewModel.editor.value.courseOptions.first {
            it.id == secondAssignmentId
        }
        assertEquals("Informatyka", secondOption.label)
        viewModel.selectCourse(secondOption.id)
        viewModel.update {
            it.copy(
                name = "Analiza",
                type = "Wykład",
                dayLabel = "Poniedziałek",
                startTime = "12:00",
                endTime = "13:30"
            )
        }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(secondAssignmentId, repository.classes.last().semesterProgramId)
    }

    @Test
    fun validationDoesNotPublishFeedback() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val sink = RecordingFeedbackSink()
        val viewModel = recordingViewModel(repository, sink)
        advanceUntilIdle()
        viewModel.openNewFromFreshPlan()
        viewModel.update {
            it.copy(
                name = "Analiza",
                semesterProgramId = 1L,
                type = "Wykład",
                dayLabel = "Poniedziałek",
                startTime = "11:00",
                endTime = "10:30"
            )
        }
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertNotNull(viewModel.editor.value.errors[ClassEditField.EndTime])
        assertTrue(sink.published.isEmpty())
    }
}

private class RecordingFeedbackSink : FeedbackSink {
    val published = mutableListOf<UiFeedback>()

    override fun publish(feedback: UiFeedback) {
        published += feedback
    }
}
