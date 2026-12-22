package dev.retza.mak.ui.subject

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.retza.mak.ui.MakContentMaxWidth
import dev.retza.mak.ui.components.MakEmptyState
import dev.retza.mak.ui.components.MakLoadingMessage
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakSelectField
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.makRowFocus
import dev.retza.mak.ui.components.occurrenceStatusIcon

@Composable
fun SubjectTermsScreen(
    state: SubjectTermsUiState,
    onTypeSelected: (String?) -> Unit,
    onOpenTerm: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.isLoading || state.items.isEmpty()) {
        MakScreenContent(modifier = modifier.fillMaxSize()) {
            if (state.isLoading) {
                MakLoadingMessage()
            } else {
                MakEmptyState("Ten przedmiot nie ma już terminów w planie.")
            }
        }
        return
    }
    // A new list state only for a new screen or type: coming back from the details restores the saved position.
    val listState = rememberSaveable(state.selectedType, saver = LazyListState.Saver) {
        LazyListState(firstVisibleItemIndex = state.firstShownIndex)
    }
    Column(modifier = modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        SubjectTermsHeader(state, onTypeSelected)
        // The list takes the full width, so a wide window scrolls anywhere while its rows stay limited.
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(bottom = MakSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            itemsIndexed(
                items = state.items,
                key = { _, item ->
                    when (item) {
                        is SubjectTermsItem.Month -> item.label
                        is SubjectTermsItem.Term -> item.id
                    }
                },
                contentType = { _, item -> item::class }
            ) { index, item ->
                Column(
                    modifier = Modifier
                        .widthIn(max = MakContentMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = MakSpacing.lg)
                ) {
                    when (item) {
                        is SubjectTermsItem.Month -> Text(
                            text = item.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(top = MakSpacing.lg, bottom = MakSpacing.xs)
                                .semantics { heading() }
                        )
                        is SubjectTermsItem.Term -> {
                            if (state.items[index - 1] is SubjectTermsItem.Term) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            TermRow(item, onClick = { onOpenTerm(item.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectTermsHeader(state: SubjectTermsUiState, onTypeSelected: (String?) -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = MakContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = MakSpacing.lg, vertical = MakSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        // Limited, so a long name in a large font leaves room for the list; the details show it in full.
        Text(
            text = state.subjectName,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = state.countLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (state.typeOptions.isNotEmpty()) {
            MakSelectField<String?>(
                label = "Typ",
                value = typeLabel(state.selectedType),
                options = listOf(null) + state.typeOptions,
                onSelected = onTypeSelected,
                optionLabel = ::typeLabel
            )
        }
    }
}

private fun typeLabel(type: String?): String = type ?: "Wszystkie"

@Composable
private fun TermRow(term: SubjectTermsItem.Term, onClick: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = if (term.isPast) secondary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .makRowFocus()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = term.description }
            .padding(vertical = MakSpacing.md),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.xs, Alignment.CenterVertically)
    ) {
        // At 320 dp with a large font the time wraps under the date.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
            Text(
                text = term.dateLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
            Text(text = term.timeLabel, style = MaterialTheme.typography.bodyLarge, color = primary)
        }
        if (term.detailsLabel.isNotEmpty()) {
            Text(text = term.detailsLabel, style = MaterialTheme.typography.bodyMedium, color = secondary)
        }
        val statusIcon = occurrenceStatusIcon(term.status)
        if (statusIcon != null && term.statusLabel != null) {
            val (icon, tint) = statusIcon
            Row(
                horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                Text(
                    text = term.statusLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (term.isPast) secondary else tint
                )
            }
        }
    }
}
