package dev.retza.mak.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.retza.mak.data.repository.ClassRecord
import dev.retza.mak.data.repository.ScheduleRepository
import dev.retza.mak.data.repository.SemesterRepository
import dev.retza.mak.domain.ActivePlanData
import dev.retza.mak.domain.ClassItem
import dev.retza.mak.domain.ClassEditImpact
import dev.retza.mak.domain.classPeriodIncludes
import dev.retza.mak.domain.hasBaseOccurrenceInPeriod
import dev.retza.mak.domain.hasBaseOccurrenceOn
import dev.retza.mak.domain.hiddenByClassEdit
import dev.retza.mak.domain.ClassForm
import dev.retza.mak.domain.ClassValidationError
import dev.retza.mak.domain.ClassValidator
import dev.retza.mak.domain.dateInCalendar
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.sync.PlanEditTracker
import dev.retza.mak.data.ActivePlanSource
import dev.retza.mak.ui.FormErrorTexts
import dev.retza.mak.ui.PlanEditSession
import dev.retza.mak.ui.calendarForAssignment
import dev.retza.mak.ui.programForAssignment
import dev.retza.mak.domain.toLocalDateOrNull
import dev.retza.mak.domain.toLocalTimeOrNull
import dev.retza.mak.ui.dayNames
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.feedback.UiFeedbackKind
import dev.retza.mak.ui.feedback.launchUiOperation
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

sealed interface ClassEditEffect {
    data object CloseEditor : ClassEditEffect
    data object CloseSplitEditor : ClassEditEffect
}

enum class ClassEditOpenState { Opening, Open, Missing }

