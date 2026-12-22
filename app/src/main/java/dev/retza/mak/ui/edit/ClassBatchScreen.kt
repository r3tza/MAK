package dev.retza.mak.ui.edit

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.retza.mak.domain.Recurrence
import dev.retza.mak.ui.classCountLabel
import dev.retza.mak.ui.components.FieldError
import dev.retza.mak.ui.components.MakConfirmDeletionDialog
import dev.retza.mak.ui.components.MakDialog
import dev.retza.mak.ui.components.MakDialogAction
import dev.retza.mak.ui.components.MakDiscardChangesDialog
import dev.retza.mak.ui.components.MakExpandableSection
import dev.retza.mak.ui.components.MakField
import dev.retza.mak.ui.components.MakFieldPair
import dev.retza.mak.ui.components.MakHelperText
import dev.retza.mak.ui.components.MakIconButton
import dev.retza.mak.ui.components.MakPrimaryAction
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakSecondaryAction
import dev.retza.mak.ui.components.MakSelectField
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.makRowFocus

@Composable
fun ClassBatchScreen(
    state: ClassBatchUiState,
    onFormChanged: ((ClassBatchForm) -> ClassBatchForm) -> Unit,
    onAdd: () -> Unit,
    onCancelEdit: () -> Unit,
    onEditRow: (Long) -> Unit,
    onRemoveRow: (Long) -> Unit,
    onConfirmRemoval: () -> Unit,
    onDismissRemoval: () -> Unit,
    onSave: () -> Unit,
    onConfirmSaveWithoutForm: () -> Unit,
    onDismissSaveWithoutForm: () -> Unit,
    onCancel: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onDismissDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    nameFocus: FocusRequester = remember { FocusRequester() }
) {
    if (state.showDiscardConfirmation) {
        MakDiscardChangesDialog(onConfirm = onConfirmDiscard, onCancel = onDismissDiscard)
    }
    if (state.showNotAddedConfirmation) {
        MakDialog(
            title = "W formularzu są niedodane zajęcia",
            description = "Dodaj je do listy albo zapisz plan bez nich.",
            onDismiss = onDismissSaveWithoutForm,
            dismissAction = MakDialogAction("Wróć", onDismissSaveWithoutForm),
            confirmAction = MakDialogAction("Zapisz bez nich", onConfirmSaveWithoutForm)
        )
    }
    state.rowToRemove?.let { row ->
        MakConfirmDeletionDialog(
            title = "Usunąć z listy?",
            text = "${row.name}, ${row.termLabel}",
            isDeleting = false,
            onConfirm = onConfirmRemoval,
            onCancel = onDismissRemoval
        )
    }
    MakScreenContent(modifier = modifier.verticalScroll(scrollState)) {
        Column(
            modifier = Modifier.padding(top = MakSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MakSpacing.md)
        ) {
            SharedFields(state, onFormChanged)
            ClassFields(state, onFormChanged, nameFocus)
            if (state.isEditing) {
                MakSecondaryAction(text = "Zapisz zmiany", onClick = onAdd)
                MakSecondaryAction(text = "Anuluj edycję", onClick = onCancelEdit)
            } else {
                MakSecondaryAction(text = "Dodaj do listy", onClick = onAdd, enabled = !state.isSaving)
            }
            if (state.rows.isNotEmpty()) {
                ClassList(state, onEditRow, onRemoveRow)
                MakPrimaryAction(
                    text = "Zapisz ${classCountLabel(state.rows.size)}",
                    onClick = onSave,
                    enabled = !state.isSaving && !state.isEditing
                )
            }
            MakSecondaryAction(text = "Anuluj", onClick = onCancel)
        }
    }
}

/** Values kept for the next class. */
@Composable
private fun SharedFields(state: ClassBatchUiState, onFormChanged: ((ClassBatchForm) -> ClassBatchForm) -> Unit) {
    val form = state.form
    ClassProgramField(
        name = state.courseOptions.firstOrNull { it.id == form.semesterProgramId }?.label.orEmpty(),
        selectedId = form.semesterProgramId,
        options = state.courseOptions,
        error = state.errors[ClassEditField.Course],
        onSelected = { id -> onFormChanged { it.copy(semesterProgramId = id) } }
    )
    Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
        MakSelectField(
            label = "Powtarzanie",
            value = form.recurrence.formLabel(),
            options = Recurrence.entries,
            onSelected = { recurrence -> onFormChanged { it.copy(recurrence = recurrence) } },
            optionLabel = { it.formLabel() }
        )
        if (form.type in oneOffClassTypes) {
            MakHelperText("${form.type} będzie zajęciami jednorazowymi.")
        }
    }
}

