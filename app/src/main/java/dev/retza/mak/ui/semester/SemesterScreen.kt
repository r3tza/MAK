package dev.retza.mak.ui.semester

import dev.retza.mak.domain.WeekOverrideScope
import dev.retza.mak.domain.WeekType
import dev.retza.mak.ui.components.DefaultCourseColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.retza.mak.ui.components.FieldError
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.components.MakActionMenu
import dev.retza.mak.ui.components.MakColorDot
import dev.retza.mak.ui.components.MakConfirmDeletionDialog
import dev.retza.mak.ui.components.MakDatePickerField
import dev.retza.mak.ui.components.MakDialog
import dev.retza.mak.ui.components.MakDialogAction
import dev.retza.mak.ui.components.MakEmptyState
import dev.retza.mak.ui.components.MakField
import dev.retza.mak.ui.components.MakFieldPair
import dev.retza.mak.ui.components.MakHelperText
import dev.retza.mak.ui.components.MakNoteBanner
import dev.retza.mak.ui.components.MakNoteRole
import dev.retza.mak.ui.components.MakPrimaryAction
import dev.retza.mak.ui.components.MakRowTitle
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakScreenIntro
import dev.retza.mak.ui.components.MakSecondaryAction
import dev.retza.mak.ui.components.MakSelectField
import dev.retza.mak.ui.components.distinctLabels
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.MakTextAction
import dev.retza.mak.ui.components.WeekOverrideScopeChoice
import dev.retza.mak.ui.components.WeekTypeSelectField
import dev.retza.mak.ui.components.makRowFocus
import dev.retza.mak.ui.longDateFormatter
import dev.retza.mak.ui.subjectCountLabel
import dev.retza.mak.text.polishPlural
import dev.retza.mak.domain.toLocalDateOrNull
import java.time.LocalDate
import dev.retza.mak.ui.components.parseHexColor

data class SemesterFormUiState(
    val name: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val firstWeek: WeekType = WeekType.A,
    val nameError: String? = null,
    val startDateError: String? = null,
    val endDateError: String? = null,
    val dateRangeError: String? = null,
    val isSaving: Boolean = false
)

data class WeekOverrideUi(
    val id: Long,
    val weekStartDate: String,
    val weekType: WeekType,
    val scope: WeekOverrideScope
)

data class WeekOverrideFormUiState(
    val id: Long? = null,
    val weekStartDate: String = "",
    val weekType: WeekType = WeekType.A,
    val scope: WeekOverrideScope = WeekOverrideScope.ONE_WEEK,
    val weekStartDateError: String? = null,
    val isSaving: Boolean = false,
    val isOpen: Boolean = false
) {
    val isEditing: Boolean
        get() = id != null
}

enum class CourseCalendarModeUi {
    SHARED,
    SEPARATE
}

enum class CourseProgramModeUi {
    NEW,
    EXISTING
}

data class SemesterCourseUi(
    val assignmentId: Long,
    val programId: Long,
    val name: String,
    val color: String,
    val calendarId: Long?,
    val calendarLabel: String,
    val sharesCalendar: Boolean
)

data class SemesterCalendarUi(
    val id: Long,
    val startDate: String,
    val endDate: String,
    val rangeLabel: String,
    val firstWeek: WeekType,
    val courseNames: List<String>
)

data class SemesterProgramOptionUi(
    val id: Long,
    val name: String,
    val color: String
)

data class CourseDeletionUi(
    val assignmentId: Long,
    val programName: String,
    val classCount: Int
)

data class ReconnectCalendarUi(
    val assignmentId: Long,
    val calendarId: Long,
    val programName: String,
    val sourceBecomesUnused: Boolean
)