@KoinViewModel
class ClassEditViewModel(
    private val semesterRepository: SemesterRepository,
    private val scheduleRepository: ScheduleRepository,
    private val feedbackSink: FeedbackSink,
    private val savedState: SavedStateHandle,
    activePlanSource: ActivePlanSource,
    planEditTracker: PlanEditTracker
) : ViewModel() {
    // The draft survives process death: Android may stop the app while the user copies
    // the timetable from another app, and returning must not clear the form.
    private val fromDateArgument = savedState.get<String>("fromDate")
    private val fromDate = fromDateArgument?.toLocalDateOrNull()
    private val state = MutableStateFlow(
        (savedState.restoreClassEditDraft() ?: defaultClassEditState()).copy(editFromDate = fromDate)
    )
    val editor: StateFlow<ClassEditUiState> = state.asStateFlow()

    private val effectsChannel = Channel<ClassEditEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()

    private var editingClassId: Long? = savedState[KEY_EDITING_CLASS_ID]
        set(value) {
            field = value
            savedState[KEY_EDITING_CLASS_ID] = value
        }
    // Field values from the moment the form opened; a close asks for confirmation only when they differ.
    private var baseline: HashMap<String, String>? = savedState[KEY_BASELINE]
        set(value) {
            field = value
            savedState[KEY_BASELINE] = value
        }
    private var editPlanData: ActivePlanData? = null
    // „Egzamin” and „Zaliczenie” make the class one-off and hide „Powtarzanie”; another type brings back
    // the recurrence chosen before them (decision of 2026-10-20).
    private var recurrenceBeforeOneOffType: Recurrence? =
        savedState.get<String>(KEY_RECURRENCE_BEFORE_ONE_OFF)?.let(Recurrence::valueOf)
        set(value) {
            field = value
            savedState[KEY_RECURRENCE_BEFORE_ONE_OFF] = value?.name
        }

    // Kept in the saved state so a rotation or process death does not load the form again over a restored draft.
    private val openState = MutableStateFlow(
        savedState.get<String>(KEY_OPEN_STATE)?.let(ClassEditOpenState::valueOf) ?: ClassEditOpenState.Opening
    )
    val opened: StateFlow<ClassEditOpenState> = openState.asStateFlow()

    // Unfiltered: the form offers every study program and only marks the hidden ones (`FEATURES.md`, I-79).
    private val activePlan = activePlanSource.observeActive()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // The form is a draft from its start, so it holds the edit key until the view model is cleared.
    private val editSession = PlanEditSession(
        tracker = planEditTracker,
        scope = viewModelScope,
        refreshBase = { true },
        hasDraft = { true }
    )

    init {
        viewModelScope.launch {
            state.collect { savedState.storeClassEditDraft(it) }
        }
        viewModelScope.launch {
            activePlan.collect { inputs ->
                state.update { withActiveOptions(it, editPlanData ?: inputs?.data) }
            }
        }
    }

    override fun onCleared() {
        editSession.close()
    }

    /** Loads the form for this destination once; a restored draft is kept (`ARCHITECTURE.md`, section 5). */
    suspend fun openOnce() {
        // Admission comes first: after process death the open state is restored and the form must still hold the key.
        val admitted = editSession.admitForm()
        if (openState.value != ClassEditOpenState.Opening) return
        val classId = savedState.get<String>("classId")?.toLongOrNull()
        val date = savedState.get<String>("date")?.toLocalDateOrNull()
        val result = if (!admitted || (fromDateArgument != null && (classId == null || fromDate == null || date != fromDate))) {
            ClassEditOpenState.Missing
        } else if (classId != null && date != null) {
            if (openEditFromFreshPlan(classId)) {
                ClassEditOpenState.Open
            } else {
                ClassEditOpenState.Missing
            }
        } else {
            openNewFromFreshPlan(date)
            ClassEditOpenState.Open
        }
        openState.value = result
        savedState[KEY_OPEN_STATE] = result.name
    }

    suspend fun openNewFromFreshPlan(oneOffDate: LocalDate? = null) {
        editingClassId = null
        editPlanData = null
        state.value = withActiveOptions(
            defaultClassEditState().copy(
                recurrence = if (oneOffDate == null) Recurrence.EVERY_WEEK else Recurrence.ONCE,
                occurrenceDate = oneOffDate?.toString().orEmpty()
            ),
            freshActivePlanData().also { editPlanData = it }
        )
        rememberBaseline()
    }

    suspend fun openEditFromFreshPlan(classId: Long): Boolean {
        editingClassId = null
        editPlanData = null
        state.value = withActiveOptions(defaultClassEditState())
        val data = freshActivePlanData() ?: return false
        val item = data.classes.firstOrNull { it.id == classId } ?: return false
        if (fromDate != null) {
            val calendar = data.calendarForAssignment(item.semesterProgramId) ?: return false
            if (item.recurrence == Recurrence.ONCE || !item.hasBaseOccurrenceOn(fromDate, calendar, data.weekOverrides)) {
                return false
            }
        }
        editPlanData = data
        editingClassId = classId
        state.value = classEditState(item, data)
        rememberBaseline()
        return true
    }

    private fun rememberBaseline() {
        baseline = state.value.comparableDraft()
        recurrenceBeforeOneOffType = null
    }

    fun hasUnsavedChanges(): Boolean = baseline?.let { state.value.comparableDraft() != it } ?: false

    fun requestClose() {
        if (state.value.isSaving) return
        if (hasUnsavedChanges()) {
            state.update { it.copy(showDiscardConfirmation = true) }
        } else {
            effectsChannel.trySend(ClassEditEffect.CloseEditor)
        }
    }

    fun confirmDiscard() {
        state.update { it.copy(showDiscardConfirmation = false) }
        effectsChannel.trySend(ClassEditEffect.CloseEditor)
    }

    fun dismissDiscard() {
        state.update { it.copy(showDiscardConfirmation = false) }
    }

    private fun classEditState(item: ClassItem, data: ActivePlanData): ClassEditUiState {
        val program = data.programForAssignment(item.semesterProgramId)
        return withActiveOptions(
            defaultClassEditState().copy(
                title = "Edytuj zajęcia",
                name = item.name,
                courseName = program?.name.orEmpty(),
                semesterProgramId = item.semesterProgramId,
                type = item.type,
                dayLabel = dayNames[item.dayOfWeek].orEmpty(),
                startTime = item.startTime.toString(),
                endTime = item.endTime.toString(),
                recurrence = item.recurrence,
                occurrenceDate = (item.date ?: fromDate)?.toString().orEmpty(),
                room = item.room.orEmpty(),
                building = item.building.orEmpty(),
                group = item.group.orEmpty(),
                teacher = item.teacherName.orEmpty(),
                note = item.classNote.orEmpty(),
                editFromDate = fromDate
            ), data
        )
    }

    fun update(transform: (ClassEditUiState) -> ClassEditUiState) {
        state.update { transform(it).copy(errors = emptyMap()) }
    }

    fun selectCourse(optionId: Long) {
        val data = editPlanData ?: activePlan.value?.data
        update {
            withActiveOptions(
                it.copy(
                    semesterProgramId = optionId,
                    courseName = it.courseOptions.firstOrNull { option -> option.id == optionId }?.label.orEmpty()
                ), data
            )
        }
    }

    /** „Egzamin” and „Zaliczenie” set „Jednorazowo”; another type brings back the recurrence chosen before. */
    fun selectType(type: String) {
        val current = state.value
        val wasOneOffType = current.type in oneOffClassTypes
        val isOneOffType = type in oneOffClassTypes
        when {
            isOneOffType && !wasOneOffType -> {
                recurrenceBeforeOneOffType = current.recurrence.takeIf { it != Recurrence.ONCE }
                update { it.copy(type = type).withRecurrence(Recurrence.ONCE) }
            }
            !isOneOffType && wasOneOffType -> {
                val restored = recurrenceBeforeOneOffType
                recurrenceBeforeOneOffType = null
                update { state -> state.copy(type = type).let { if (restored != null) it.withRecurrence(restored) else it } }
            }
            else -> update { it.copy(type = type) }
        }
    }

    fun selectRecurrence(recurrence: Recurrence) {
        update { it.withRecurrence(recurrence) }
    }

    fun save() = save(confirmedHiddenData = false)

    fun confirmSaveWithHiddenData() {
        if (state.value.isSaving) return
        state.update { it.copy(pendingHiddenData = null) }
        save(confirmedHiddenData = true)
    }

    fun dismissHiddenData() {
        if (state.value.isSaving) return
        state.update { it.copy(pendingHiddenData = null) }
    }

    private fun save(confirmedHiddenData: Boolean) {
        if (state.value.isSaving) return
        if (fromDate != null && !hasUnsavedChanges()) {
            requestClose()
            return
        }
        val data = editPlanData ?: activePlan.value?.data ?: return
        val classId = editingClassId
        val before = data.classes.firstOrNull { it.id == classId }
        val startsOn = fromDate ?: before?.startsOn
        val endsBefore = before?.endsBefore
        val editor = state.value
        val start = editor.startTime.toLocalTimeOrNull()
        val end = editor.endTime.toLocalTimeOrNull()
        val recurrence = editor.recurrence
        val date = editor.occurrenceDate.toLocalDateOrNull()
        // A one-off class takes its weekday from its date; the form hides the day field then.
        val dayOfWeek = if (recurrence == Recurrence.ONCE) {
            date?.dayOfWeek
        } else {
            dayNames.entries.firstOrNull { it.value == editor.dayLabel }?.key
        }
        val assignmentId = editor.semesterProgramId
        val assignment = assignmentId?.let { id ->
            data.semesterPrograms.firstOrNull { it.id == id }
        }
        val calendar = data.calendarForAssignment(assignment?.id)
        val validation = ClassValidator.validate(
            ClassForm(
                name = editor.name,
                semesterProgramId = assignmentId,
                startTime = start,
                endTime = end,
                recurrence = recurrence,
                date = date
            )
        )
        val errors = buildMap {
            if (ClassValidationError.NAME_REQUIRED in validation.errors) {
                put(ClassEditField.Name, FieldErrorUi("Podaj nazwę przedmiotu."))
            }
            if (ClassValidationError.PROGRAM_REQUIRED in validation.errors) {
                put(ClassEditField.Course, FieldErrorUi(FormErrorTexts.ProgramRequired))
            }
            if (ClassValidationError.START_TIME_REQUIRED in validation.errors) {
                put(ClassEditField.StartTime, FieldErrorUi("Podaj godzinę rozpoczęcia."))
            }
            if (ClassValidationError.END_TIME_REQUIRED in validation.errors) {
                put(ClassEditField.EndTime, FieldErrorUi("Podaj godzinę zakończenia."))
            }
            if (
                ClassValidationError.END_NOT_AFTER_START in validation.errors ||
                ClassValidationError.CROSSES_MIDNIGHT in validation.errors
            ) {
                put(ClassEditField.EndTime, FieldErrorUi(FormErrorTexts.EndNotAfterStart))
            }
            if (ClassValidationError.DATE_REQUIRED in validation.errors) {
                put(ClassEditField.Date, FieldErrorUi("Podaj datę zajęć jednorazowych."))
            }
            if (recurrence == Recurrence.ONCE && date != null) {
                if (!dateInCalendar(date, calendar)) {
                    put(ClassEditField.Date, FieldErrorUi(FormErrorTexts.DateOutsideCalendar))
                } else if (!classPeriodIncludes(date, startsOn, endsBefore)) {
                    put(ClassEditField.Date, FieldErrorUi("Data musi należeć do okresu edytowanej serii."))
                }
            }
            if (recurrence != Recurrence.ONCE && dayOfWeek == null) {
                put(ClassEditField.Day, FieldErrorUi("Wybierz dzień tygodnia."))
            }
            if (editor.type.isBlank()) {
                put(ClassEditField.Type, FieldErrorUi("Wybierz typ zajęć."))
            } else if (editor.type in oneOffClassTypes && recurrence != Recurrence.ONCE) {
                put(ClassEditField.Type, FieldErrorUi("${editor.type} może być tylko zajęciami jednorazowymi."))
            }
        }
        if (errors.isNotEmpty() || assignment == null || start == null || end == null || dayOfWeek == null) {
            state.update { it.copy(errors = errors) }
            return
        }

        val record = ClassRecord(
            id = classId ?: 0,
            semesterId = data.semester.id,
            semesterProgramId = assignment.id,
            name = editor.name.trim(),
            type = editor.type,
            teacherName = editor.teacher.trim().ifEmpty { null },
            dayOfWeek = dayOfWeek,
            startTime = start,
            endTime = end,
            room = editor.room.trim().ifEmpty { null },
            building = editor.building.trim().ifEmpty { null },
            group = editor.group.trim().ifEmpty { null },
            recurrence = recurrence,
            date = if (recurrence == Recurrence.ONCE) date else null,
            classNote = editor.note.trim().ifEmpty { null },
            startsOn = startsOn,
            endsBefore = endsBefore
        )
        if (before != null) {
            val after = before.withSchedule(record)
            if ((startsOn != null || endsBefore != null) && calendar != null &&
                !after.hasBaseOccurrenceInPeriod(calendar, data.weekOverrides)
            ) {
                val field = if (calendar.startDate >= (endsBefore ?: LocalDate.MAX) ||
                    calendar.endDate < (startsOn ?: LocalDate.MIN)
                ) ClassEditField.Course else ClassEditField.Day
                state.update {
                    it.copy(errors = mapOf(field to FieldErrorUi("W okresie edycji nie ma terminu dla tych ustawień.")))
                }
                return
            }
            val impact = if (confirmedHiddenData) null else data.classEditImpact(before, after, fromDate)
            if (impact != null && !impact.isEmpty) {
                state.update {
                    it.copy(pendingHiddenData = HiddenDataWarningUi(impact.changeCount, impact.noteCount))
                }
                return
            }
        }
        val successMessage = if (classId == null) "Dodano zajęcia" else "Zapisano zmiany zajęć"
        state.update { it.copy(isSaving = true) }
        viewModelScope.launchUiOperation(
            feedbackSink = feedbackSink,
            errorMessage = "Nie udało się zapisać zajęć.",
            onFinish = { state.update { it.copy(isSaving = false) } }
        ) {
            if (fromDate == null) scheduleRepository.saveClass(record) else scheduleRepository.editClassFrom(record, fromDate)
            editingClassId = null
            state.value = withActiveOptions(defaultClassEditState())
            feedbackSink.publish(UiFeedback(successMessage, UiFeedbackKind.Success))
            effectsChannel.trySend(if (fromDate == null) ClassEditEffect.CloseEditor else ClassEditEffect.CloseSplitEditor)
        }
    }

    private suspend fun freshActivePlanData(): ActivePlanData? =
        semesterRepository.observeActiveSemester().first()?.let { semester ->
            scheduleRepository.observeActivePlanData(semester.id).first()
        }.also { editPlanData = it }

    private fun withActiveOptions(
        value: ClassEditUiState,
        data: ActivePlanData? = activePlan.value?.data
    ): ClassEditUiState {
        val calendar = data?.calendarForAssignment(value.semesterProgramId)
        val existing = data?.classes?.firstOrNull { it.id == editingClassId }
        val startsOn = fromDate ?: existing?.startsOn
        val endsOn = existing?.endsBefore?.minusDays(1)
        return value.copy(
            courseOptions = data?.courseOptions(activePlan.value?.display?.hiddenProgramIds.orEmpty()).orEmpty(),
            semesterStartDate = calendar?.startDate?.let { maxOf(it, startsOn ?: it).toString() },
            semesterEndDate = calendar?.endDate?.let { minOf(it, endsOn ?: it).toString() }
        )
    }
}

