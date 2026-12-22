package dev.retza.mak.ui.setup

import dev.retza.mak.domain.validateDateRange
import dev.retza.mak.ui.FormErrorTexts
import dev.retza.mak.ui.components.DefaultCourseColor
import dev.retza.mak.ui.components.suggestedCourseColor
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.koin.core.annotation.KoinViewModel
import dev.retza.mak.data.repository.AcademicCalendarRecord
import dev.retza.mak.data.repository.SemesterRecord
import dev.retza.mak.data.repository.SemesterRepository
import dev.retza.mak.data.repository.StudyProgramRecord
import dev.retza.mak.domain.SemesterStart
import dev.retza.mak.domain.WeekType
import dev.retza.mak.domain.previousSemester
import dev.retza.mak.domain.sharedCalendarOf
import dev.retza.mak.domain.shouldActivateNewSemester
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.sync.PlanEditTracker
import dev.retza.mak.ui.PlanEditSession
import dev.retza.mak.domain.toLocalDateOrNull
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.feedback.UiFeedbackKind
import dev.retza.mak.ui.feedback.launchUiOperation
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SetupStep {
    Semester,
    Course,
    Classes
}

enum class SetupField {
    SemesterName,
    StartDate,
    EndDate,
    CourseName,
    CourseProgram
}

enum class SetupProgramMode {
    New,
    Existing
}

/** Week A/B source for a further program added in the wizard. */
enum class SetupCalendarMode {
    Shared,
    Separate
}

data class SetupProgramOptionUi(
    val id: Long,
    val name: String,
    val color: String
)

data class PreviousSemesterProgramUi(
    val program: SetupProgramOptionUi,
    val hasSeparateCalendar: Boolean
)

/** The semester whose programs the course step offers to use again. */
data class PreviousSemesterUi(
    val id: Long,
    val name: String,
    val programs: List<PreviousSemesterProgramUi>
)

data class SetupWizardUiState(
    val step: SetupStep = SetupStep.Semester,
    val semesterName: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val firstWeek: WeekType = WeekType.A,
    val courseName: String = "",
    val courseColor: String = DefaultCourseColor,
    val programOptions: List<SetupProgramOptionUi> = emptyList(),
    val programMode: SetupProgramMode = SetupProgramMode.New,
    val selectedProgramId: Long? = null,
    // After the course step is saved, the program choice is fixed for this wizard session:
    // switching it would either rename a shared program or leave a second assignment behind.
    val isProgramChoiceLocked: Boolean = false,
    // False when the saved semester was not activated, see shouldActivateNewSemester.
    val isSemesterActive: Boolean = true,
    val isActivating: Boolean = false,
    val errors: Map<SetupField, FieldErrorUi> = emptyMap(),
    val isSaving: Boolean = false,
    // True while the course step adds a further program to the already saved semester.
    val isAddingAnotherProgram: Boolean = false,
    val calendarMode: SetupCalendarMode = SetupCalendarMode.Shared,
    // Programs saved in this wizard session, in the order they were added.
    val semesterPrograms: List<SetupProgramOptionUi> = emptyList(),
    val previousSemester: PreviousSemesterUi? = null,
    // Programs checked in the dialog of the previous semester; null while the dialog is closed.
    val checkedPreviousProgramIds: Set<Long>? = null
) {
    val offersPreviousPrograms: Boolean
        get() = previousSemester != null && !isProgramChoiceLocked && !isAddingAnotherProgram

    val semesterProgramNames: List<String>
        get() = semesterPrograms.map { it.name }

    /** Existing programs the course step may offer; one already in the semester cannot be added twice. */
    val availableProgramOptions: List<SetupProgramOptionUi>
        get() = if (isAddingAnotherProgram) {
            programOptions.filterNot { option -> semesterPrograms.any { it.id == option.id } }
        } else {
            programOptions
        }
}

sealed interface SetupEffect {
    data object FinishToToday : SetupEffect
    data object ReturnToSettings : SetupEffect
    data object OpenNewClassEditor : SetupEffect
    data object OpenClassBatch : SetupEffect
}

data class SetupSemesterResume(
    val semesterId: Long,
    val calendarId: Long,
    val name: String,
    val startDate: String,
    val endDate: String,
    val firstWeek: WeekType
)