@Composable
private fun ClassFields(
    state: ClassBatchUiState,
    onFormChanged: ((ClassBatchForm) -> ClassBatchForm) -> Unit,
    nameFocus: FocusRequester
) {
    val form = state.form
    var showMoreOptions by rememberSaveable { mutableStateOf(false) }
    MakField(
        label = "Nazwa przedmiotu",
        value = form.name,
        onValueChange = { value -> onFormChanged { it.copy(name = value) } },
        modifier = Modifier.focusRequester(nameFocus),
        isError = state.errors.containsKey(ClassEditField.Name)
    )
    FieldError(state.errors[ClassEditField.Name])
    MakFieldPair(
        first = {
            ClassTypeField(form.type, state.errors[ClassEditField.Type]) { type -> onFormChanged { it.copy(type = type) } }
        },
        second = {
            Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
                ClassDayOrDateField(
                    recurrence = form.classRecurrence,
                    dayLabel = form.dayLabel,
                    date = form.date,
                    minDate = state.semesterStartDate,
                    maxDate = state.semesterEndDate,
                    errors = state.errors,
                    onDayChanged = { day -> onFormChanged { it.copy(dayLabel = day) } },
                    onDateChanged = { date -> onFormChanged { it.copy(date = date) } }
                )
            }
        }
    )
    ClassTimeFields(
        startTime = form.startTime,
        endTime = form.endTime,
        errors = state.errors,
        onStartTimeChanged = { time -> onFormChanged { it.copy(startTime = time) } },
        onEndTimeChanged = { time -> onFormChanged { it.copy(endTime = time) } }
    )
    MakField(
        label = "Sala",
        value = form.room,
        onValueChange = { value -> onFormChanged { it.copy(room = value) } },
        placeholder = "np. L204"
    )
    MakExpandableSection(
        label = "więcej opcji",
        expanded = showMoreOptions,
        onExpandedChange = { showMoreOptions = it }
    ) {
        MakField(
            label = "Prowadzący",
            value = form.teacher,
            onValueChange = { value -> onFormChanged { it.copy(teacher = value) } }
        )
        MakField(
            label = "Budynek",
            value = form.building,
            onValueChange = { value -> onFormChanged { it.copy(building = value) } }
        )
        MakField(
            label = "Grupa",
            value = form.group,
            onValueChange = { value -> onFormChanged { it.copy(group = value) } }
        )
    }
}

@Composable
private fun ClassList(state: ClassBatchUiState, onEditRow: (Long) -> Unit, onRemoveRow: (Long) -> Unit) {
    Column {
        Text(
            text = "Do zapisania (${state.rows.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(top = MakSpacing.sm, bottom = MakSpacing.xs)
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
        )
        state.rows.forEachIndexed { index, row ->
            key(row.id) {
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClassRow(
                    row = row,
                    canEdit = !state.isEditing && !state.isSaving,
                    onEdit = { onEditRow(row.id) },
                    onRemove = { onRemoveRow(row.id) }
                )
            }
        }
    }
}

@Composable
private fun ClassRow(row: ClassBatchRowUi, canEdit: Boolean, onEdit: () -> Unit, onRemove: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .makRowFocus()
                .clickable(enabled = canEdit, onClickLabel = "Edytuj", role = Role.Button, onClick = onEdit)
                .padding(vertical = MakSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)
        ) {
            Text(text = row.termLabel, style = MaterialTheme.typography.bodyMedium)
            Text(text = row.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(text = row.detailsLabel, style = MaterialTheme.typography.bodyMedium, color = secondary)
            Text(text = row.programLabel, style = MaterialTheme.typography.bodyMedium, color = secondary)
            if (row.isEdited) {
                Text(
                    text = "Edytowane teraz",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        MakIconButton(
            label = "Usuń z listy: ${row.name}",
            icon = Icons.Outlined.Delete,
            onClick = onRemove,
            tint = MaterialTheme.colorScheme.error
        )
    }
}