data class SemesterScreenUiState(
    val semester: SemesterFormUiState = SemesterFormUiState(),
    // The form as last read from Room; a difference is an unsaved draft.
    val loadedSemester: SemesterFormUiState = SemesterFormUiState(),
    val overrides: List<WeekOverrideUi> = emptyList(),
    val overrideForm: WeekOverrideFormUiState = WeekOverrideFormUiState(),
    val overrideCount: Int = 0,
    val freeDaysSummary: String = "Brak",
    val courseItems: List<SemesterCourseUi> = emptyList(),
    val calendars: List<SemesterCalendarUi> = emptyList(),
    val selectedCalendarId: Long? = null,
    val courseNameDraft: String = "",
    val courseColorDraft: String = DefaultCourseColor,
    val courseCalendarMode: CourseCalendarModeUi = CourseCalendarModeUi.SHARED,
    val courseCalendarId: Long? = null,
    val courseProgramMode: CourseProgramModeUi = CourseProgramModeUi.NEW,
    val courseProgramId: Long? = null,
    val courseProgramOptions: List<SemesterProgramOptionUi> = emptyList(),
    val courseNameError: String? = null,
    val isAddingCourse: Boolean = false,
    val isDeletingCourse: Boolean = false,
    val isPreparingCourseDeletion: Boolean = false,
    val isDeletingOverride: Boolean = false,
    val isDeletingCalendar: Boolean = false,
    val isSeparatingCalendar: Boolean = false,
    val isReconnectingCalendar: Boolean = false,
    val pendingReconnect: ReconnectCalendarUi? = null,
    val pendingCourseDeletion: CourseDeletionUi? = null,
    val pendingOverrideDeletion: WeekOverrideUi? = null,
    val pendingCalendarDeletion: SemesterCalendarUi? = null,
    val reconnectError: String? = null,
)

/** An unsaved draft or open confirmation that a downloaded plan must not replace. */
fun SemesterScreenUiState.hasPlanDraft(): Boolean =
    semester.isSaving || isPreparingCourseDeletion ||
        semester.name != loadedSemester.name || semester.startDate != loadedSemester.startDate ||
        semester.endDate != loadedSemester.endDate || semester.firstWeek != loadedSemester.firstWeek ||
        overrideForm.isOpen || pendingOverrideDeletion != null || pendingCourseDeletion != null ||
        pendingCalendarDeletion != null || pendingReconnect != null

@Composable
fun SemesterScreen(
    state: SemesterScreenUiState,
    subjectCount: Int,
    onSemesterNameChanged: (String) -> Unit,
    onSemesterStartDateChanged: (String) -> Unit,
    onSemesterEndDateChanged: (String) -> Unit,
    onSemesterFirstWeekChanged: (WeekType) -> Unit,
    onSaveSemester: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenClasses: () -> Unit,
    onOpenOverrides: () -> Unit,
    onOpenFreeDays: () -> Unit,
    onOpenCalendars: () -> Unit,
    modifier: Modifier = Modifier
) {
    MakScreenContent(
        modifier = modifier.verticalScroll(rememberScrollState())
    ) {
        SemesterForm(
            state = state.semester,
            showDates = state.calendars.size <= 1,
            onNameChanged = onSemesterNameChanged,
            onStartDateChanged = onSemesterStartDateChanged,
            onEndDateChanged = onSemesterEndDateChanged,
            onFirstWeekChanged = onSemesterFirstWeekChanged,
            onSave = onSaveSemester
        )
        if (state.calendars.size > 1) {
            MakNoteBanner(
                title = "Różne kalendarze",
                subtitle = "Kierunki używają różnych zakresów dat i rytmów A/B. " +
                    "Zmień daty na ekranie Kalendarze.",
                role = MakNoteRole.Neutral
            )
        }
        SemesterNavigationRow(
            title = "Kierunki",
            countLabel = state.courseItems.size.let {
                "$it ${polishPlural(it, "kierunek", "kierunki", "kierunków")}"
            },
            onClick = onOpenCourses
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = MakSpacing.md),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        SemesterNavigationRow(
            title = "Wszystkie zajęcia",
            countLabel = subjectCountLabel(subjectCount),
            onClick = onOpenClasses
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = MakSpacing.md),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        SemesterNavigationRow(
            title = "Korekty tygodni",
            countLabel = state.overrideCount.let {
                "$it ${polishPlural(it, "korekta", "korekty", "korekt")}"
            },
            onClick = onOpenOverrides
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = MakSpacing.md),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        SemesterNavigationRow(
            title = "Dni wolne",
            countLabel = state.freeDaysSummary,
            onClick = onOpenFreeDays
        )
        if (state.calendars.size > 1) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = MakSpacing.md),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            SemesterNavigationRow(
                title = "Kalendarze",
                countLabel = state.calendars.size.let {
                    "$it ${polishPlural(it, "kalendarz", "kalendarze", "kalendarzy")}"
                },
                onClick = onOpenCalendars
            )
        }
    }
}

