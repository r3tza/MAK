package dev.retza.mak.ui.semester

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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.retza.mak.ui.components.MakColorDot
import dev.retza.mak.ui.components.MakEmptyState
import dev.retza.mak.ui.components.MakExpandableSection
import dev.retza.mak.ui.components.MakLoadingMessage
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.makRowFocus

@Composable
fun SemesterClassesScreen(
    state: SemesterClassesUiState,
    onOpenSubject: (classId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    MakScreenContent(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.lg)
    ) {
        when {
            state.isLoading -> MakLoadingMessage()
            state.programs.isEmpty() -> MakEmptyState("Ten semestr nie ma jeszcze zajęć.")
            else -> state.programs.forEach { program ->
                key(program.assignmentId) { ProgramSection(program, onOpenSubject) }
            }
        }
    }
}

@Composable
private fun ProgramSection(program: ProgramClassesUi, onOpenSubject: (Long) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    MakExpandableSection(
        label = "${program.name}, ${program.summary}",
        expanded = expanded,
        onExpandedChange = { expanded = it },
        header = {
            MakColorDot(color = program.color)
            Column(modifier = Modifier.weight(1f).padding(horizontal = MakSpacing.sm)) {
                Text(
                    text = program.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = program.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    ) {
        Column {
            program.subjects.forEachIndexed { index, subject ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SubjectRow(subject, onClick = { onOpenSubject(subject.classId) })
            }
        }
    }
}

@Composable
private fun SubjectRow(subject: SubjectClassesUi, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .makRowFocus()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = MakSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
            Text(
                text = subject.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            subject.classLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
