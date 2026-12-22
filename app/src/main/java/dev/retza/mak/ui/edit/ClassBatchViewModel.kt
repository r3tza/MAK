package dev.retza.mak.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.retza.mak.data.ActivePlanSource
import dev.retza.mak.data.repository.ClassRecord
import dev.retza.mak.data.repository.ScheduleRepository
import dev.retza.mak.data.repository.SemesterRepository
import dev.retza.mak.domain.ActivePlanInputs
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.domain.toLocalDateOrNull
import dev.retza.mak.sync.PlanEditTracker
import dev.retza.mak.ui.PlanEditSession
import dev.retza.mak.ui.calendarForAssignment
import dev.retza.mak.ui.classCountLabel
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.dayNames
import dev.retza.mak.ui.feedback.FeedbackSink
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.feedback.UiFeedbackKind
import dev.retza.mak.ui.feedback.launchUiOperation
import dev.retza.mak.ui.rowDateFormatter
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.core.annotation.KoinViewModel

sealed interface ClassBatchEffect {
    /** The form got new content; the next typing starts at its name field. */
    data object ShowForm : ClassBatchEffect
    data object Saved : ClassBatchEffect
    data object Close : ClassBatchEffect
}

/** Typed values of one class. [semesterProgramId] and [recurrence] are kept for the next class. */
@Serializable
data class ClassBatchForm(
    val semesterProgramId: Long? = null,
    val recurrence: Recurrence = Recurrence.EVERY_WEEK,
    val name: String = "",
    val type: String = "",
    val dayLabel: String = "",
    val date: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val room: String = "",
    val teacher: String = "",
    val building: String = "",
    val group: String = ""
) {
    /** „Egzamin” and „Zaliczenie” are one-off, while [recurrence] waits for the next class of another type. */
    val classRecurrence: Recurrence get() = if (type in oneOffClassTypes) Recurrence.ONCE else recurrence

    val hasTypedData: Boolean
        get() = listOf(name, startTime, endTime, room, teacher, building, group).any { it.isNotBlank() }
}

data class ClassBatchRowUi(
    val id: Long,
    val termLabel: String,
    val name: String,
    val detailsLabel: String,
    val programLabel: String,
    val isEdited: Boolean = false
)

data class ClassBatchUiState(
    val form: ClassBatchForm = ClassBatchForm(),
    val courseOptions: List<ClassCourseOptionUi> = emptyList(),
    val semesterStartDate: LocalDate? = null,
    val semesterEndDate: LocalDate? = null,
    val errors: Map<ClassEditField, FieldErrorUi> = emptyMap(),
    val rows: List<ClassBatchRowUi> = emptyList(),
    val rowToRemove: ClassBatchRowUi? = null,
    val isSaving: Boolean = false,
    val showNotAddedConfirmation: Boolean = false,
    val showDiscardConfirmation: Boolean = false
) {
    val isEditing: Boolean get() = rows.any { it.isEdited }
}