@Composable
private fun SemesterNavigationRow(
    title: String,
    countLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .makRowFocus()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MakSpacing.md, vertical = MakSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = "Otwórz $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SemesterCoursesScreen(
    state: SemesterScreenUiState,
    onAddCourse: () -> Unit,
    onEditCourse: (Long) -> Unit,
    onDeleteCourse: (Long) -> Unit,
    onConfirmCourseDeletion: () -> Unit,
    onCancelCourseDeletion: () -> Unit,
    modifier: Modifier = Modifier
) {
    MakScreenContent(modifier = modifier.verticalScroll(rememberScrollState())) {
        MakScreenIntro("Kierunki mogą współdzielić kalendarz albo używać własnego.")
        CoursesBlock(
            state = state,
            onAddCourse = onAddCourse,
            onEditCourse = onEditCourse,
            onDeleteCourse = onDeleteCourse
        )
        state.pendingCourseDeletion?.let { deletion ->
            CourseDeletionDialog(
                deletion = deletion,
                isDeleting = state.isDeletingCourse,
                onConfirm = onConfirmCourseDeletion,
                onCancel = onCancelCourseDeletion
            )
        }
    }
}

@Composable
fun SemesterWeekOverridesScreen(
    state: SemesterScreenUiState,
    onCalendarSelected: (Long) -> Unit,
    onWeekStartDateChanged: (String) -> Unit,
    onWeekTypeChanged: (WeekType) -> Unit,
    onScopeChanged: (WeekOverrideScope) -> Unit,
    onNewOverride: () -> Unit,
    onEditOverride: (Long) -> Unit,
    onSaveOverride: () -> Unit,
    onDeleteOverride: (Long) -> Unit,
    onCancelOverrideEdit: () -> Unit,
    onConfirmOverrideDeletion: () -> Unit,
    onCancelOverrideDeletion: () -> Unit,
    modifier: Modifier = Modifier
) {
    state.pendingOverrideDeletion?.let { override ->
        MakConfirmDeletionDialog(
            title = "Usunąć korektę tygodnia?",
            text = "Korekta tygodnia od ${override.weekStartDate.asLongDate()} zostanie usunięta. " +
                "Rytm A/B wróci do automatycznego wyliczenia.",
            isDeleting = state.isDeletingOverride,
            onConfirm = onConfirmOverrideDeletion,
            onCancel = onCancelOverrideDeletion
        )
    }
    MakScreenContent(modifier = modifier.verticalScroll(rememberScrollState())) {
        if (state.calendars.size > 1) {
            MakSelectField(
                label = "Kalendarz",
                value = state.calendars
                    .firstOrNull { it.id == state.selectedCalendarId }
                    ?.let(::calendarLabel)
                    .orEmpty(),
                options = state.calendars,
                onSelected = { onCalendarSelected(it.id) },
                optionLabel = { calendarLabel(it) }
            )
        }
        WeekOverridesSection(
            overrides = state.overrides,
            form = state.overrideForm,
            calendar = state.calendars.firstOrNull { it.id == state.selectedCalendarId },
            onWeekStartDateChanged = onWeekStartDateChanged,
            onWeekTypeChanged = onWeekTypeChanged,
            onScopeChanged = onScopeChanged,
            onNewOverride = onNewOverride,
            onEditOverride = onEditOverride,
            onSaveOverride = onSaveOverride,
            onDeleteOverride = onDeleteOverride,
            onCancelEdit = onCancelOverrideEdit
        )
    }
}

