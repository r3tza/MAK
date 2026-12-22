package dev.retza.mak.ui.edit

import androidx.lifecycle.SavedStateHandle
import dev.retza.mak.data.entity.Recurrence as RecurrenceEntity
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.sync.PlanEditTracker
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.FakeSemesterRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.activePlanSource
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.feedback.UiFeedbackKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ClassBatchViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private val repository = FakeRepository()
    private val published = mutableListOf<UiFeedback>()

    private suspend fun openViewModel(savedState: SavedStateHandle = SavedStateHandle()): ClassBatchViewModel =
        ClassBatchViewModel(
            FakeSemesterRepository(repository),
            repository,
            object : FeedbackSink {
                override fun publish(feedback: UiFeedback) {
                    published += feedback
                }
            },
            savedState,
            activePlanSource(repository),
            PlanEditTracker(CoroutineScope(UnconfinedTestDispatcher()))
        ).also { it.openOnce() }

    private fun TestScope.collectEffects(viewModel: ClassBatchViewModel): List<ClassBatchEffect> {
        val effects = mutableListOf<ClassBatchEffect>()
        backgroundScope.launch(mainDispatcher) { viewModel.effects.collect { effects += it } }
        return effects
    }

    private fun ClassBatchViewModel.fill(name: String, type: String = "Wykład", start: String = "08:00", end: String = "09:30") =
        update { it.copy(name = name, type = type, dayLabel = "Wtorek", startTime = start, endTime = end) }

    private fun ClassBatchViewModel.add(name: String, start: String = "08:00", end: String = "09:30") {
        fill(name, start = start, end = end)
        submitForm()
    }

    @Test
    fun screenClosesWithoutAnActiveSemester() = runTest(mainDispatcher) {
        repository.clearSemesters()

        assertEquals(ClassEditOpenState.Missing, openViewModel().opened.value)
    }

    @Test
    fun addingClearsTheClassAndKeepsTypeDayProgramAndRecurrence() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.fill("Algebra")
        viewModel.update {
            it.copy(recurrence = Recurrence.A_WEEK, room = "C12", teacher = "dr Nowak", building = "C", group = "2")
        }

        viewModel.submitForm()

        assertEquals(
            ClassBatchForm(
                semesterProgramId = 1L,
                recurrence = Recurrence.A_WEEK,
                type = "Wykład",
                dayLabel = "Wtorek"
            ),
            viewModel.state.value.form
        )
        val row = viewModel.state.value.rows.single()
        assertEquals("Wtorek, 08:00-09:30", row.termLabel)
        assertEquals("Wykład, C12", row.detailsLabel)
        assertEquals("Informatyka, Tydzień A", row.programLabel)
    }

    @Test
    fun invalidFormIsNotAddedAndShowsErrors() = runTest(mainDispatcher) {
        val viewModel = openViewModel()

        viewModel.submitForm()

        assertTrue(viewModel.state.value.rows.isEmpty())
        assertEquals(
            setOf(
                ClassEditField.Name, ClassEditField.Type, ClassEditField.Day,
                ClassEditField.StartTime, ClassEditField.EndTime
            ),
            viewModel.state.value.errors.keys
        )
    }

    @Test
    fun rowsAreOrderedByDayThenStartWithOneOffClassesLast() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Późne", start = "12:00", end = "13:30")
        viewModel.add("Wczesne")
        viewModel.fill("Poniedziałkowe", start = "16:00", end = "17:30")
        viewModel.update { it.copy(dayLabel = "Poniedziałek") }
        viewModel.submitForm()
        viewModel.fill("Egzamin z algebry", type = "Egzamin")
        viewModel.update { it.copy(date = "2026-10-05") }
        viewModel.submitForm()

        assertEquals(
            listOf("Poniedziałkowe", "Wczesne", "Późne", "Egzamin z algebry"),
            viewModel.state.value.rows.map { it.name }
        )
    }

    @Test
    fun classesKeepTheRecurrenceTheyWereAddedWith() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.update { it.copy(recurrence = Recurrence.A_WEEK) }
        viewModel.add("Algebra")
        viewModel.update { it.copy(recurrence = Recurrence.B_WEEK) }
        viewModel.add("Fizyka")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            listOf("Algebra" to RecurrenceEntity.A_WEEK, "Fizyka" to RecurrenceEntity.B_WEEK),
            repository.classes.drop(1).map { it.name to it.recurrence }
        )
    }

    @Test
    fun savedEditReplacesTheRowAndBringsTheSetAsideFormBack() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        viewModel.update { it.copy(name = "Fizyka", recurrence = Recurrence.B_WEEK) }
        val setAside = viewModel.state.value.form
        viewModel.startEdit(viewModel.state.value.rows.single().id)
        assertEquals("Algebra", viewModel.state.value.form.name)
        assertEquals(Recurrence.EVERY_WEEK, viewModel.state.value.form.recurrence)
        assertTrue(viewModel.state.value.isEditing)

        viewModel.update { it.copy(name = "Algebra liniowa") }
        viewModel.submitForm()

        assertEquals(listOf("Algebra liniowa"), viewModel.state.value.rows.map { it.name })
        assertEquals(setAside, viewModel.state.value.form)
        assertFalse(viewModel.state.value.isEditing)
    }

    @Test
    fun cancelledEditKeepsTheRowAndBringsTheSetAsideFormBack() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        viewModel.update { it.copy(name = "Fizyka") }
        viewModel.startEdit(viewModel.state.value.rows.single().id)
        viewModel.update { it.copy(name = "Inna") }

        viewModel.cancelEdit()

        assertEquals(listOf("Algebra"), viewModel.state.value.rows.map { it.name })
        assertEquals("Fizyka", viewModel.state.value.form.name)
    }

    @Test
    fun removingTheEditedRowEndsTheEdit() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        viewModel.update { it.copy(name = "Fizyka") }
        val id = viewModel.state.value.rows.single().id
        viewModel.startEdit(id)

        viewModel.requestRemoval(id)
        viewModel.confirmRemoval()

        assertTrue(viewModel.state.value.rows.isEmpty())
        assertNull(viewModel.state.value.rowToRemove)
        assertEquals("Fizyka", viewModel.state.value.form.name)
    }

    @Test
    fun listIsNotSavedDuringAnEdit() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        viewModel.startEdit(viewModel.state.value.rows.single().id)

        viewModel.save()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.showNotAddedConfirmation)
        assertFalse("saveNewClasses" in repository.events)
    }

    @Test
    fun savePassesTrimmedRecordsClearsTheDraftAndCloses() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        val effects = collectEffects(viewModel)
        viewModel.fill(" Algebra ")
        viewModel.update { it.copy(room = " C12 ", teacher = " dr Nowak ", building = " ", group = " 2 ") }
        viewModel.submitForm()
        viewModel.add("Fizyka", start = "10:00", end = "11:30")

        viewModel.save()
        advanceUntilIdle()

        val (algebra, physics) = repository.classes.drop(1)
        assertEquals("Algebra", algebra.name)
        assertEquals("C12", algebra.room)
        assertEquals("dr Nowak", algebra.teacherName)
        assertNull(algebra.building)
        assertEquals("2", algebra.group)
        assertEquals(DayOfWeek.TUESDAY, algebra.dayOfWeek)
        assertEquals(LocalTime.of(10, 0), physics.startTime)
        assertEquals(listOf(UiFeedback("Dodano 2 zajęcia", UiFeedbackKind.Success)), published)
        assertEquals(ClassBatchEffect.Saved, effects.last())
        assertTrue(viewModel.state.value.rows.isEmpty())
    }

    @Test
    fun saveErrorKeepsTheList() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        repository.failSaves = true

        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf("Algebra"), viewModel.state.value.rows.map { it.name })
        assertFalse(viewModel.state.value.isSaving)
        assertEquals(listOf(UiFeedback("Nie udało się zapisać zajęć.", UiFeedbackKind.Error)), published)
    }

    @Test
    fun doubleTapSavesOnce() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        repository.saveGate = CompletableDeferred()

        viewModel.save()
        viewModel.save()
        repository.saveGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.events.count { it == "saveNewClasses" })
    }

    @Test
    fun typedButNotAddedDataAsksBeforeSaving() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.add("Algebra")
        viewModel.update { it.copy(room = "C12") }

        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.showNotAddedConfirmation)
        assertFalse("saveNewClasses" in repository.events)

        viewModel.confirmSaveWithoutForm()
        advanceUntilIdle()

        assertEquals(listOf("Algebra"), repository.classes.drop(1).map { it.name })
    }

    @Test
    fun leavingAsksWithAList() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        val effects = collectEffects(viewModel)
        viewModel.add("Algebra")

        viewModel.requestClose()

        assertTrue(viewModel.state.value.showDiscardConfirmation)
        assertFalse(ClassBatchEffect.Close in effects)
    }

    @Test
    fun leavingAnEmptyScreenClosesAtOnce() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        val effects = collectEffects(viewModel)

        viewModel.requestClose()

        assertFalse(viewModel.state.value.showDiscardConfirmation)
        assertEquals(listOf<ClassBatchEffect>(ClassBatchEffect.Close), effects)
    }

    @Test
    fun wholeDraftIsRestoredFromSavedState() = runTest(mainDispatcher) {
        val savedState = SavedStateHandle()
        val first = openViewModel(savedState)
        first.add("Algebra")
        first.update { it.copy(name = "Fizyka", recurrence = Recurrence.B_WEEK) }
        first.startEdit(first.state.value.rows.single().id)
        first.update { it.copy(room = "C12") }

        val restored = openViewModel(savedState)

        assertEquals(first.state.value, restored.state.value)
        restored.cancelEdit()
        assertEquals("Fizyka", restored.state.value.form.name)
        assertEquals(Recurrence.B_WEEK, restored.state.value.form.recurrence)
    }

    @Test
    fun unreadableDraftStartsEmpty() = runTest(mainDispatcher) {
        val viewModel = openViewModel(SavedStateHandle(mapOf("class_batch_draft" to "{broken")))

        assertEquals(ClassBatchForm(semesterProgramId = 1L), viewModel.state.value.form)
        assertTrue(viewModel.state.value.rows.isEmpty())
    }

    @Test
    fun oneOffClassTakesItsWeekdayFromTheDate() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.fill("Warsztaty", type = "Inne")
        viewModel.update { it.copy(recurrence = Recurrence.ONCE, date = "2026-10-08") }
        viewModel.submitForm()

        viewModel.save()
        advanceUntilIdle()

        val saved = repository.classes.last()
        assertEquals(DayOfWeek.THURSDAY, saved.dayOfWeek)
        assertEquals(LocalDate.of(2026, 10, 8), saved.date)
    }

    @Test
    fun examIsOneOffAndTheNextLectureKeepsTheSharedRecurrence() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.update { it.copy(recurrence = Recurrence.A_WEEK) }
        viewModel.fill("Algebra", type = "Egzamin")
        viewModel.update { it.copy(date = "2026-10-08") }
        viewModel.submitForm()
        viewModel.add("Fizyka")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            listOf(RecurrenceEntity.A_WEEK, RecurrenceEntity.ONCE),
            repository.classes.drop(1).sortedByDescending { it.name }.map { it.recurrence }
        )
    }

    @Test
    fun leavingAnExamTypeTakesTheWeekdayFromItsDate() = runTest(mainDispatcher) {
        val viewModel = openViewModel()
        viewModel.update { it.copy(type = "Egzamin", date = "2026-10-08") }

        viewModel.update { it.copy(type = "Wykład") }

        assertEquals("Czwartek", viewModel.state.value.form.dayLabel)
    }
}
