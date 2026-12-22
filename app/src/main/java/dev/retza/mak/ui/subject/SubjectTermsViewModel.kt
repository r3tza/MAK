package dev.retza.mak.ui.subject

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.retza.mak.data.ActivePlanSource
import dev.retza.mak.domain.ActivePlanData
import dev.retza.mak.domain.ActivePlanInputs
import dev.retza.mak.domain.ActivePlanProvider
import dev.retza.mak.domain.OccurrencePhase
import dev.retza.mak.domain.OccurrenceStatus
import dev.retza.mak.domain.PlannedOccurrence
import dev.retza.mak.domain.SubjectKey
import dev.retza.mak.domain.phaseAt
import dev.retza.mak.domain.subjectKey
import dev.retza.mak.domain.subjectTerms
import dev.retza.mak.domain.visibleTo
import dev.retza.mak.ui.AppLocale
import dev.retza.mak.ui.CurrentMoment
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.components.label
import dev.retza.mak.ui.components.toUi
import dev.retza.mak.ui.edit.classTypeOptions
import dev.retza.mak.ui.fullDateFormatter
import dev.retza.mak.ui.monthFormatter
import dev.retza.mak.ui.rowDateFormatter
import dev.retza.mak.ui.shortWeekdayFormatter
import dev.retza.mak.ui.timeFormatter
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.core.annotation.KoinViewModel

@Immutable
data class SubjectTermsUiState(
    val isLoading: Boolean = false,
    val subjectName: String = "",
    val courseName: String = "",
    val courseColor: String? = null,
    val countLabel: String = "",
    /** Share of the counted terms that are over; null when every term is cancelled. */
    val pastFraction: Float? = null,
    /** Empty when the subject has one type, so there is nothing to choose. */
    val typeOptions: List<String> = emptyList(),
    /** Null for all types. */
    val selectedType: String? = null,
    val items: List<SubjectTermsItem> = emptyList(),
    /** False when the plan leaves these classes out, because the details show only terms of the plan. */
    val opensDetails: Boolean = true,
    /** Position in [items] where the list opens. */
    val firstShownIndex: Int = 0
)

@Immutable
sealed interface SubjectTermsItem {
    data class Month(val label: String) : SubjectTermsItem

    data class Term(
        val id: String,
        val dayLabel: String,
        val weekdayLabel: String,
        val timeLabel: String,
        val detailsLabel: String,
        val status: OccurrenceStatusUi,
        val statusLabel: String?,
        val isPast: Boolean,
        /** "Teraz" or "Najbliższy termin" on the one term the list opens at; null on the others. */
        val nearestLabel: String?,
        val description: String
    ) : SubjectTermsItem
}

@KoinViewModel
class SubjectTermsViewModel(
    activePlanSource: ActivePlanSource,
    currentMoment: CurrentMoment,
    private val activePlanProvider: ActivePlanProvider,
    private val savedState: SavedStateHandle
) : ViewModel() {
    // Given by „Wszystkie zajęcia” of a semester, which can be inactive.
    private val semesterId: Long? = savedState.get<String>("semesterId")?.toLongOrNull()

    // Resolved only when the plan changes; the type and the minute tick work on the resolved terms.
    private val terms = (semesterId?.let(activePlanSource::observe) ?: activePlanSource.observeActive())
        .map { inputs -> inputs?.let(::resolveTerms).orEmpty() }

    /** Classes of the active semester without the programs hidden on this phone. */
    private val plannedClassIds = activePlanSource.observeActive()
        .map { inputs ->
            inputs?.run { data.visibleTo(display).data.classes.mapTo(mutableSetOf()) { it.id } }.orEmpty()
        }
        .distinctUntilChanged()

    val state: StateFlow<SubjectTermsUiState> = combine(
        terms,
        plannedClassIds,
        savedState.getStateFlow<String?>(SELECTED_TYPE, null),
        currentMoment.moment,
        ::buildState
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SubjectTermsUiState(isLoading = true)
    )

    fun selectType(type: String?) {
        savedState[SELECTED_TYPE] = type
    }

    private fun resolveTerms(inputs: ActivePlanInputs): List<PlannedOccurrence> {
        val data = inputs.data
        // Without classes under the saved key the subject may have a new name.
        val key = savedKey()?.takeIf { saved -> data.classes.any { it.subjectKey() == saved } }
            ?: keyOfOpenedClass(data)
            ?: return emptyList()
        // The semester configuration also lists the programs hidden on this phone.
        val display = if (semesterId == null) inputs.display else inputs.display.copy(hiddenProgramIds = emptySet())
        return activePlanProvider.subjectTerms(data.visibleTo(display), key)
    }

    private fun savedKey(): SubjectKey? {
        val programId = savedState.get<Long>(KEY_PROGRAM) ?: return null
        val name = savedState.get<String>(KEY_NAME) ?: return null
        return SubjectKey(programId, name)
    }

    /** The key is kept, so the list stays when this one class is deleted or split. */
    private fun keyOfOpenedClass(data: ActivePlanData): SubjectKey? {
        val classId = savedState.get<Long>("classId")
        val key = data.classes.firstOrNull { it.id == classId }?.subjectKey() ?: return null
        savedState[KEY_PROGRAM] = key.semesterProgramId
        savedState[KEY_NAME] = key.normalizedName
        return key
    }

    private companion object {
        const val KEY_PROGRAM = "subjectProgramId"
        const val KEY_NAME = "subjectName"
        const val SELECTED_TYPE = "selectedType"
    }
}