@Composable
fun SemesterCalendarsScreen(
    state: SemesterScreenUiState,
    onCalendarSelected: (Long) -> Unit,
    onStartDateChanged: (String) -> Unit,
    onEndDateChanged: (String) -> Unit,
    onFirstWeekChanged: (WeekType) -> Unit,
    onSaveCalendar: () -> Unit,
    onDeleteCalendar: (Long) -> Unit,
    onConfirmCalendarDeletion: () -> Unit,
    onCancelCalendarDeletion: () -> Unit,
    modifier: Modifier = Modifier
) {
    state.pendingCalendarDeletion?.let { calendar ->
        MakConfirmDeletionDialog(
            title = "Usunąć kalendarz?",
            text = "Kalendarz ${calendar.rangeLabel} " +
                "nie jest używany przez żaden kierunek i zostanie usunięty razem ze swoimi korektami.",
            isDeleting = state.isDeletingCalendar,
            onConfirm = onConfirmCalendarDeletion,
            onCancel = onCancelCalendarDeletion
        )
    }
    MakScreenContent(modifier = modifier.verticalScroll(rememberScrollState())) {
        MakScreenIntro("Zakres dat i rytm A/B każdego kalendarza.")
        if (state.calendars.size > 1) {
            MakSelectField(
                label = "Edytowany kalendarz",
                value = state.calendars
                    .firstOrNull { it.id == state.selectedCalendarId }
                    ?.let(::calendarLabel)
                    .orEmpty(),
                options = state.calendars,
                onSelected = { onCalendarSelected(it.id) },
                optionLabel = { calendarLabel(it) }
            )
        }
        CalendarDateFields(
            state = state.semester,
            onStartDateChanged = onStartDateChanged,
            onEndDateChanged = onEndDateChanged,
            onFirstWeekChanged = onFirstWeekChanged
        )
        FieldError(state.semester.dateRangeError?.let(::FieldErrorUi))
        MakPrimaryAction(
            text = "Zapisz kalendarz",
            onClick = onSaveCalendar,
            enabled = !state.semester.isSaving
        )
        state.calendars.forEach { calendar ->
            CalendarCard(
                calendar = calendar,
                isDeleting = state.isDeletingCalendar,
                onDelete = { onDeleteCalendar(calendar.id) }
            )
        }
    }
}

@Composable
private fun CalendarCard(
    calendar: SemesterCalendarUi,
    isDeleting: Boolean,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    calendar.rangeLabel,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pierwszy tydzień: ${calendar.firstWeek.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = if (calendar.courseNames.isEmpty()) {
                "Brak przypisanych kierunków"
            } else {
                "Kierunki: ${calendar.courseNames.joinToString(", ")}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (calendar.courseNames.isEmpty()) {
            MakTextAction(text = "Usuń", onClick = onDelete, enabled = !isDeleting)
        }
    }
}

@Composable
private fun CalendarDateFields(
    state: SemesterFormUiState,
    onStartDateChanged: (String) -> Unit,
    onEndDateChanged: (String) -> Unit,
    onFirstWeekChanged: (WeekType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
        MakFieldPair(
            first = {
                Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
                    MakDatePickerField(
                        label = "Od",
                        value = state.startDate,
                        onValueChange = onStartDateChanged,
                        maxDate = state.endDate.toLocalDateOrNull(),
                        isError = state.startDateError != null
                    )
                    FieldError(state.startDateError?.let(::FieldErrorUi))
                }
            },
            second = {
                Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
                    MakDatePickerField(
                        label = "Do",
                        value = state.endDate,
                        onValueChange = onEndDateChanged,
                        minDate = state.startDate.toLocalDateOrNull(),
                        isError = state.endDateError != null
                    )
                    FieldError(state.endDateError?.let(::FieldErrorUi))
                }
            }
        )
        WeekTypeSelectField(
            label = "Pierwszy tydzień",
            value = state.firstWeek,
            onSelected = onFirstWeekChanged
        )
    }
}

@Composable
private fun SemesterForm(
    state: SemesterFormUiState,
    showDates: Boolean,
    onNameChanged: (String) -> Unit,
    onStartDateChanged: (String) -> Unit,
    onEndDateChanged: (String) -> Unit,
    onFirstWeekChanged: (WeekType) -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier.padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.md)
    ) {
        MakField(
            label = "Nazwa semestru",
            value = state.name,
            onValueChange = onNameChanged,
            isError = state.nameError != null
        )
        FieldError(state.nameError?.let(::FieldErrorUi))
        if (showDates) {
            CalendarDateFields(
                state = state,
                onStartDateChanged = onStartDateChanged,
                onEndDateChanged = onEndDateChanged,
                onFirstWeekChanged = onFirstWeekChanged
            )
            FieldError(state.dateRangeError?.let(::FieldErrorUi))
        }
        MakPrimaryAction(
            text = "Zapisz semestr",
            onClick = onSave,
            enabled = !state.isSaving
        )
    }
}