@KoinViewModel
class ClassBatchViewModel(
    private val semesterRepository: SemesterRepository,
    private val scheduleRepository: ScheduleRepository,
    private val feedbackSink: FeedbackSink,
    private val savedState: SavedStateHandle,
    private val activePlanSource: ActivePlanSource,
    planEditTracker: PlanEditTracker
) : ViewModel() {
    // Kept in the saved state, because Android may stop the app while the user reads the timetable elsewhere.
    private var draft: ClassBatchDraft = savedState.get<String>(KEY_DRAFT)?.let(::decodeDraft) ?: ClassBatchDraft()
    private var plan: ActivePlanInputs? = null

    private val mutableState = MutableStateFlow(ClassBatchUiState())
    val state: StateFlow<ClassBatchUiState> = mutableState.asStateFlow()

    private val openState = MutableStateFlow(ClassEditOpenState.Opening)
    val opened: StateFlow<ClassEditOpenState> = openState.asStateFlow()

    private val effectsChannel = Channel<ClassBatchEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()

    // The screen is a draft from its start, so it holds the edit key until the view model is cleared.
    private val editSession = PlanEditSession(
        tracker = planEditTracker,
        scope = viewModelScope,
        refreshBase = {
            plan = semesterRepository.observeActiveSemester().first()?.let { activePlanSource.observe(it.id).first() }
            plan != null
        },
        hasDraft = { true }
    )

    override fun onCleared() {
        editSession.close()
    }

    suspend fun openOnce() {
        if (openState.value != ClassEditOpenState.Opening) return
        if (!editSession.admitForm()) {
            openState.value = ClassEditOpenState.Missing
            return
        }
        val programs = checkNotNull(plan) { "An admitted form has plan data" }.data.semesterPrograms
        val form = draft.form
        setDraft(
            if (programs.any { it.id == form.semesterProgramId }) draft
            else draft.copy(form = form.copy(semesterProgramId = programs.singleOrNull()?.id))
        )
        openState.value = ClassEditOpenState.Open
    }

    fun update(transform: (ClassBatchForm) -> ClassBatchForm) {
        if (state.value.isSaving) return
        val before = draft.form
        val after = transform(before)
        // Leaving a one-off class takes the weekday from its date, as in the class form.
        val dateDay = before.date.toLocalDateOrNull()?.dayOfWeek
        val leavesOnce = before.classRecurrence == Recurrence.ONCE && after.classRecurrence != Recurrence.ONCE
        setDraft(
            draft.copy(
                form = if (leavesOnce && dateDay != null) after.copy(dayLabel = dayNames.getValue(dateDay)) else after
            )
        )
    }

    /** „Dodaj do listy”, or „Zapisz zmiany” while a row is edited. */
    fun submitForm() {
        if (state.value.isSaving) return
        val data = plan?.data ?: return
        val form = draft.form
        val assignment = data.semesterPrograms.firstOrNull { it.id == form.semesterProgramId }
        val errors = classFormErrors(form.toInput(assignment?.id), data.calendarForAssignment(assignment?.id))
        if (errors.isNotEmpty()) {
            mutableState.update { it.copy(errors = errors) }
            return
        }
        val editedId = draft.editedId
        if (editedId != null) {
            setDraft(
                draft.copy(items = draft.items.map { if (it.id == editedId) it.copy(form = form) else it }).withoutEdit()
            )
        } else {
            val id = (draft.items.maxOfOrNull { it.id } ?: 0L) + 1
            setDraft(
                draft.copy(
                    items = draft.items + ClassBatchItem(id, form),
                    form = form.copy(
                        name = "", startTime = "", endTime = "", room = "", teacher = "", building = "", group = ""
                    )
                )
            )
            effectsChannel.trySend(ClassBatchEffect.ShowForm)
        }
    }

    /** Only one row is edited at a time, so its unsaved values are never replaced by another row. */
    fun startEdit(id: Long) {
        if (state.value.isSaving || draft.editedId != null) return
        val item = draft.items.firstOrNull { it.id == id } ?: return
        setDraft(draft.copy(form = item.form, editedId = id, setAsideForm = draft.form))
        effectsChannel.trySend(ClassBatchEffect.ShowForm)
    }

    fun cancelEdit() {
        if (state.value.isSaving) return
        setDraft(draft.withoutEdit())
    }

    fun requestRemoval(id: Long) {
        if (state.value.isSaving) return
        mutableState.update { current -> current.copy(rowToRemove = current.rows.firstOrNull { it.id == id }) }
    }

    fun confirmRemoval() {
        val id = state.value.rowToRemove?.id ?: return
        val errors = state.value.errors
        val rest = draft.copy(items = draft.items.filter { it.id != id })
        if (draft.editedId == id) setDraft(rest.withoutEdit()) else setDraft(rest, errors)
        dismissRemoval()
    }

    fun dismissRemoval() {
        mutableState.update { it.copy(rowToRemove = null) }
    }

    fun save() {
        if (draft.form.hasTypedData && canSave()) {
            mutableState.update { it.copy(showNotAddedConfirmation = true) }
        } else {
            saveList()
        }
    }

    fun confirmSaveWithoutForm() {
        dismissSaveWithoutForm()
        saveList()
    }

    fun dismissSaveWithoutForm() {
        mutableState.update { it.copy(showNotAddedConfirmation = false) }
    }

    private fun canSave(): Boolean = !state.value.isSaving && draft.editedId == null && draft.items.isNotEmpty()

    private fun saveList() {
        if (!canSave()) return
        val semesterId = plan?.data?.semester?.id ?: return
        val records = draft.items.map { it.form.toRecord(semesterId) }
        mutableState.update { it.copy(isSaving = true) }
        viewModelScope.launchUiOperation(
            feedbackSink = feedbackSink,
            errorMessage = "Nie udało się zapisać zajęć.",
            onFinish = { mutableState.update { it.copy(isSaving = false) } }
        ) {
            scheduleRepository.saveNewClasses(records)
            setDraft(ClassBatchDraft())
            feedbackSink.publish(UiFeedback("Dodano ${classCountLabel(records.size)}", UiFeedbackKind.Success))
            effectsChannel.trySend(ClassBatchEffect.Saved)
        }
    }

    fun requestClose() {
        if (state.value.isSaving) return
        if (draft.items.isNotEmpty() || draft.form.hasTypedData) {
            mutableState.update { it.copy(showDiscardConfirmation = true) }
        } else {
            effectsChannel.trySend(ClassBatchEffect.Close)
        }
    }

    fun confirmDiscard() {
        dismissDiscard()
        effectsChannel.trySend(ClassBatchEffect.Close)
    }

    fun dismissDiscard() {
        mutableState.update { it.copy(showDiscardConfirmation = false) }
    }

    private fun setDraft(value: ClassBatchDraft, errors: Map<ClassEditField, FieldErrorUi> = emptyMap()) {
        draft = value
        savedState[KEY_DRAFT] = Json.encodeToString(ClassBatchDraft.serializer(), value)
        val data = plan?.data
        val options = data?.courseOptions(plan?.display?.hiddenProgramIds.orEmpty()).orEmpty()
        val calendar = data?.calendarForAssignment(value.form.semesterProgramId)
        mutableState.update {
            it.copy(
                form = value.form,
                courseOptions = options,
                semesterStartDate = calendar?.startDate,
                semesterEndDate = calendar?.endDate,
                errors = errors,
                rows = value.items.sortedWith(listOrder).map { item -> item.toRow(options, item.id == value.editedId) }
            )
        }
    }
}