private fun buildState(
    allTerms: List<PlannedOccurrence>,
    plannedClassIds: Set<Long>,
    chosenType: String?,
    moment: LocalDateTime
): SubjectTermsUiState {
    if (allTerms.isEmpty()) return SubjectTermsUiState()
    val present = allTerms.mapTo(mutableSetOf()) { it.classItem.type }
    val types = classTypeOptions.filter { it in present } + (present - classTypeOptions.toSet())
    val typeOptions = if (types.size > 1) types else emptyList()
    // A chosen type can disappear when its classes are edited or deleted.
    val selectedType = chosenType?.takeIf { it in typeOptions }
    val shown = if (selectedType == null) allTerms else allTerms.filter { it.classItem.type == selectedType }

    val held = shown.filter { it.status != OccurrenceStatus.CANCELLED }
    val remaining = held.filter { it.phaseAt(moment) != OccurrencePhase.PAST }
    val nearest = remaining.firstOrNull()
    val showType = typeOptions.isNotEmpty() && selectedType == null

    val items = mutableListOf<SubjectTermsItem>()
    var firstShownIndex: Int? = null
    shown.groupBy { YearMonth.from(it.date) }.forEach { (month, monthTerms) ->
        val headingIndex = items.size
        items += SubjectTermsItem.Month(
            month.atDay(1).format(monthFormatter).replaceFirstChar { it.titlecase(AppLocale) }
        )
        monthTerms.forEachIndexed { index, term ->
            if (term === nearest) firstShownIndex = if (index == 0) headingIndex else items.size
            items += term.toItem(showType, isNearest = term === nearest, moment)
        }
    }
    // A subject belongs to one program, so every term has the same one.
    val program = allTerms.first().studyProgram
    return SubjectTermsUiState(
        subjectName = allTerms.first().name.trim(),
        courseName = program?.name.orEmpty(),
        courseColor = program?.color,
        countLabel = "Pozostałe terminy: ${remaining.size} z ${held.size}",
        pastFraction = if (held.isEmpty()) null else (held.size - remaining.size).toFloat() / held.size,
        typeOptions = typeOptions,
        selectedType = selectedType,
        items = items,
        opensDetails = allTerms.any { it.classId in plannedClassIds },
        firstShownIndex = firstShownIndex ?: items.lastIndex
    )
}

private fun PlannedOccurrence.toItem(
    showType: Boolean,
    isNearest: Boolean,
    moment: LocalDateTime
): SubjectTermsItem.Term {
    val statusUi = status.toUi()
    val phase = phaseAt(moment)
    val isPast = phase == OccurrencePhase.PAST
    val nearestLabel = when {
        !isNearest -> null
        phase == OccurrencePhase.CURRENT -> "Teraz"
        else -> "Najbliższy termin"
    }
    val time = "${startTime.format(timeFormatter)}-${endTime.format(timeFormatter)}"
    fun statusLabel(dateFormatter: DateTimeFormatter): String? = when (statusUi) {
        OccurrenceStatusUi.Scheduled -> null
        OccurrenceStatusUi.Moved -> "${statusUi.label()}, pierwotnie ${originalDate.format(dateFormatter)}"
        else -> statusUi.label()
    }
    return SubjectTermsItem.Term(
        id = id,
        dayLabel = date.dayOfMonth.toString(),
        weekdayLabel = date.format(shortWeekdayFormatter),
        timeLabel = time,
        detailsLabel = listOfNotNull(classItem.type.takeIf { showType }, room).joinToString(", "),
        status = statusUi,
        statusLabel = statusLabel(rowDateFormatter),
        isPast = isPast,
        nearestLabel = nearestLabel,
        description = listOfNotNull(
            nearestLabel,
            date.format(fullDateFormatter),
            time,
            classItem.type,
            room,
            statusLabel(fullDateFormatter),
            "minione".takeIf { isPast }
        ).joinToString(", ")
    )
}