@Composable
private fun CoursesBlock(
    state: SemesterScreenUiState,
    onAddCourse: () -> Unit,
    onEditCourse: (Long) -> Unit,
    onDeleteCourse: (Long) -> Unit
) {
    Column(
        modifier = Modifier.padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.md)
    ) {
        MakRowTitle(
            title = "Przypisane kierunki",
            meta = if (state.courseItems.isEmpty()) null else "${state.courseItems.size}"
        )
        MakSecondaryAction(
            text = "Dodaj kierunek",
            icon = Icons.Outlined.Add,
            onClick = onAddCourse
        )
        if (state.courseItems.isEmpty()) {
            MakEmptyState("Dodaj kierunek, aby przypisać zajęcia.")
        } else {
            state.courseItems.forEach { course ->
                CourseRow(
                    course = course,
                    isDeletingCourse = state.isDeletingCourse,
                    onEdit = { onEditCourse(course.assignmentId) },
                    onDelete = { onDeleteCourse(course.assignmentId) }
                )
            }
        }
    }
}

@Composable
private fun CourseRow(
    course: SemesterCourseUi,
    isDeletingCourse: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)
        ) {
            MakColorDot(course.color)
            Column(modifier = Modifier.weight(1f)) {
                Text(course.name, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (course.sharesCalendar) {
                        "${course.calendarLabel} (wspólny)"
                    } else {
                        "${course.calendarLabel} (osobny)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column {
                MakTextAction(text = "Edytuj", onClick = onEdit)
                MakTextAction(
                    text = "Usuń",
                    onClick = onDelete,
                    enabled = !isDeletingCourse,
                    destructive = true
                )
            }
        }
    }
}