@Serializable
private data class ClassBatchItem(val id: Long, val form: ClassBatchForm)

/** [setAsideForm] waits for the end of the edit of the row [editedId]. */
@Serializable
private data class ClassBatchDraft(
    val form: ClassBatchForm = ClassBatchForm(),
    val items: List<ClassBatchItem> = emptyList(),
    val editedId: Long? = null,
    val setAsideForm: ClassBatchForm? = null
) {
    fun withoutEdit(): ClassBatchDraft = copy(form = setAsideForm ?: form, editedId = null, setAsideForm = null)
}

private fun decodeDraft(json: String): ClassBatchDraft? =
    runCatching { Json.decodeFromString(ClassBatchDraft.serializer(), json) }.getOrNull()

private fun ClassBatchForm.toInput(programId: Long? = semesterProgramId) = ClassFormInput(
    name = name,
    semesterProgramId = programId,
    type = type,
    recurrence = classRecurrence,
    dayLabel = dayLabel,
    date = date,
    startTime = startTime,
    endTime = endTime
)

private fun ClassBatchForm.toRecord(semesterId: Long): ClassRecord {
    val input = toInput()
    return ClassRecord(
        semesterId = semesterId,
        semesterProgramId = checkNotNull(semesterProgramId) { "A listed class has a study program" },
        name = name.trim(),
        type = type,
        teacherName = teacher.trim().ifEmpty { null },
        dayOfWeek = checkNotNull(input.dayOfWeek) { "A listed class has a weekday" },
        startTime = checkNotNull(input.start) { "A listed class has a start time" },
        endTime = checkNotNull(input.end) { "A listed class has an end time" },
        room = room.trim().ifEmpty { null },
        building = building.trim().ifEmpty { null },
        group = group.trim().ifEmpty { null },
        recurrence = input.recurrence,
        date = input.date,
        classNote = null
    )
}

// Recurring classes from Monday to Sunday, then one-off classes by date.
private val listOrder: Comparator<ClassBatchItem> = compareBy(
    { it.form.toInput().date },
    { it.form.toInput().dayOfWeek },
    { it.form.toInput().start },
    { it.form.name.trim() }
)

private fun ClassBatchItem.toRow(options: List<ClassCourseOptionUi>, isEdited: Boolean): ClassBatchRowUi {
    val input = form.toInput()
    val dayLabel = input.date?.format(rowDateFormatter) ?: form.dayLabel
    return ClassBatchRowUi(
        id = id,
        termLabel = "$dayLabel, ${form.startTime}-${form.endTime}",
        name = form.name.trim(),
        detailsLabel = listOf(form.type, form.room.trim()).filter { it.isNotEmpty() }.joinToString(", "),
        programLabel = listOfNotNull(
            options.firstOrNull { it.id == form.semesterProgramId }?.label,
            input.recurrence.formLabel()
        ).joinToString(", "),
        isEdited = isEdited
    )
}

private const val KEY_DRAFT = "class_batch_draft"
