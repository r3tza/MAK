package dev.retza.mak.ui.semester

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.retza.mak.data.ActivePlanSource
import dev.retza.mak.domain.ActivePlanInputs
import dev.retza.mak.domain.ClassItem
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.domain.subjectKey
import dev.retza.mak.ui.AppLocale
import dev.retza.mak.ui.components.distinctLabels
import dev.retza.mak.ui.edit.classTypeOptions
import dev.retza.mak.ui.programForAssignment
import dev.retza.mak.ui.shortDateFormatter
import dev.retza.mak.ui.shortDateWithYearFormatter
import dev.retza.mak.ui.shortWeekdayFormatter
import dev.retza.mak.ui.subjectCountLabel
import dev.retza.mak.ui.timeFormatter
import java.text.Collator
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.core.annotation.KoinViewModel

@Immutable
data class SemesterClassesUiState(
    val isLoading: Boolean = false,
    val subjectCount: Int = 0,
    /** Study programs of the semester that have classes. */
    val programs: List<ProgramClassesUi> = emptyList()
)

@Immutable
data class ProgramClassesUi(
    val assignmentId: Long,
    val name: String,
    val color: String,
    val summary: String,
    val subjects: List<SubjectClassesUi>
)

@Immutable
data class SubjectClassesUi(
    /** One of the classes of the subject; it is enough to open the terms of all of them. */
    val classId: Long,
    val name: String,
    val classLabels: List<String>
)

/** Classes of one semester, also an inactive one, by study program and subject (`FEATURES.md`, I-122). */
@KoinViewModel
class SemesterClassesViewModel(
    activePlanSource: ActivePlanSource,
    savedState: SavedStateHandle
) : ViewModel() {
    // The semester form reads its own stream, so a class saved here does not reset an unsaved draft there.
    private val inputs = savedState.get<String>("semesterId")?.toLongOrNull()
        ?.let(activePlanSource::observe)
        ?: flowOf(null)

    val state: StateFlow<SemesterClassesUiState> = inputs
        .map { it?.toSemesterClasses() ?: SemesterClassesUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SemesterClassesUiState(isLoading = true)
        )
}

private fun ActivePlanInputs.toSemesterClasses(): SemesterClassesUiState {
    val classesByAssignment = data.classes.groupBy { it.semesterProgramId }
    val assignments = data.semesterPrograms.filter { it.id in classesByAssignment }
    val programs = assignments.map { assignment ->
        checkNotNull(data.programForAssignment(assignment.id)) { "An assignment must have a study program" }
    }
    val names = distinctLabels(programs.map { it.name })
    val sections = assignments.mapIndexed { index, assignment ->
        val subjects = classesByAssignment.getValue(assignment.id).toSubjects()
        ProgramClassesUi(
            assignmentId = assignment.id,
            name = names[index],
            color = programs[index].color,
            summary = listOfNotNull(
                subjectCountLabel(subjects.size),
                "ukryty na tym telefonie".takeIf { assignment.studyProgramId in display.hiddenProgramIds }
            ).joinToString(", "),
            subjects = subjects
        )
    }
    return SemesterClassesUiState(subjectCount = sections.sumOf { it.subjects.size }, programs = sections)
}

private fun List<ClassItem>.toSubjects(): List<SubjectClassesUi> {
    val names = Collator.getInstance(AppLocale)
    return groupBy { it.subjectKey() }.values
        .map { classes ->
            val sorted = classes.sortedWith(classOrder)
            SubjectClassesUi(
                classId = sorted.first().id,
                name = sorted.first().name.trim(),
                classLabels = sorted.toLabels()
            )
        }
        .sortedWith { first, second -> names.compare(first.name, second.name) }
}

/** Recurring classes by type, day and time, then the one-off ones by date. */
private val classOrder: Comparator<ClassItem> = compareBy(
    { it.date ?: LocalDate.MIN },
    { item -> classTypeOptions.indexOf(item.type).takeIf { it >= 0 } ?: classTypeOptions.size },
    { it.dayOfWeek },
    { it.startTime },
    { it.startsOn ?: LocalDate.MIN }
)

/** Parts of a split series that keep the day and time are one line; a part that differs gives its period. */
private fun List<ClassItem>.toLabels(): List<String> =
    groupBy { it.termLabel() }.map { (label, parts) ->
        listOfNotNull(label, parts.singleOrNull()?.periodLabel()).joinToString(", ")
    }

private fun ClassItem.termLabel(): String {
    val time = "${startTime.format(timeFormatter)}-${endTime.format(timeFormatter)}"
    val weekday = shortWeekdayFormatter.format(dayOfWeek)
    return when (recurrence) {
        Recurrence.EVERY_WEEK -> "$type, $weekday $time"
        Recurrence.A_WEEK -> "$type, $weekday $time, tydzień A"
        Recurrence.B_WEEK -> "$type, $weekday $time, tydzień B"
        Recurrence.ONCE -> listOfNotNull(type, date?.format(shortDateWithYearFormatter), time).joinToString(", ")
    }
}

private fun ClassItem.periodLabel(): String? = listOfNotNull(
    startsOn?.let { "od ${it.format(shortDateFormatter)}" },
    endsBefore?.let { "do ${it.minusDays(1).format(shortDateFormatter)}" }
).joinToString(" ").takeIf { it.isNotEmpty() }
