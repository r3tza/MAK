package dev.retza.mak.ui.occurrence

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import dev.retza.mak.ui.MakContentMaxWidth
import dev.retza.mak.ui.fullDateFormatter
import dev.retza.mak.domain.toLocalDateOrNull
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.components.label
import dev.retza.mak.ui.components.occurrenceStatusIcon
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.retza.mak.ui.components.MakFieldPair
import dev.retza.mak.ui.components.FieldError
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.components.MakConfirmDeletionDialog
import dev.retza.mak.ui.components.MakDialog
import dev.retza.mak.ui.components.MakDialogAction
import dev.retza.mak.ui.components.MakDiscardChangesDialog
import dev.retza.mak.ui.components.MakDatePickerField
import dev.retza.mak.ui.components.MakFactRow
import dev.retza.mak.ui.components.MakField
import dev.retza.mak.ui.components.MakHelperText
import dev.retza.mak.ui.components.MakConflictNote
import dev.retza.mak.ui.components.MakPrimaryAction
import dev.retza.mak.ui.components.MakEmptyState
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakSecondaryAction
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.MakTimePickerField

@Composable
fun OccurrenceDetailsScreen(
    state: OccurrenceDetailsUiState,
    onDeleteBaseClass: () -> Unit,
    onDismissDeleteConfirmation: () -> Unit,
    onOpenOccurrenceEdit: () -> Unit,
    onDismissOccurrenceEdit: () -> Unit,
    onRequestDismissOccurrenceEdit: () -> Unit,
    onConfirmDiscardEdit: () -> Unit,
    onKeepEditing: () -> Unit,
    onSaveOccurrenceChange: () -> Unit,
    onRestoreOccurrence: () -> Unit,
    onRequestRestore: () -> Unit,
    onDismissRestore: () -> Unit,
    onConfirmCancelChanged: () -> Unit,
    onDismissCancelChanged: () -> Unit,
    onOccurrenceNoteDraftChanged: (String) -> Unit,
    onSharedNoteDraftChanged: (String) -> Unit,
    onTargetDateDraftChanged: (String) -> Unit,
    onStartTimeDraftChanged: (String) -> Unit,
    onEndTimeDraftChanged: (String) -> Unit,
    onRoomDraftChanged: (String) -> Unit,
    onSaveSharedNote: () -> Unit,
    onSaveOccurrenceNote: () -> Unit,
    modifier: Modifier = Modifier,
    showEditScope: Boolean = false,
    onDismissEditScope: () -> Unit = {},
    onEditSingleOccurrence: () -> Unit = {},
    onEditFromSelectedDate: () -> Unit = {},
    onEditSeries: () -> Unit = {},
    onOpenSubjectTerms: () -> Unit = {}
) {
    if (state.notFound) {
        MakScreenContent(modifier = modifier.fillMaxSize()) {
            MakEmptyState("Nie znaleziono tych zajęć.")
        }
        return
    }
    Column(modifier = modifier.fillMaxSize()) {
        MakScreenContent(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            OccurrenceHeader(title = state.subjectName.ifBlank { "Szczegóły terminu" })
            StatusSummary(state)
            state.conflictLabel?.let { label ->
                MakConflictNote(
                    label = label,
                    partners = state.conflictWith,
                    modifier = Modifier.padding(bottom = MakSpacing.md)
                )
            }
            Facts(state)
            MakSecondaryAction(
                text = "Wszystkie terminy",
                onClick = onOpenSubjectTerms,
                modifier = Modifier.padding(bottom = MakSpacing.lg)
            )
            NotesBlock(
                state = state,
                onOccurrenceNoteDraftChanged = onOccurrenceNoteDraftChanged,
                onSharedNoteDraftChanged = onSharedNoteDraftChanged,
                onSaveSharedNote = onSaveSharedNote,
                onSaveOccurrenceNote = onSaveOccurrenceNote
            )
        }
        OccurrenceBottomActions(
            state = state,
            onOpenOccurrenceEdit = onOpenOccurrenceEdit,
            onRestoreOccurrence = onRequestRestore
        )
    }

    if (showEditScope && state.canEditBaseClass && state.status != OccurrenceStatusUi.OneOff) {
        val originalDate = state.baseDate.toLocalDateOrNull()?.takeIf { state.baseDate != state.currentDate }
        MakDialog(
            title = "Zakres edycji",
            description = originalDate?.let { "Termin z planu przypada na ${it.format(fullDateFormatter)}." },
            onDismiss = onDismissEditScope,
            dismissAction = MakDialogAction("Anuluj", onDismissEditScope),
            choices = buildList {
                if (state.canChangeOccurrence) add(MakDialogAction("Tylko ten termin", onEditSingleOccurrence))
                add(MakDialogAction("Od wybranej daty", onEditFromSelectedDate))
                add(MakDialogAction("Cała seria", onEditSeries))
            }
        )
    }

    if (state.showRestoreConfirmation) {
        MakDialog(
            title = "Przywrócić termin?",
            description = "Termin wróci do planu: ${state.restoreTargetLabel}.",
            onDismiss = onDismissRestore,
            dismissAction = MakDialogAction("Anuluj", onDismissRestore, enabled = !state.isSaving),
            confirmAction = MakDialogAction("Przywróć", onRestoreOccurrence, enabled = !state.isSaving)
        )
    }

    if (state.showCancelChangedConfirmation) {
        MakConfirmDeletionDialog(
            title = "Odwołać zmieniony termin?",
            text = "Zmiana tego terminu zostanie usunięta, a termin będzie odwołany. Notatka do terminu zostanie.",
            isDeleting = state.isSaving,
            onConfirm = onConfirmCancelChanged,
            onCancel = onDismissCancelChanged,
            confirmLabel = "Odwołaj"
        )
    }

    if (state.showEditDialog) {
        OccurrenceEditDialog(
            state = state,
            onTargetDateDraftChanged = onTargetDateDraftChanged,
            onStartTimeDraftChanged = onStartTimeDraftChanged,
            onEndTimeDraftChanged = onEndTimeDraftChanged,
            onRoomDraftChanged = onRoomDraftChanged,
            onDismiss = onDismissOccurrenceEdit,
            onRequestDismiss = onRequestDismissOccurrenceEdit,
            onSave = onSaveOccurrenceChange
        )
    }

    if (state.showDiscardEditConfirmation) {
        MakDiscardChangesDialog(onConfirm = onConfirmDiscardEdit, onCancel = onKeepEditing)
    }

    if (state.showDeleteConfirmation) {
        MakConfirmDeletionDialog(
            title = "Usuń zajęcia",
            text = "Usunięcie wpisu usunie wszystkie jego wystąpienia. Tej operacji nie można cofnąć.",
            confirmLabel = "Usuń zajęcia",
            isDeleting = state.isDeletingClass,
            onConfirm = onDeleteBaseClass,
            onCancel = onDismissDeleteConfirmation
        )
    }
}