@KoinViewModel
class SetupViewModel(
    private val semesterRepository: SemesterRepository,
    private val feedbackSink: FeedbackSink,
    private val clock: Clock,
    planEditTracker: PlanEditTracker,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val state = MutableStateFlow(SetupWizardUiState())
    val setup: StateFlow<SetupWizardUiState> = state.asStateFlow()

    // The wizard is a draft from its start, so it holds the edit key until the view model is cleared.
    private val editSession = PlanEditSession(
        tracker = planEditTracker,
        scope = viewModelScope,
        refreshBase = { true },
        hasDraft = { true }
    )

    private val effectsChannel = Channel<SetupEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()

    // Kept in the saved state, so that after process death the wizard returns to the semester it saved.
    // Room holds everything else about that semester.
    private var semesterId: Long? = savedState[KEY_SEMESTER_ID]
        set(value) {
            field = value
            savedState[KEY_SEMESTER_ID] = value
        }
    private var courseId: Long? = savedState[KEY_COURSE_ID]
        set(value) {
            field = value
            savedState[KEY_COURSE_ID] = value
        }
    private var calendarId: Long? = savedState[KEY_CALENDAR_ID]
        set(value) {
            field = value
            savedState[KEY_CALENDAR_ID] = value
        }
    private var savedProgramMode: SetupProgramMode? =
        savedState.get<String>(KEY_PROGRAM_MODE)?.let(SetupProgramMode::valueOf)
        set(value) {
            field = value
            savedState[KEY_PROGRAM_MODE] = value?.name
        }

    // The wizard loads its semester once per destination; a rotation keeps the typed values.
    private val openedState = MutableStateFlow(false)

    /** True once the wizard holds its edit key and has started for this destination. */
    val opened: StateFlow<Boolean> = openedState.asStateFlow()

    // The first program's draft, restored when the further program form closes.
    private var firstProgramDraft: SetupWizardUiState? = null

    private var previousSemesterLookup: Job? = null

    init {
        viewModelScope.launch {
            try {
                semesterRepository.observeStudyPrograms().collect { programs ->
                    val options = programs.map { SetupProgramOptionUi(it.id, it.name, it.color) }
                    state.update { it.withProgramOptions(options) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Without the list the wizard still creates a new program.
                state.update { it.withProgramOptions(emptyList()) }
            }
        }
    }

    fun selectCalendarMode(mode: SetupCalendarMode) = update { it.copy(calendarMode = mode) }

    fun selectProgramMode(mode: SetupProgramMode) = update {
        if (it.isProgramChoiceLocked) it else it.copy(programMode = mode)
    }

    fun selectProgram(id: Long) = update {
        if (it.isProgramChoiceLocked) it else it.copy(selectedProgramId = id)
    }

    /** Starts the wizard for this destination once; `resume` comes from the route argument. */
    suspend fun openOnce() {
        if (openedState.value) return
        editSession.admitForm()
        val restored = restoreSavedSemester()
        openedState.value = true
        if (!restored) startFromRoom(savedState.get<Boolean>("resume") ?: false)
    }

    /** Opens „Dodaj zajęcia” of the semester saved before process death; false when there is none to open. */
    private suspend fun restoreSavedSemester(): Boolean {
        val savedSemesterId = semesterId ?: return false
        val savedCourseId = courseId ?: return false
        val savedCalendarId = calendarId ?: return false
        val programMode = savedProgramMode ?: return false
        // An import or a sync may have replaced the plan since.
        val semester = semesterRepository.observeSemesters().first()
            .firstOrNull { it.id == savedSemesterId } ?: return false
        val calendar = semesterRepository.observeCalendars(savedSemesterId).first()
            .firstOrNull { it.id == savedCalendarId } ?: return false
        val options = semesterRepository.observeStudyPrograms().first().map {
            SetupProgramOptionUi(it.id, it.name, it.color)
        }
        val programs = semesterRepository.observeSemesterPrograms(savedSemesterId).first()
            .mapNotNull { assignment -> options.firstOrNull { it.id == assignment.studyProgramId } }
            .sortedByDescending { it.id == savedCourseId }
        val firstProgram = programs.firstOrNull { it.id == savedCourseId } ?: return false
        state.value = SetupWizardUiState(
            step = SetupStep.Classes,
            semesterName = semester.name,
            startDate = calendar.startDate.toString(),
            endDate = calendar.endDate.toString(),
            firstWeek = calendar.firstWeekType,
            courseName = firstProgram.name,
            courseColor = firstProgram.color,
            programOptions = options,
            programMode = programMode,
            selectedProgramId = savedCourseId,
            isProgramChoiceLocked = true,
            isSemesterActive = semesterRepository.observeActiveSemester().first()?.id == savedSemesterId,
            semesterPrograms = programs
        )
        return true
    }

    override fun onCleared() {
        editSession.close()
    }

    private fun start(resume: SetupSemesterResume?, programOptions: List<SetupProgramOptionUi>) {
        firstProgramDraft = null
        previousSemesterLookup?.cancel()
        savedProgramMode = null
        if (resume == null) {
            semesterId = null
            courseId = null
            calendarId = null
            state.value = SetupWizardUiState().withProgramOptions(programOptions)
        } else {
            semesterId = resume.semesterId
            courseId = null
            calendarId = resume.calendarId.takeIf { it != 0L }
            state.value = SetupWizardUiState(
                step = SetupStep.Course,
                semesterName = resume.name,
                startDate = resume.startDate,
                endDate = resume.endDate,
                firstWeek = resume.firstWeek
            ).withProgramOptions(programOptions)
            lookUpPreviousSemester()
        }
    }

    /** Refreshes the offer for the current start date; a newer lookup cancels the older one. */
    private fun lookUpPreviousSemester() {
        previousSemesterLookup?.cancel()
        state.update { it.copy(previousSemester = null) }
        val start = state.value.startDate.toLocalDateOrNull() ?: return
        previousSemesterLookup = viewModelScope.launch {
            val previous = try {
                findPreviousSemester(start)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Without the offer the course step still adds a program by hand.
                null
            }
            state.update { it.copy(previousSemester = previous) }
        }
    }

    private suspend fun findPreviousSemester(start: LocalDate): PreviousSemesterUi? {
        val calendars = semesterRepository.observeSharedCalendars().first()
        val assignments = calendars.keys.associateWith { semesterRepository.observeSemesterPrograms(it).first() }
        val id = previousSemester(
            semesters = calendars.map { (semester, calendar) ->
                SemesterStart(semester, calendar.startDate, hasPrograms = assignments.getValue(semester).isNotEmpty())
            },
            configuredId = semesterId,
            start = start
        ) ?: return null
        val semester = semesterRepository.observeSemesters().first().firstOrNull { it.id == id } ?: return null
        val programs = semesterRepository.observeStudyPrograms().first().associateBy { it.id }
        return PreviousSemesterUi(
            id = id,
            name = semester.name,
            programs = assignments.getValue(id).map { assignment ->
                val program = programs.getValue(assignment.studyProgramId)
                PreviousSemesterProgramUi(
                    program = SetupProgramOptionUi(program.id, program.name, program.color),
                    hasSeparateCalendar = assignment.academicCalendarId != calendars.getValue(id).id
                )
            }
        )
    }

    fun openPreviousPrograms() = state.update { current ->
        if (!current.offersPreviousPrograms || current.isSaving) return@update current
        current.copy(
            checkedPreviousProgramIds = current.previousSemester?.programs?.map { it.program.id }?.toSet(),
            errors = emptyMap()
        )
    }

    fun togglePreviousProgram(id: Long) = state.update { current ->
        val checked = current.checkedPreviousProgramIds
        if (checked == null || current.isSaving) return@update current
        current.copy(checkedPreviousProgramIds = if (id in checked) checked - id else checked + id)
    }

    fun dismissPreviousPrograms() = state.update {
        if (it.isSaving) it else it.copy(checkedPreviousProgramIds = null)
    }

    suspend fun startFromRoom(resumeExisting: Boolean) {
        val programOptions = semesterRepository.observeStudyPrograms().first().map {
            SetupProgramOptionUi(it.id, it.name, it.color)
        }
        if (!resumeExisting) {
            start(resume = null, programOptions = programOptions)
            return
        }
        val active = semesterRepository.observeActiveSemester().first()
        val resume = active?.let { semester ->
            val assignments = semesterRepository.observeSemesterPrograms(semester.id).first()
            if (assignments.isNotEmpty()) return@let null
            val calendar = sharedCalendarOf(semesterRepository.observeCalendars(semester.id).first()) { it.id }
            SetupSemesterResume(
                semesterId = semester.id,
                calendarId = calendar?.id ?: 0L,
                name = semester.name,
                startDate = calendar?.startDate?.toString().orEmpty(),
                endDate = calendar?.endDate?.toString().orEmpty(),
                firstWeek = calendar?.firstWeekType ?: WeekType.A
            )
        }
        start(resume, programOptions)
    }

    fun update(transform: (SetupWizardUiState) -> SetupWizardUiState) {
        state.update { transform(it).copy(errors = emptyMap()) }
    }

    fun next() {
        when (state.value.step) {
            SetupStep.Semester -> advanceFromSemester()
            SetupStep.Course -> if (state.value.isAddingAnotherProgram) saveAnotherProgram() else saveConfiguration()
            SetupStep.Classes -> Unit
        }
    }

    fun back() {
        if (state.value.isAddingAnotherProgram) {
            if (!state.value.isSaving) closeAnotherProgram()
            return
        }
        state.update {
            when (it.step) {
                SetupStep.Classes -> it.copy(step = SetupStep.Course, errors = emptyMap())
                SetupStep.Course -> it.copy(step = SetupStep.Semester, errors = emptyMap())
                SetupStep.Semester -> it
            }
        }
    }

    /** Opens the course form for a further program in the semester saved by this wizard. */
    fun startAnotherProgram() {
        val current = state.value
        if (current.step != SetupStep.Classes || semesterId == null || calendarId == null) return
        firstProgramDraft = current
        state.value = current.copy(
            step = SetupStep.Course,
            isAddingAnotherProgram = true,
            courseName = "",
            courseColor = suggestedCourseColor(current.semesterPrograms.map { it.color }),
            programMode = SetupProgramMode.New,
            selectedProgramId = null,
            isProgramChoiceLocked = false,
            calendarMode = SetupCalendarMode.Shared,
            errors = emptyMap()
        )
    }

    private fun closeAnotherProgram(saved: SetupProgramOptionUi? = null) {
        val draft = firstProgramDraft ?: return
        firstProgramDraft = null
        val current = state.value
        state.value = draft.copy(
            step = SetupStep.Classes,
            isAddingAnotherProgram = false,
            programOptions = current.programOptions,
            isSemesterActive = current.isSemesterActive,
            semesterPrograms = current.semesterPrograms + listOfNotNull(saved),
            errors = emptyMap()
        )
    }

    private fun saveAnotherProgram() {
        val current = state.value
        if (current.isSaving) return
        val semester = semesterId ?: return
        val calendar = calendarId ?: return
        val program = programRecordFor(current, id = 0L) ?: return
        state.update { it.copy(isSaving = true, errors = emptyMap()) }
        viewModelScope.launchUiOperation(
            feedbackSink = feedbackSink,
            errorMessage = "Nie udało się dodać kierunku.",
            onFinish = { state.update { it.copy(isSaving = false) } }
        ) {
            val ids = when (current.calendarMode) {
                SetupCalendarMode.Shared -> semesterRepository.saveStudyProgramAssignment(
                    semesterId = semester,
                    studyProgram = program,
                    academicCalendarId = calendar
                )
                SetupCalendarMode.Separate -> semesterRepository.addSeparatedSemesterProgram(
                    semesterId = semester,
                    studyProgram = program,
                    sourceCalendarId = calendar
                )
            }
            state.update { it.copy(isSaving = false) }
            closeAnotherProgram(SetupProgramOptionUi(ids.studyProgramId, program.name, program.color))
            feedbackSink.publish(UiFeedback("Dodano kierunek", UiFeedbackKind.Success))
        }
    }

    /** Validates the course form; shows the field error and returns null when it is incomplete. */
    private fun programRecordFor(current: SetupWizardUiState, id: Long): StudyProgramRecord? =
        when (current.programMode) {
            SetupProgramMode.New -> {
                val name = current.courseName.trim()
                if (name.isBlank()) {
                    state.update {
                        it.copy(errors = mapOf(SetupField.CourseName to FieldErrorUi(FormErrorTexts.ProgramNameRequired)))
                    }
                    null
                } else {
                    StudyProgramRecord(
                        id = id,
                        name = name,
                        color = current.courseColor.ifBlank { DefaultCourseColor }
                    )
                }
            }

            SetupProgramMode.Existing -> {
                val selected = current.availableProgramOptions.firstOrNull { it.id == current.selectedProgramId }
                if (selected == null) {
                    state.update {
                        it.copy(errors = mapOf(SetupField.CourseProgram to FieldErrorUi(FormErrorTexts.ProgramRequired)))
                    }
                    null
                } else {
                    // A shared program keeps its current name and color.
                    StudyProgramRecord(id = selected.id, name = selected.name, color = selected.color)
                }
            }
        }

    fun addClass() {
        effectsChannel.trySend(SetupEffect.OpenNewClassEditor)
    }

    fun addSeveralClasses() {
        effectsChannel.trySend(SetupEffect.OpenClassBatch)
    }

    // The class form always saves into the active semester, so an inactive one is activated first.
    fun activateAndAddClass() {
        val id = semesterId ?: return
        if (state.value.isActivating) return
        state.update { it.copy(isActivating = true) }
        viewModelScope.launchUiOperation(
            feedbackSink = feedbackSink,
            errorMessage = "Nie udało się ustawić aktywnego semestru.",
            onFinish = { state.update { it.copy(isActivating = false) } }
        ) {
            semesterRepository.setActiveSemester(id)
            state.update { it.copy(isSemesterActive = true) }
            effectsChannel.trySend(SetupEffect.OpenNewClassEditor)
        }
    }

    fun finish() {
        start(resume = null, programOptions = state.value.programOptions)
        effectsChannel.trySend(SetupEffect.FinishToToday)
    }

    fun returnToSettings() {
        start(resume = null, programOptions = state.value.programOptions)
        effectsChannel.trySend(SetupEffect.ReturnToSettings)
    }

    private fun advanceFromSemester() {
        val current = state.value
        val start = current.startDate.toLocalDateOrNull()
        val end = current.endDate.toLocalDateOrNull()
        val dateErrors = validateDateRange(start, end)
        val errors = buildMap {
            if (current.semesterName.isBlank()) {
                put(SetupField.SemesterName, FieldErrorUi(FormErrorTexts.SemesterNameRequired))
            }
            val texts = FormErrorTexts.dateRange(dateErrors)
            texts.start?.let { put(SetupField.StartDate, FieldErrorUi(it)) }
            (texts.range ?: texts.end)?.let { put(SetupField.EndDate, FieldErrorUi(it)) }
        }
        if (errors.isNotEmpty() || start == null || end == null) {
            state.update { it.copy(errors = errors) }
            return
        }
        state.update { it.copy(step = SetupStep.Course, errors = emptyMap()) }
        if (!current.isProgramChoiceLocked) lookUpPreviousSemester()
    }

    /** The semester and calendar typed in the wizard; `isActive` of a new semester says whether to activate it. */
    private suspend fun setupRecords(
        current: SetupWizardUiState,
        start: LocalDate,
        end: LocalDate
    ): Pair<SemesterRecord, AcademicCalendarRecord> {
        val existingSemester = semesterId
        val activate = existingSemester == null && shouldActivateNewSemester(
            today = LocalDate.now(clock),
            calendarStart = start,
            calendarEnd = end,
            hasActiveSemester = semesterRepository.observeActiveSemester().first() != null
        )
        val semester = SemesterRecord(
            id = existingSemester ?: 0L,
            name = current.semesterName.trim(),
            isActive = activate
        )
        val calendar = AcademicCalendarRecord(
            id = calendarId ?: 0L,
            semesterId = existingSemester ?: 0L,
            startDate = start,
            endDate = end,
            firstWeekType = current.firstWeek
        )
        return semester to calendar
    }

    /** Saves the semester with the programs checked in the dialog of the previous semester. */
    fun addPreviousPrograms() {
        val current = state.value
        if (current.isSaving) return
        val previous = current.previousSemester ?: return
        val checked = current.checkedPreviousProgramIds ?: return
        val programs = previous.programs.map { it.program }.filter { it.id in checked }
        if (programs.isEmpty()) return
        val start = current.startDate.toLocalDateOrNull() ?: return
        val end = current.endDate.toLocalDateOrNull() ?: return
        val isNewSemester = semesterId == null
        state.update { it.copy(isSaving = true, errors = emptyMap()) }
        viewModelScope.launchUiOperation(
            feedbackSink = feedbackSink,
            errorMessage = "Nie udało się dodać kierunków.",
            onFinish = { state.update { it.copy(isSaving = false) } }
        ) {
            val (semester, calendar) = setupRecords(current, start, end)
            val result = semesterRepository.saveSetupFromSemester(
                semester = semester,
                calendar = calendar,
                sourceSemesterId = previous.id,
                studyProgramIds = programs.map { it.id },
                activate = semester.isActive
            )
            semesterId = result.semesterId
            courseId = result.mainCalendarProgramId
            calendarId = result.academicCalendarId
            savedProgramMode = SetupProgramMode.Existing
            state.update {
                it.copy(
                    step = SetupStep.Classes,
                    checkedPreviousProgramIds = null,
                    programMode = SetupProgramMode.Existing,
                    selectedProgramId = result.mainCalendarProgramId,
                    isProgramChoiceLocked = true,
                    isSemesterActive = result.semesterIsActive,
                    // saveConfiguration replaces the first program, so it must use the main calendar.
                    semesterPrograms = programs.sortedByDescending { program ->
                        program.id == result.mainCalendarProgramId
                    }
                )
            }
            val message = when {
                isNewSemester -> createdSemesterMessage(programs.size, result.semesterIsActive)
                programs.size == 1 -> "Dodano kierunek"
                else -> "Dodano kierunki"
            }
            feedbackSink.publish(UiFeedback(message, UiFeedbackKind.Success))
        }
    }

    private fun saveConfiguration() {
        if (state.value.isSaving) return
        val current = state.value
        val start = current.startDate.toLocalDateOrNull() ?: return
        val end = current.endDate.toLocalDateOrNull() ?: return
        val program = programRecordFor(current, id = courseId ?: 0L) ?: return
        val isUpdate = semesterId != null
        state.update { it.copy(isSaving = true, errors = emptyMap()) }
        viewModelScope.launchUiOperation(
            feedbackSink = feedbackSink,
            errorMessage = "Nie udało się zapisać konfiguracji.",
            onFinish = { state.update { it.copy(isSaving = false) } }
        ) {
            val (semester, calendar) = setupRecords(current, start, end)
            val ids = semesterRepository.saveSetupConfiguration(
                semester,
                program,
                calendar,
                activate = semester.isActive
            )
            semesterId = ids.semesterId
            courseId = ids.studyProgramId
            calendarId = ids.academicCalendarId
            savedProgramMode = current.programMode
            state.update {
                it.copy(
                    step = SetupStep.Classes,
                    errors = emptyMap(),
                    isProgramChoiceLocked = true,
                    isSemesterActive = ids.semesterIsActive,
                    semesterPrograms = listOf(SetupProgramOptionUi(ids.studyProgramId, program.name, program.color)) +
                        it.semesterPrograms.drop(1)
                )
            }
            val message = if (isUpdate) {
                "Zaktualizowano konfigurację"
            } else {
                createdSemesterMessage(programCount = 1, ids.semesterIsActive)
            }
            feedbackSink.publish(UiFeedback(message, UiFeedbackKind.Success))
        }
    }
}

private const val KEY_SEMESTER_ID = "setup_semester_id"
private const val KEY_COURSE_ID = "setup_course_id"
private const val KEY_CALENDAR_ID = "setup_calendar_id"
private const val KEY_PROGRAM_MODE = "setup_program_mode"

private fun createdSemesterMessage(programCount: Int, semesterIsActive: Boolean): String {
    val created = if (programCount == 1) "Utworzono semestr i kierunek" else "Utworzono semestr i kierunki"
    return if (semesterIsActive) created else "$created. Aktywny semestr się nie zmienił."
}

private fun SetupWizardUiState.withProgramOptions(options: List<SetupProgramOptionUi>): SetupWizardUiState {
    if (isProgramChoiceLocked) return copy(programOptions = options)
    val selected = selectedProgramId?.takeIf { id -> options.any { it.id == id } }
    return copy(
        programOptions = options,
        programMode = if (options.isEmpty()) SetupProgramMode.New else programMode,
        selectedProgramId = selected
    )
}