private fun ClassItem.withSchedule(record: ClassRecord): ClassItem = copy(
    semesterProgramId = record.semesterProgramId,
    dayOfWeek = record.dayOfWeek,
    startTime = record.startTime,
    endTime = record.endTime,
    recurrence = record.recurrence,
    date = record.date,
    startsOn = record.startsOn,
    endsBefore = record.endsBefore
)

private fun ActivePlanData.classEditImpact(before: ClassItem, after: ClassItem, fromDate: LocalDate?): ClassEditImpact =
    hiddenByClassEdit(
        before = before,
        after = after,
        beforeCalendar = calendarForAssignment(before.semesterProgramId),
        afterCalendar = calendarForAssignment(after.semesterProgramId),
        overrides = weekOverrides,
        changes = occurrenceChanges,
        notes = occurrenceNotes,
        fromDate = fromDate
    )

private fun ActivePlanData.courseOptions(hiddenProgramIds: Set<Long>): List<ClassCourseOptionUi> =
    semesterPrograms.mapNotNull { assignment ->
        val program = courses.firstOrNull { it.id == assignment.studyProgramId }
            ?: return@mapNotNull null
        ClassCourseOptionUi(assignment.id, program.name, isHidden = program.id in hiddenProgramIds)
    }

private fun defaultClassEditState() = ClassEditUiState()