@Composable
internal fun ReconnectCalendarDialog(
    reconnect: ReconnectCalendarUi,
    isSaving: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    MakDialog(
        title = "Połączyć kalendarze?",
        onDismiss = { if (!isSaving) onCancel() },
        dismissAction = MakDialogAction("Anuluj", onCancel, enabled = !isSaving),
        confirmAction = MakDialogAction("Połącz", onConfirm, enabled = !isSaving)
    ) {
        Text("Kierunek ${reconnect.programName} będzie używał wybranego kalendarza.")
        if (reconnect.sourceBecomesUnused) {
            Text(
                "Dotychczasowy kalendarz nie będzie już używany i zostanie usunięty " +
                    "razem ze swoimi korektami. Korekty nie zostaną przeniesione."
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun CourseDeletionDialog(
    deletion: CourseDeletionUi,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    MakConfirmDeletionDialog(
        title = "Usunąć kierunek z semestru?",
        text = courseDeletionMessage(deletion),
        isDeleting = isDeleting,
        onConfirm = onConfirm,
        onCancel = onCancel
    )
}

internal fun courseDeletionMessage(deletion: CourseDeletionUi): String = buildString {
    append("Kierunek ${deletion.programName} zostanie usunięty z tego semestru.")
    if (deletion.classCount > 0) {
        append(" Liczba usuwanych zajęć: ${deletion.classCount}. Razem z nimi znikną ich notatki i zmiany terminów.")
    }
    append(" Kierunek pozostanie dostępny w innych semestrach. Tej operacji nie można cofnąć.")
}

internal fun calendarLabel(calendar: SemesterCalendarUi): String {
    val courses = distinctLabels(calendar.courseNames)
    val coursePart = if (courses.isEmpty()) "brak kierunków" else courses.joinToString(", ")
    return "${calendar.rangeLabel}, tydzień ${calendar.firstWeek.name}, $coursePart"
}

private fun String.asLongDate(): String =
    toLocalDateOrNull()?.format(longDateFormatter) ?: this


@Composable
private fun WeekOverridesSection(
    overrides: List<WeekOverrideUi>,
    form: WeekOverrideFormUiState,
    calendar: SemesterCalendarUi?,
    onWeekStartDateChanged: (String) -> Unit,
    onWeekTypeChanged: (WeekType) -> Unit,
    onScopeChanged: (WeekOverrideScope) -> Unit,
    onNewOverride: () -> Unit,
    onEditOverride: (Long) -> Unit,
    onSaveOverride: () -> Unit,
    onDeleteOverride: (Long) -> Unit,
    onCancelEdit: () -> Unit
) {
    val minDate = calendar?.startDate?.toLocalDateOrNull()
    val maxDate = calendar?.endDate?.toLocalDateOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Zapisane korekty", fontWeight = FontWeight.SemiBold, fontSize = MaterialTheme.typography.titleMedium.fontSize)
            MakTextAction(text = "Dodaj", onClick = onNewOverride)
        }
        if (form.isOpen && form.id == null) {
            WeekOverrideForm(
                state = form,
                minDate = minDate,
                maxDate = maxDate,
                onWeekStartDateChanged = onWeekStartDateChanged,
                onWeekTypeChanged = onWeekTypeChanged,
                onScopeChanged = onScopeChanged,
                onSave = onSaveOverride,
                onCancel = onCancelEdit
            )
        }
        if (overrides.isEmpty()) {
            MakEmptyState("Automatyczne oznaczenie tygodni A/B działa bez ręcznych zmian.")
        } else {
            overrides.forEach { override ->
                WeekOverrideCard(
                    item = override,
                    onEdit = { onEditOverride(override.id) },
                    onDelete = { onDeleteOverride(override.id) }
                )
                if (form.isOpen && form.id == override.id) {
                    WeekOverrideForm(
                        state = form,
                        minDate = minDate,
                        maxDate = maxDate,
                        onWeekStartDateChanged = onWeekStartDateChanged,
                        onWeekTypeChanged = onWeekTypeChanged,
                        onScopeChanged = onScopeChanged,
                        onSave = onSaveOverride,
                        onCancel = onCancelEdit
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekOverrideCard(
    item: WeekOverrideUi,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Tydzień ${item.weekType.name}", fontWeight = FontWeight.SemiBold)
                val weekStart = item.weekStartDate.toLocalDateOrNull()?.format(longDateFormatter)
                    ?: item.weekStartDate
                Text(
                    text = when (item.scope) {
                        WeekOverrideScope.ONE_WEEK -> "$weekStart, tylko ten tydzień"
                        WeekOverrideScope.FROM_WEEK -> "Od $weekStart"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MakActionMenu(
                actions = listOf(
                    "Edytuj" to onEdit,
                    "Usuń" to onDelete
                )
            )
        }
    }
}

@Composable
private fun WeekOverrideForm(
    state: WeekOverrideFormUiState,
    minDate: LocalDate?,
    maxDate: LocalDate?,
    onWeekStartDateChanged: (String) -> Unit,
    onWeekTypeChanged: (WeekType) -> Unit,
    onScopeChanged: (WeekOverrideScope) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
        Text(
            text = if (state.isEditing) "Edytuj korektę" else "Dodaj korektę",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        MakDatePickerField(
            label = "Dzień w tygodniu korekty",
            value = state.weekStartDate,
            onValueChange = onWeekStartDateChanged,
            minDate = minDate,
            maxDate = maxDate,
            isError = state.weekStartDateError != null
        )
        FieldError(state.weekStartDateError?.let(::FieldErrorUi))
        state.weekStartDate.toLocalDateOrNull()?.let { monday ->
            MakHelperText("Korekta obejmuje tydzień od poniedziałku ${monday.format(longDateFormatter)}.")
        }
        WeekTypeSelectField(
            label = "Oznaczenie tygodnia",
            value = state.weekType,
            onSelected = onWeekTypeChanged
        )
        WeekOverrideScopeChoice(selected = state.scope, onSelected = onScopeChanged)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)
        ) {
            MakSecondaryAction(
                text = "Anuluj",
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                enabled = !state.isSaving
            )
            MakPrimaryAction(
                text = if (state.isEditing) "Zapisz zmiany" else "Dodaj korektę",
                onClick = onSave,
                modifier = Modifier.weight(1f),
                enabled = !state.isSaving
            )
        }
    }
}