@Composable
private fun OccurrenceBottomActions(
    state: OccurrenceDetailsUiState,
    onOpenOccurrenceEdit: () -> Unit,
    onRestoreOccurrence: () -> Unit
) {
    val canChange = state.canChangeOccurrence
    if (!state.canRestoreOccurrence && !canChange) return
    // The action stands outside the scrolling content, so it gets the same width limit.
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = MakContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = MakSpacing.lg, vertical = MakSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
        ) {
            if (state.canRestoreOccurrence) {
                MakPrimaryAction(
                    text = "Przywróć termin",
                    onClick = onRestoreOccurrence,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                MakPrimaryAction(
                    text = "Zmień termin",
                    onClick = onOpenOccurrenceEdit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun OccurrenceEditDialog(
    state: OccurrenceDetailsUiState,
    onTargetDateDraftChanged: (String) -> Unit,
    onStartTimeDraftChanged: (String) -> Unit,
    onEndTimeDraftChanged: (String) -> Unit,
    onRoomDraftChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onRequestDismiss: () -> Unit,
    onSave: () -> Unit
) {
    MakDialog(
        title = "Edytuj ten termin",
        description = "Zmiany dotyczą tylko tego terminu. Pozostałe wystąpienia zajęć pozostaną bez zmian.",
        onDismiss = { if (!state.isSaving) onRequestDismiss() },
        dismissAction = MakDialogAction("Anuluj", onDismiss, enabled = !state.isSaving),
        confirmAction = MakDialogAction("Zapisz", onSave, enabled = state.canSaveOccurrenceEdit && !state.isSaving)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MakSpacing.md)
        ) {
            MakDatePickerField(
                label = "Data",
                value = state.targetDateDraft,
                onValueChange = onTargetDateDraftChanged,
                minDate = state.semesterStartDate?.toLocalDateOrNull(),
                maxDate = state.semesterEndDate?.toLocalDateOrNull(),
                isError = state.draftErrors.containsKey(OccurrenceEditField.Date)
            )
            FieldError(state.draftErrors[OccurrenceEditField.Date])
            MakFieldPair(
                first = {
                    MakTimePickerField(
                        label = "Od",
                        value = state.startTimeDraft,
                        onValueChange = onStartTimeDraftChanged
                    )
                },
                second = {
                    MakTimePickerField(
                        label = "Do",
                        value = state.endTimeDraft,
                        onValueChange = onEndTimeDraftChanged,
                        isError = state.draftErrors.containsKey(OccurrenceEditField.EndTime)
                    )
                }
            )
            FieldError(state.draftErrors[OccurrenceEditField.EndTime])
            MakField(
                label = "Sala",
                value = state.roomDraft,
                onValueChange = onRoomDraftChanged
            )
        }
        FieldError(state.draftError?.let(::FieldErrorUi))
    }
}

@Composable
private fun OccurrenceHeader(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MakSpacing.xs, vertical = MakSpacing.sm)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun StatusSummary(state: OccurrenceDetailsUiState) {
    val changeLines = state.changeLines()
    if (state.status == OccurrenceStatusUi.Scheduled && changeLines.isEmpty()) return
    val (icon, tint) = occurrenceStatusIcon(state.status)
        ?: (Icons.Outlined.Event to MaterialTheme.colorScheme.onSurfaceVariant)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = MakSpacing.md)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = state.status.label(),
                color = tint,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        changeLines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Facts(state: OccurrenceDetailsUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        MakFactRow("Data", state.dateLabel)
        MakFactRow("Godziny", "${state.startTime} - ${state.endTime}")
        MakFactRow("Typ zajęć", state.typeLabel)
        MakFactRow("Kierunek", state.courseName)
        if (!state.room.isNullOrBlank()) MakFactRow("Sala", state.room)
        if (!state.building.isNullOrBlank()) MakFactRow("Budynek", state.building)
        if (!state.teacherName.isNullOrBlank()) MakFactRow("Prowadzący", state.teacherName)
        if (!state.groupName.isNullOrBlank()) MakFactRow("Grupa", state.groupName)
        if (!state.weekLabel.isNullOrBlank()) MakFactRow("Tydzień", state.weekLabel)
    }
}

@Composable
private fun NotesBlock(
    state: OccurrenceDetailsUiState,
    onOccurrenceNoteDraftChanged: (String) -> Unit,
    onSharedNoteDraftChanged: (String) -> Unit,
    onSaveSharedNote: () -> Unit,
    onSaveOccurrenceNote: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.md)
    ) {
        Text(
            text = "Notatki",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        MakField(
            label = "Notatka do zajęć",
            value = state.sharedNoteDraft,
            onValueChange = onSharedNoteDraftChanged,
            singleLine = false,
            minLines = 3,
            isError = state.sharedNoteError != null
        )
        MakHelperText("Wspólna dla każdego wystąpienia tych zajęć.")
        FieldError(state.sharedNoteError?.let(::FieldErrorUi))
        if (state.canSaveSharedNote || state.isSavingSharedNote) {
            MakSecondaryAction(
                text = "Zapisz notatkę do zajęć",
                onClick = onSaveSharedNote,
                enabled = !state.isSavingSharedNote
            )
        }
        MakField(
            label = "Notatka do terminu",
            value = state.occurrenceNoteDraft,
            onValueChange = onOccurrenceNoteDraftChanged,
            singleLine = false,
            minLines = 3,
            isError = state.occurrenceNoteError != null
        )
        MakHelperText("Dotyczy tylko tego terminu i przechodzi z nim po przeniesieniu.")
        FieldError(state.occurrenceNoteError?.let(::FieldErrorUi))
        if (state.canSaveOccurrenceNote || state.isSavingOccurrenceNote) {
            MakSecondaryAction(
                text = "Zapisz notatkę do terminu",
                onClick = onSaveOccurrenceNote,
                enabled = !state.isSavingOccurrenceNote
            )
        }
    }
}