// Drafts saved before the form kept `Recurrence` stored the old option ids under "recurrenceId".
private fun legacyRecurrenceFromId(id: String?): Recurrence = when (id) {
    "a_week" -> Recurrence.A_WEEK
    "b_week" -> Recurrence.B_WEEK
    "once" -> Recurrence.ONCE
    else -> Recurrence.EVERY_WEEK
}

private const val KEY_EDITING_CLASS_ID = "class_edit_editing_class_id"
private const val KEY_OPEN_STATE = "class_edit_open_state"
private const val KEY_DRAFT = "class_edit_draft"
private const val KEY_BASELINE = "class_edit_baseline"
private const val KEY_RECURRENCE_BEFORE_ONE_OFF = "class_edit_recurrence_before_one_off"

/** Leaving „Jednorazowo” takes the weekday from the chosen date, because the form hides the day for one-off classes. */
private fun ClassEditUiState.withRecurrence(recurrence: Recurrence): ClassEditUiState {
    val dateDay = occurrenceDate.toLocalDateOrNull()?.dayOfWeek
    val leavesOnce = this.recurrence == Recurrence.ONCE && recurrence != Recurrence.ONCE
    return copy(
        recurrence = recurrence,
        dayLabel = if (leavesOnce && dateDay != null) dayNames.getValue(dateDay) else dayLabel
    )
}

