package dev.retza.mak.ui.subject

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.retza.mak.ui.MakContentMaxWidth
import dev.retza.mak.ui.components.CourseNameText
import dev.retza.mak.ui.components.MakEmptyState
import dev.retza.mak.ui.components.MakLoadingMessage
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakSelectField
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.courseShapeColor
import dev.retza.mak.ui.components.makRowFocus
import dev.retza.mak.ui.components.occurrenceStatusIcon
import dev.retza.mak.ui.components.parseHexColor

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
    val monthLineHeight = MaterialTheme.typography.titleMedium.lineHeight
    val monthHeadingHeight = with(LocalDensity.current) {
        (MonthHeadingTop + monthLineHeight.toDp() + MonthHeadingBottom).roundToPx()
    }
    // A new list state only for a new screen or type: coming back from the details restores the saved position.
    val listState = rememberSaveable(state.selectedType, saver = LazyListState.Saver) {
        val opensAtTerm = state.items[state.firstShownIndex] is SubjectTermsItem.Term
        LazyListState(
            firstVisibleItemIndex = state.firstShownIndex,
            // The pinned month would cover a term placed at the very top.
            firstVisibleItemScrollOffset = if (opensAtTerm) -monthHeadingHeight else 0
        )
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
            state.items.forEachIndexed { index, item ->
                when (item) {
                    // Rows give only the day, so the month stays in view while its terms scroll.
                    is SubjectTermsItem.Month -> stickyHeader(key = item.label, contentType = "month") {
                        MonthHeading(item.label)
                    }
                    is SubjectTermsItem.Term -> item(key = item.id, contentType = "term") {
                        val previous = state.items[index - 1] as? SubjectTermsItem.Term
                        Column(
                            modifier = Modifier
                                .widthIn(max = MakContentMaxWidth)
                                .fillMaxWidth()
                                .padding(horizontal = MakSpacing.lg - TermRowInset)
                        ) {
                            // The background of the nearest term already separates it from its neighbors.
                            if (previous != null && previous.nearestLabel == null && item.nearestLabel == null) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = TermRowInset),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            TermRow(item, onClick = { onOpenTerm(item.id) }.takeIf { state.opensDetails })
                        }
                    }
                }
            }
        }
    }
}

private val MonthHeadingTop = MakSpacing.lg
private val MonthHeadingBottom = MakSpacing.xs

@Composable
private fun MonthHeading(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .widthIn(max = MakContentMaxWidth)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = MakSpacing.lg, end = MakSpacing.lg, top = MonthHeadingTop, bottom = MonthHeadingBottom)
            .semantics { heading() }
    )
}

@Composable
private fun SubjectTermsHeader(state: SubjectTermsUiState, onTypeSelected: (String?) -> Unit) {
    val background = MaterialTheme.colorScheme.background
    val courseColor = state.courseColor?.let(::parseHexColor) ?: MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .widthIn(max = MakContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = MakSpacing.lg, vertical = MakSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.sm)
    ) {
        // Limited, so a long name in a large font leaves room for the list; the details show it in full.
        Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
            Text(
                text = state.subjectName,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (state.courseName.isNotBlank()) {
                CourseNameText(name = state.courseName, accent = courseColor, surface = background)
            }
        }
        state.pastFraction?.let { fraction ->
            // The label below says the same, so a screen reader skips the bar.
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                color = courseShapeColor(courseColor, background),
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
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

/** Space between the edge of a row, visible on the nearest term and on focus, and its text. */
private val TermRowInset = MakSpacing.sm

@Composable
private fun TermRow(term: SubjectTermsItem.Term, onClick: (() -> Unit)?) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = if (term.isPast) secondary else MaterialTheme.colorScheme.onSurface
    val highlight = if (term.nearestLabel != null) {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
    } else Modifier
    val click = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .makRowFocus()
            .clip(MaterialTheme.shapes.medium)
            .then(highlight)
            .then(click)
            .semantics(mergeDescendants = true) { contentDescription = term.description }
            .padding(horizontal = TermRowInset, vertical = MakSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(MakSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TermDate(term, primary, secondary)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
            if (term.nearestLabel != null) {
                Text(text = term.nearestLabel, style = MaterialTheme.typography.labelMedium, color = primary)
            }
            Text(
                text = term.timeLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
            if (term.detailsLabel.isNotEmpty()) {
                Text(text = term.detailsLabel, style = MaterialTheme.typography.bodyMedium, color = secondary)
            }
            TermStatus(term, secondary)
        }
    }
}

@Composable
private fun TermDate(term: SubjectTermsItem.Term, primary: Color, secondary: Color) {
    val weekdayStyle = MaterialTheme.typography.bodySmall
    // Follows the font scale, so the longest weekday, "niedz.", fits and the times stay aligned.
    val width = with(LocalDensity.current) { weekdayStyle.fontSize.toDp() * 3.5f }
    Column(modifier = Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = term.dayLabel, style = MaterialTheme.typography.titleLarge, color = primary, maxLines = 1)
        Text(text = term.weekdayLabel, style = weekdayStyle, color = secondary, maxLines = 1)
    }
}

@Composable
private fun TermStatus(term: SubjectTermsItem.Term, secondary: Color) {
    val (icon, tint) = occurrenceStatusIcon(term.status) ?: return
    val label = term.statusLabel ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (term.isPast) secondary else tint
        )
    }
}
