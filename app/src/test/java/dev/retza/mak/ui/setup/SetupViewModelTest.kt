package dev.retza.mak.ui.setup

import androidx.lifecycle.SavedStateHandle
import dev.retza.mak.data.entity.StudyProgramEntity
import dev.retza.mak.domain.WeekType
import dev.retza.mak.ui.FakeRepository
import dev.retza.mak.ui.FakeSemesterRepository
import dev.retza.mak.ui.MainDispatcherRule
import dev.retza.mak.ui.feedback.FeedbackController
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import dev.retza.mak.sync.PlanEditTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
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
class SetupViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    // Inside the calendar used by fillValidSemester, so a new semester is activated by default.
    private val insideSemester = Clock.fixed(Instant.parse("2026-09-15T10:00:00Z"), ZoneOffset.UTC)

    private fun viewModel(
        repository: FakeRepository,
        sink: FeedbackSink = FeedbackController(),
        clock: Clock = insideSemester,
        savedState: SavedStateHandle = SavedStateHandle()
    ) = SetupViewModel(FakeSemesterRepository(repository), sink, clock, PlanEditTracker(CoroutineScope(UnconfinedTestDispatcher())), savedState)

    private fun SetupViewModel.fillValidSemester() {
        update { it.copy(semesterName = "Nowy", startDate = "2026-09-01", endDate = "2026-10-01") }
    }

    @Test
    fun invalidSemesterFormShowsErrorsWithoutAdvancing() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.update {
            it.copy(semesterName = "  ", startDate = "2026-09-01", endDate = "2026-08-01")
        }

        viewModel.next()
        advanceUntilIdle()

        assertTrue(repository.events.isEmpty())
        assertTrue(viewModel.setup.value.errors.isNotEmpty())
        assertEquals(SetupStep.Semester, viewModel.setup.value.step)
    }

    @Test
    fun semesterStepOnlyValidatesAndAdvances() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()

        viewModel.next()
        advanceUntilIdle()

        assertTrue(repository.events.isEmpty())
        assertEquals(SetupStep.Course, viewModel.setup.value.step)
    }

    @Test
    fun blankCourseNameShowsErrorWithoutWriting() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()

        viewModel.next()
        advanceUntilIdle()

        assertTrue(repository.events.isEmpty())
        assertTrue(viewModel.setup.value.errors.containsKey(SetupField.CourseName))
        assertEquals(SetupStep.Course, viewModel.setup.value.step)
    }

    @Test
    fun saveConfigurationWritesSemesterAndCourseTogether() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka", courseColor = "#123456") }

        viewModel.next()
        advanceUntilIdle()

        val semester = repository.lastSetupSemester
        val course = repository.lastSetupStudyProgram
        assertEquals(1, repository.events.count { it == "saveSetupConfiguration" })
        assertEquals("Nowy", semester?.name)
        assertTrue(semester?.isActive == true)
        assertEquals("Informatyka", course?.name)
        assertEquals(semester?.id, repository.lastSetupCalendar?.semesterId)
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
    }

    @Test
    fun doubleClickRunsOneTransactionAndOneFeedback() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.saveGate = CompletableDeferred()
        val sink = RecordingFeedbackSink()
        val viewModel = viewModel(repository, sink)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }

        viewModel.next()
        viewModel.next()
        advanceUntilIdle()
        assertTrue(viewModel.setup.value.isSaving)

        repository.saveGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.events.count { it == "saveSetupConfiguration" })
        assertEquals(1, sink.published.size)
        assertFalse(viewModel.setup.value.isSaving)
    }

    @Test
    fun backAndResaveUpdatesExistingRecordsWithoutDuplicates() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }
        viewModel.next()
        advanceUntilIdle()
        val firstSemester = repository.lastSetupSemester?.id
        val firstCourse = repository.lastSetupStudyProgram?.id

        viewModel.back()
        viewModel.next()
        advanceUntilIdle()

        assertEquals(2, repository.events.count { it == "saveSetupConfiguration" })
        assertEquals(firstSemester, repository.lastSetupSemester?.id)
        assertEquals(firstCourse, repository.lastSetupStudyProgram?.id)
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
    }

    @Test
    fun existingProgramIsAssignedWithoutCreatingNewRecord() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val existing = repository.studyPrograms.first()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()

        viewModel.selectProgramMode(SetupProgramMode.Existing)
        viewModel.selectProgram(existing.id)
        viewModel.next()
        advanceUntilIdle()

        assertEquals(existing.id, repository.lastSetupStudyProgram?.id)
        assertEquals(existing.name, repository.lastSetupStudyProgram?.name)
        assertEquals(existing.color, repository.lastSetupStudyProgram?.color)
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
    }

    @Test
    fun existingModeWithoutSelectionShowsErrorWithoutWriting() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()

        viewModel.selectProgramMode(SetupProgramMode.Existing)
        viewModel.next()
        advanceUntilIdle()

        assertTrue(repository.events.isEmpty())
        assertTrue(viewModel.setup.value.errors.containsKey(SetupField.CourseProgram))
        assertEquals(SetupStep.Course, viewModel.setup.value.step)
    }

    @Test
    fun programChoiceIsLockedAfterSaveSoBackDoesNotRenameSharedProgram() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val existing = repository.studyPrograms.first()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.selectProgramMode(SetupProgramMode.Existing)
        viewModel.selectProgram(existing.id)
        viewModel.next()
        advanceUntilIdle()

        viewModel.back()
        viewModel.selectProgramMode(SetupProgramMode.New)
        viewModel.update { it.copy(courseName = "Inna nazwa") }
        viewModel.next()
        advanceUntilIdle()

        assertTrue(viewModel.setup.value.isProgramChoiceLocked)
        assertEquals(SetupProgramMode.Existing, viewModel.setup.value.programMode)
        assertEquals(existing.id, repository.lastSetupStudyProgram?.id)
        assertEquals(existing.name, repository.lastSetupStudyProgram?.name)
    }

    @Test
    fun wizardListsExistingProgramsAndStartsInNewMode() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        val state = viewModel.setup.value
        assertEquals(repository.studyPrograms.map { it.id }, state.programOptions.map { it.id })
        assertEquals(SetupProgramMode.New, state.programMode)
    }

    @Test
    fun validationDoesNotPublishFeedback() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val sink = RecordingFeedbackSink()
        val viewModel = viewModel(repository, sink)

        viewModel.next()
        advanceUntilIdle()
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.next()
        advanceUntilIdle()

        assertTrue(sink.published.isEmpty())
    }

    @Test
    fun successfulSavePublishesSingleMessage() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val sink = RecordingFeedbackSink()
        val viewModel = viewModel(repository, sink)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }

        viewModel.next()
        advanceUntilIdle()

        assertEquals(listOf("Utworzono semestr i kierunek"), sink.published.map { it.message })
    }

    @Test
    fun semesterStartingLaterIsSavedInactiveWhenAnotherIsActive() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val previousActive = repository.activeSemesterId
        val sink = RecordingFeedbackSink()
        val before = Clock.fixed(Instant.parse("2026-08-20T10:00:00Z"), ZoneOffset.UTC)
        val viewModel = viewModel(repository, sink, before)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }

        viewModel.next()
        advanceUntilIdle()

        assertEquals(false, repository.lastSetupActivate)
        assertEquals(previousActive, repository.activeSemesterId)
        assertFalse(viewModel.setup.value.isSemesterActive)
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
        assertEquals(
            listOf("Utworzono semestr i kierunek. Aktywny semestr się nie zmienił."),
            sink.published.map { it.message }
        )
    }

    @Test
    fun semesterCoveringTodayIsActivated() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }

        viewModel.next()
        advanceUntilIdle()

        assertEquals(true, repository.lastSetupActivate)
        assertEquals(repository.lastSetupSemester?.id, repository.activeSemesterId)
        assertTrue(viewModel.setup.value.isSemesterActive)
    }

    @Test
    fun activateAndAddClassActivatesSavedSemesterThenOpensEditor() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val before = Clock.fixed(Instant.parse("2026-08-20T10:00:00Z"), ZoneOffset.UTC)
        val viewModel = viewModel(repository, clock = before)
        val effects = mutableListOf<SetupEffect>()
        backgroundScope.launch { viewModel.effects.collect { effects += it } }
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }
        viewModel.next()
        advanceUntilIdle()
        val activations = repository.setActiveCount

        viewModel.activateAndAddClass()
        advanceUntilIdle()

        assertEquals(activations + 1, repository.setActiveCount)
        assertTrue(viewModel.setup.value.isSemesterActive)
        assertEquals(listOf(SetupEffect.OpenNewClassEditor), effects)
    }

    @Test
    fun finishAndReturnToSettingsEmitOneEffect() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        val effects = mutableListOf<SetupEffect>()
        backgroundScope.launch { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()

        viewModel.finish()
        advanceUntilIdle()
        viewModel.addClass()
        advanceUntilIdle()
        viewModel.returnToSettings()
        advanceUntilIdle()

        assertEquals(
            listOf(
                SetupEffect.FinishToToday,
                SetupEffect.OpenNewClassEditor,
                SetupEffect.ReturnToSettings
            ),
            effects
        )
        assertEquals(SetupWizardUiState(), viewModel.setup.value.copy(programOptions = emptyList()))
    }

    @Test
    fun openOnceResumesActiveSemesterWithoutProgramsAtCourseStep() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        // The second semester has a calendar and no programs yet; the first one has a program.
        repository.setActiveSemester(repository.secondSemester.id)
        val viewModel = viewModel(repository, savedState = SavedStateHandle(mapOf("resume" to true)))

        viewModel.openOnce()

        val state = viewModel.setup.value
        assertEquals(SetupStep.Course, state.step)
        assertEquals("Semestr drugi", state.semesterName)
        assertEquals("2027-02-01", state.startDate)
        assertEquals("2027-06-30", state.endDate)
        assertEquals(WeekType.B, state.firstWeek)

        viewModel.update { it.copy(courseName = "Nowy kierunek") }
        viewModel.next()
        advanceUntilIdle()

        assertEquals(repository.secondSemester.id, repository.lastSetupSemester?.id)
        assertEquals(1, repository.events.count { it == "saveSetupConfiguration" })
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
    }

    /** A wizard that saved its semester; [savedState] is what outlives the process. */
    private suspend fun kotlinx.coroutines.test.TestScope.savedWizard(
        repository: FakeRepository,
        savedState: SavedStateHandle,
        edit: SetupViewModel.() -> Unit = { update { it.copy(courseName = "Fizyka", courseColor = "#123456") } }
    ): SetupViewModel {
        val viewModel = viewModel(repository, savedState = savedState)
        viewModel.openOnce()
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.edit()
        viewModel.next()
        advanceUntilIdle()
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
        return viewModel
    }

    private suspend fun kotlinx.coroutines.test.TestScope.recreated(
        repository: FakeRepository,
        savedState: SavedStateHandle
    ): SetupViewModel = viewModel(repository, savedState = savedState).also {
        it.openOnce()
        advanceUntilIdle()
    }

    @Test
    fun recreatedWizardReturnsToClassesOfItsSavedSemester() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        savedWizard(repository, savedState)

        val state = recreated(repository, savedState).setup.value

        assertEquals(SetupStep.Classes, state.step)
        assertEquals("Nowy", state.semesterName)
        assertEquals("2026-09-01", state.startDate)
        assertEquals("2026-10-01", state.endDate)
        assertEquals("Fizyka", state.courseName)
        assertEquals("#123456", state.courseColor)
        assertEquals(listOf("Fizyka"), state.semesterProgramNames)
        assertTrue(state.isProgramChoiceLocked)
        assertTrue(state.isSemesterActive)
    }

    @Test
    fun savingAgainAfterRecreationUpdatesTheSameSemesterAndProgram() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        savedWizard(repository, savedState)
        val semester = repository.semesterPrograms.last().semesterId
        val assignments = repository.semesterPrograms.toList()
        val programs = repository.studyPrograms.size
        val restored = recreated(repository, savedState)

        restored.back()
        restored.next()
        advanceUntilIdle()

        assertEquals(semester, repository.lastSetupSemester?.id)
        assertEquals(assignments, repository.semesterPrograms)
        assertEquals(programs, repository.studyPrograms.size)
    }

    @Test
    fun recreatedWizardDoesNotRenameAnExistingProgram() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        savedWizard(repository, savedState) {
            selectProgramMode(SetupProgramMode.Existing)
            selectProgram(programId(repository, "Informatyka"))
        }
        val restored = recreated(repository, savedState)

        restored.back()
        restored.update { it.copy(courseName = "Inna nazwa") }
        restored.next()
        advanceUntilIdle()

        assertEquals(SetupProgramMode.Existing, restored.setup.value.programMode)
        assertEquals("Informatyka", repository.lastSetupStudyProgram?.name)
    }

    @Test
    fun wizardWhoseSemesterIsGoneStartsFromScratch() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        savedWizard(repository, savedState)
        repository.deleteSemesterAndSelectFallback(repository.semesterPrograms.last().semesterId)

        val state = recreated(repository, savedState).setup.value

        assertEquals(SetupStep.Semester, state.step)
        assertEquals("", state.semesterName)
    }

    @Test
    fun finishedWizardIsNotRestored() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val savedState = SavedStateHandle()
        savedWizard(repository, savedState).finish()

        val state = recreated(repository, savedState).setup.value

        assertEquals(SetupStep.Semester, state.step)
        assertEquals("", state.semesterName)
    }

    @Test
    fun openOnceLoadsTheWizardOnlyOnce() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)

        viewModel.openOnce()
        viewModel.update { it.copy(semesterName = "Wpisana nazwa") }
        viewModel.openOnce()

        assertEquals("Wpisana nazwa", viewModel.setup.value.semesterName)
    }

    @Test
    fun addingSemesterDoesNotResumeAnActiveIncompleteSemester() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val snapshot = repository.snapshot()
        repository.replaceAll(
            snapshot.copy(
                semesters = snapshot.semesters.map { semester ->
                    if (semester.semester.id == repository.semester.id) {
                        semester.copy(programs = emptyList(), classes = emptyList())
                    } else {
                        semester
                    }
                }
            )
        )
        repository.events.clear()
        val viewModel = viewModel(repository)

        viewModel.startFromRoom(resumeExisting = false)

        val state = viewModel.setup.value
        assertEquals(SetupStep.Semester, state.step)
        assertEquals("", state.semesterName)
        assertEquals("", state.startDate)
        assertEquals("", state.endDate)
        assertTrue(repository.events.isEmpty())
    }

    @Test
    fun startFromRoomRefreshesProgramOptionsAfterReplacement() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        val snapshot = repository.snapshot()
        repository.replaceAll(
            snapshot.copy(
                studyPrograms = snapshot.studyPrograms.map { it.copy(name = "Zdalny kierunek") }
            )
        )

        viewModel.startFromRoom(resumeExisting = false)

        assertEquals(listOf("Zdalny kierunek"), viewModel.setup.value.programOptions.map { it.name })
    }

    @Test
    fun backMovesThroughStepsInOrder() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = "Informatyka") }
        viewModel.next()
        advanceUntilIdle()
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)

        viewModel.back()
        assertEquals(SetupStep.Course, viewModel.setup.value.step)
        viewModel.back()
        assertEquals(SetupStep.Semester, viewModel.setup.value.step)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.savedFirstProgram(
        repository: FakeRepository,
        name: String = "Matematyka"
    ): SetupViewModel {
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.update { it.copy(courseName = name) }
        viewModel.next()
        advanceUntilIdle()
        repository.events.clear()
        return viewModel
    }

    @Test
    fun anotherProgramSharesTheFirstProgramCalendarByDefault() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = savedFirstProgram(repository)
        val firstCalendarId = repository.lastSetupConfiguration!!.academicCalendarId

        viewModel.startAnotherProgram()
        assertTrue(viewModel.setup.value.isAddingAnotherProgram)
        assertEquals("", viewModel.setup.value.courseName)
        assertTrue(viewModel.setup.value.courseColor != repository.lastSetupStudyProgram?.color)
        viewModel.update { it.copy(courseName = "Fizyka") }
        viewModel.next()
        advanceUntilIdle()

        assertEquals(listOf("saveStudyProgramAssignment"), repository.events)
        val added = repository.semesterPrograms.last()
        assertEquals(firstCalendarId, added.academicCalendarId)
        val state = viewModel.setup.value
        assertEquals(SetupStep.Classes, state.step)
        assertFalse(state.isAddingAnotherProgram)
        assertEquals(listOf("Matematyka", "Fizyka"), state.semesterProgramNames)
        assertEquals("Matematyka", state.courseName)
    }

    @Test
    fun separateWeeksCreateTheirOwnCalendar() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = savedFirstProgram(repository)
        val firstCalendarId = repository.lastSetupConfiguration!!.academicCalendarId

        viewModel.startAnotherProgram()
        viewModel.update { it.copy(courseName = "Fizyka") }
        viewModel.selectCalendarMode(SetupCalendarMode.Separate)
        viewModel.next()
        advanceUntilIdle()

        assertEquals(listOf("addSeparatedSemesterProgram"), repository.events)
        assertTrue(repository.semesterPrograms.last().academicCalendarId != firstCalendarId)
        assertEquals(SetupStep.Classes, viewModel.setup.value.step)
    }

    @Test
    fun backFromAnotherProgramRestoresTheFirstWithoutWriting() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = savedFirstProgram(repository)

        viewModel.startAnotherProgram()
        viewModel.update { it.copy(courseName = "Porzucony") }
        viewModel.back()

        assertTrue(repository.events.isEmpty())
        val state = viewModel.setup.value
        assertEquals(SetupStep.Classes, state.step)
        assertEquals("Matematyka", state.courseName)
        assertEquals(listOf("Matematyka"), state.semesterProgramNames)
    }

    @Test
    fun blankAnotherProgramShowsErrorWithoutWriting() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val viewModel = savedFirstProgram(repository)

        viewModel.startAnotherProgram()
        viewModel.next()
        advanceUntilIdle()

        assertTrue(repository.events.isEmpty())
        assertTrue(viewModel.setup.value.errors.containsKey(SetupField.CourseName))
        assertEquals(SetupStep.Course, viewModel.setup.value.step)
    }

    @Test
    fun programAlreadyInTheSemesterIsNotOfferedAgain() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        val existing = repository.studyPrograms.first()
        val viewModel = viewModel(repository)
        viewModel.fillValidSemester()
        viewModel.next()
        advanceUntilIdle()
        viewModel.selectProgramMode(SetupProgramMode.Existing)
        viewModel.selectProgram(existing.id)
        viewModel.next()
        advanceUntilIdle()

        viewModel.startAnotherProgram()

        assertTrue(viewModel.setup.value.availableProgramOptions.none { it.id == existing.id })
    }

    /** In the first semester "Informatyka" and "Fizyka" share a calendar and "Chemia" has its own. */
    private suspend fun repositoryWithPreviousPrograms(): FakeRepository {
        val repository = FakeRepository()
        val shared = repository.calendar.id
        repository.addSeparatedSemesterProgram(1L, StudyProgramEntity(name = "Chemia", color = "#AA3355"), shared)
        repository.saveStudyProgramAssignment(1L, StudyProgramEntity(name = "Fizyka", color = "#3355AA"), shared)
        repository.events.clear()
        return repository
    }

    private fun programId(repository: FakeRepository, name: String) =
        repository.studyPrograms.single { it.name == name }.id

    private fun kotlinx.coroutines.test.TestScope.atCourseStepOfNextSemester(
        repository: FakeRepository,
        sink: FeedbackSink = FeedbackController()
    ): SetupViewModel {
        val viewModel = viewModel(repository, sink)
        viewModel.update { it.copy(semesterName = "Letni", startDate = "2027-01-10", endDate = "2027-06-30") }
        viewModel.next()
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun previousProgramsDialogOpensWithEverythingChecked() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val viewModel = atCourseStepOfNextSemester(repository)

        viewModel.openPreviousPrograms()

        val state = viewModel.setup.value
        assertEquals("Semestr", state.previousSemester?.name)
        assertEquals(repository.studyPrograms.map { it.id }.toSet(), state.checkedPreviousProgramIds)
        assertEquals(
            listOf("Chemia"),
            state.previousSemester?.programs?.filter { it.hasSeparateCalendar }?.map { it.program.name }
        )
    }

    @Test
    fun uncheckedPreviousProgramIsNotSaved() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val viewModel = atCourseStepOfNextSemester(repository)
        viewModel.openPreviousPrograms()

        viewModel.togglePreviousProgram(programId(repository, "Fizyka"))
        viewModel.addPreviousPrograms()
        advanceUntilIdle()

        assertEquals(
            setOf(programId(repository, "Informatyka"), programId(repository, "Chemia")),
            repository.semesterPrograms.filter { it.semesterId >= 100L }.map { it.studyProgramId }.toSet()
        )
    }

    @Test
    fun addedPreviousProgramsMoveToClassesWithLockedChoice() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val sink = RecordingFeedbackSink()
        val viewModel = atCourseStepOfNextSemester(repository, sink)
        viewModel.openPreviousPrograms()

        viewModel.addPreviousPrograms()
        advanceUntilIdle()

        val state = viewModel.setup.value
        assertEquals(SetupStep.Classes, state.step)
        assertEquals(listOf("Informatyka", "Chemia", "Fizyka"), state.semesterProgramNames)
        assertTrue(state.isProgramChoiceLocked)
        assertNull(state.checkedPreviousProgramIds)
        assertFalse(state.isSaving)
        assertEquals(
            listOf("Utworzono semestr i kierunki. Aktywny semestr się nie zmienił."),
            sink.published.map { it.message }
        )
    }

    @Test
    fun programWithMainCalendarComesFirstAfterAddingPreviousPrograms() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.saveStudyProgramAssignment(
            1L, StudyProgramEntity(name = "Fizyka", color = "#3355AA"), repository.calendar.id
        )
        repository.separateSemesterProgramCalendar(assignmentId = 1L)
        val viewModel = atCourseStepOfNextSemester(repository)
        viewModel.openPreviousPrograms()

        viewModel.addPreviousPrograms()
        advanceUntilIdle()

        assertEquals(listOf("Fizyka", "Informatyka"), viewModel.setup.value.semesterProgramNames)
        assertEquals(programId(repository, "Fizyka"), viewModel.setup.value.selectedProgramId)
    }

    @Test
    fun savingTheCourseStepAgainUpdatesTheSemesterCreatedFromPreviousPrograms() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val viewModel = atCourseStepOfNextSemester(repository)
        viewModel.openPreviousPrograms()
        viewModel.addPreviousPrograms()
        advanceUntilIdle()
        val assignments = repository.semesterPrograms

        viewModel.back()
        viewModel.next()
        advanceUntilIdle()

        assertEquals(assignments.last().semesterId, repository.lastSetupSemester?.id)
        assertEquals(assignments, repository.semesterPrograms)
        assertEquals(listOf("Informatyka", "Chemia", "Fizyka"), viewModel.setup.value.semesterProgramNames)
    }

    @Test
    fun resumedSemesterGetsPreviousProgramsWithoutANewSemester() = runTest(mainDispatcher) {
        val repository = FakeRepository()
        repository.setActiveSemester(repository.secondSemester.id)
        val sink = RecordingFeedbackSink()
        val viewModel = viewModel(repository, sink, savedState = SavedStateHandle(mapOf("resume" to true)))
        viewModel.openOnce()
        advanceUntilIdle()
        viewModel.openPreviousPrograms()

        viewModel.addPreviousPrograms()
        advanceUntilIdle()

        assertEquals(repository.secondSemester.id, repository.semesterPrograms.last().semesterId)
        assertEquals(listOf("Dodano kierunek"), sink.published.map { it.message })
    }

    @Test
    fun failedSaveKeepsPreviousProgramsDialogAndSelection() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val sink = RecordingFeedbackSink()
        val viewModel = atCourseStepOfNextSemester(repository, sink)
        viewModel.openPreviousPrograms()
        viewModel.togglePreviousProgram(programId(repository, "Fizyka"))
        val checked = viewModel.setup.value.checkedPreviousProgramIds
        repository.failSaves = true

        viewModel.addPreviousPrograms()
        advanceUntilIdle()

        val state = viewModel.setup.value
        assertEquals(SetupStep.Course, state.step)
        assertEquals(checked, state.checkedPreviousProgramIds)
        assertFalse(state.isSaving)
        assertEquals(listOf("Nie udało się dodać kierunków."), sink.published.map { it.message })
    }

    @Test
    fun doubleTapAddsPreviousProgramsOnce() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val viewModel = atCourseStepOfNextSemester(repository)
        viewModel.openPreviousPrograms()
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate

        viewModel.addPreviousPrograms()
        viewModel.addPreviousPrograms()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("saveSetupFromSemester"), repository.events)
    }

    @Test
    fun changingTheStartDateRecomputesThePreviousSemester() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val viewModel = atCourseStepOfNextSemester(repository)
        assertTrue(viewModel.setup.value.offersPreviousPrograms)

        viewModel.back()
        viewModel.update { it.copy(startDate = "2026-08-01") }
        viewModel.next()
        advanceUntilIdle()

        assertFalse(viewModel.setup.value.offersPreviousPrograms)
    }

    @Test
    fun lateLookupDoesNotRestoreAnOutdatedOffer() = runTest(mainDispatcher) {
        val repository = repositoryWithPreviousPrograms()
        val gate = CompletableDeferred<Unit>()
        repository.semesterProgramsGate = gate
        val viewModel = atCourseStepOfNextSemester(repository)

        viewModel.back()
        viewModel.update { it.copy(startDate = "2026-08-01") }
        repository.semesterProgramsGate = null
        viewModel.next()
        gate.complete(Unit)
        advanceUntilIdle()

        assertNull(viewModel.setup.value.previousSemester)
    }
}

private class RecordingFeedbackSink : FeedbackSink {
    val published = mutableListOf<UiFeedback>()

    override fun publish(feedback: UiFeedback) {
        published += feedback
    }
}