// Only the values typed by the user are stored; options and calendar ranges come from Room.
private val draftFields: List<Pair<String, (ClassEditUiState) -> String?>> = listOf(
    "title" to { it.title },
    "name" to { it.name },
    "courseName" to { it.courseName },
    "semesterProgramId" to { it.semesterProgramId?.toString() },
    "type" to { it.type },
    "dayLabel" to { it.dayLabel },
    "startTime" to { it.startTime },
    "endTime" to { it.endTime },
    "recurrence" to { it.recurrence.name },
    "occurrenceDate" to { it.occurrenceDate },
    "room" to { it.room },
    "building" to { it.building },
    "group" to { it.group },
    "teacher" to { it.teacher },
    "note" to { it.note }
)

private val comparedDraftFields = draftFields.filter { it.first != "title" && it.first != "courseName" }

private fun ClassEditUiState.comparableDraft(): HashMap<String, String> =
    HashMap(comparedDraftFields.associate { it.first to it.second(this).orEmpty().trim() })

private fun SavedStateHandle.storeClassEditDraft(value: ClassEditUiState) {
    set(KEY_DRAFT, true)
    draftFields.forEach { (key, read) -> set("$KEY_DRAFT.$key", read(value)) }
}

private fun SavedStateHandle.restoreClassEditDraft(): ClassEditUiState? {
    if (get<Boolean>(KEY_DRAFT) != true) return null
    fun field(key: String): String? = get<String>("$KEY_DRAFT.$key")
    val recurrence = field("recurrence")?.let { Recurrence.valueOf(it) }
        ?: legacyRecurrenceFromId(field("recurrenceId"))
    return defaultClassEditState().copy(
        title = field("title") ?: "Dodaj zajęcia",
        name = field("name").orEmpty(),
        courseName = field("courseName").orEmpty(),
        semesterProgramId = field("semesterProgramId")?.toLongOrNull(),
        type = field("type").orEmpty(),
        dayLabel = field("dayLabel").orEmpty(),
        startTime = field("startTime").orEmpty(),
        endTime = field("endTime").orEmpty(),
        recurrence = recurrence,
        occurrenceDate = field("occurrenceDate").orEmpty(),
        room = field("room").orEmpty(),
        building = field("building").orEmpty(),
        group = field("group").orEmpty(),
        teacher = field("teacher").orEmpty(),
        note = field("note").orEmpty()
    )
}
