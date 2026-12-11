package dev.retza.mak.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.retza.mak.domain.WeekOverrideScope
import dev.retza.mak.domain.WeekType
import dev.retza.mak.ui.AllProgramsHiddenNote
import dev.retza.mak.ui.shortDayNames
import dev.retza.mak.ui.components.CalendarDayUi
import dev.retza.mak.ui.components.CalendarLegendUi
import dev.retza.mak.ui.components.ClassCard
import dev.retza.mak.ui.components.ClassItemUi
import dev.retza.mak.ui.components.MakCheckbox
import dev.retza.mak.ui.components.WeekOverrideScopeChoice
import dev.retza.mak.ui.components.WeekTypeSelectField
import dev.retza.mak.ui.components.MakDialog
import dev.retza.mak.ui.components.MakDialogAction
import dev.retza.mak.ui.components.MakEmptyState
import dev.retza.mak.ui.components.MakNoteBanner
import dev.retza.mak.ui.components.MakNoteRole
import dev.retza.mak.ui.FreeDayNoteUi
import dev.retza.mak.ui.components.MakPrimaryAction
import dev.retza.mak.ui.components.MakRoundButton
import dev.retza.mak.ui.components.MakRowTitle
import dev.retza.mak.ui.components.MakScreenContent
import dev.retza.mak.ui.components.MakSecondaryAction
import dev.retza.mak.ui.components.MakSelectField
import dev.retza.mak.ui.components.distinctLabels
import dev.retza.mak.ui.components.MakSpacing
import dev.retza.mak.ui.components.MakViewSwitch
import dev.retza.mak.ui.components.courseShapeColor

enum class ScheduleView {
    List,
    Calendar
}

data class ScheduleDayUi(
    val id: String,
    val shortLabel: String,
    val dateLabel: String,
    val accessibilityLabel: String,
    val isSelected: Boolean = false,
    val isEnabled: Boolean = true
)

data class ScheduleFilterUi(
    // Null means "all programs".
    val id: Long?,
    val label: String,
    val isSelected: Boolean = false
)

data class ScheduleUiState(
    val view: ScheduleView = ScheduleView.List,
    val weekRangeLabel: String,
    val weekSubtitle: String,
    val weekTypeLabel: String,
    val weekSourceLabel: String,
    val weekType: WeekType? = null,
    val days: List<ScheduleDayUi> = emptyList(),
    val filters: List<ScheduleFilterUi> = emptyList(),
    val selectedDayLabel: String = "",
    val selectedDayCountLabel: String = "",
    val items: List<ClassItemUi> = emptyList(),
    val calendarMonthLabel: String = "",
    val calendarDays: List<CalendarDayUi> = emptyList(),
    val calendarLegend: List<CalendarLegendUi> = emptyList(),
    val calendarSelectedDayLabel: String = "",
    val calendarSelectedDayCountLabel: String = "",
    val calendarItems: List<ClassItemUi> = emptyList(),
    val showCancelled: Boolean = false,
    val hasOneWeekCorrection: Boolean = false,
    val hasFromWeekCorrection: Boolean = false,
    // False when the filter shows several calendars or the week lies outside the shown calendar.
    val canCorrectWeek: Boolean = true,
    // Shown instead of the correction action when the filter shows several calendars in a semester week.
    val weekCorrectionHint: String? = null,
    val emptyDayMessage: String = "Brak zajęć w tym dniu.",
    // Every study program of the semester is hidden on this phone; the list gives way to a note.
    val allProgramsHidden: Boolean = false,
    // Set when every calendar the view shows has a free day on the date; the classes are then not held.
    val freeDay: FreeDayNoteUi? = null,
    val calendarFreeDay: FreeDayNoteUi? = null
)

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onViewChanged: (ScheduleView) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onDaySelected: (String) -> Unit,
    onFilterSelected: (Long?) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCalendarDaySelected: (String) -> Unit,
    onShowCancelledChanged: (Boolean) -> Unit,
    onAddOneOff: () -> Unit,
    onMarkFree: () -> Unit,
    onOpenClass: (String) -> Unit,
    onSaveWeekCorrection: (WeekType, WeekOverrideScope) -> Unit,
    onClearWeekCorrection: (WeekOverrideScope) -> Unit,
    onStartSetup: () -> Unit,
    modifier: Modifier = Modifier,
    requiresSetup: Boolean = false,
    onOpenSync: () -> Unit = {},
    onOpenPrograms: () -> Unit = {}
) {
    var showWeekDialog by remember { mutableStateOf(false) }
    MakScreenContent(modifier = modifier.verticalScroll(rememberScrollState())) {
        MakViewSwitch(
            firstLabel = "Lista",
            secondLabel = "Kalendarz",
            firstSelected = state.view == ScheduleView.List,
            onFirst = { onViewChanged(ScheduleView.List) },
            onSecond = { onViewChanged(ScheduleView.Calendar) },
            modifier = Modifier.padding(top = MakSpacing.sm, bottom = MakSpacing.xs)
        )
        when {
            requiresSetup -> Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
                MakEmptyState("Nie masz jeszcze aktywnego planu. Skonfiguruj semestr i kierunek.")
                MakPrimaryAction(text = "Skonfiguruj plan", onClick = onStartSetup)
                MakSecondaryAction(text = "Pobierz plan z konta Google", onClick = onOpenSync)
            }

            state.allProgramsHidden -> AllProgramsHiddenNote(
                onOpenPrograms = onOpenPrograms,
                modifier = Modifier.padding(top = MakSpacing.md)
            )

            state.view == ScheduleView.List -> ListView(
                state = state,
                onPreviousWeek = onPreviousWeek,
                onNextWeek = onNextWeek,
                onDaySelected = onDaySelected,
                onFilterSelected = onFilterSelected,
                onShowCancelledChanged = onShowCancelledChanged,
                onAddOneOff = onAddOneOff,
                onMarkFree = onMarkFree,
                onOpenClass = onOpenClass,
                onEditWeek = { showWeekDialog = true }
            )

            else -> CalendarView(
                state = state,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onCalendarDaySelected = onCalendarDaySelected,
                onShowCancelledChanged = onShowCancelledChanged,
                onAddOneOff = onAddOneOff,
                onMarkFree = onMarkFree,
                onOpenClass = onOpenClass
            )
        }
    }
    if (showWeekDialog) {
        WeekCorrectionDialog(
            currentType = state.weekType ?: WeekType.A,
            hasOneWeekCorrection = state.hasOneWeekCorrection,
            hasFromWeekCorrection = state.hasFromWeekCorrection,
            onDismiss = { showWeekDialog = false },
            onSave = { type, scope ->
                onSaveWeekCorrection(type, scope)
                showWeekDialog = false
            },
            onClear = { scope ->
                onClearWeekCorrection(scope)
                showWeekDialog = false
            }
        )
    }
}

@Composable
private fun ListView(
    state: ScheduleUiState,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onDaySelected: (String) -> Unit,
    onFilterSelected: (Long?) -> Unit,
    onShowCancelledChanged: (Boolean) -> Unit,
    onAddOneOff: () -> Unit,
    onMarkFree: () -> Unit,
    onOpenClass: (String) -> Unit,
    onEditWeek: () -> Unit
) {
    Column {
        WeekNavigationHeader(
            state = state,
            onPreviousWeek = onPreviousWeek,
            onNextWeek = onNextWeek,
            onEditWeek = onEditWeek
        )
        DaySelector(
            days = state.days,
            isSelectedDayFree = state.freeDay != null,
            onDaySelected = onDaySelected,
            onAddOneOff = onAddOneOff,
            onMarkFree = onMarkFree
        )
        if (state.filters.isNotEmpty()) {
            ScheduleFilterSection(filters = state.filters, onFilterSelected = onFilterSelected)
        }
        MakCheckbox(
            label = "Pokaż odwołane",
            checked = state.showCancelled,
            onCheckedChange = onShowCancelledChanged,
            modifier = Modifier.padding(bottom = MakSpacing.md)
        )
        MakRowTitle(title = state.selectedDayLabel, meta = state.selectedDayCountLabel)
        state.freeDay?.let { MakNoteBanner(title = it.title, subtitle = it.subtitle, role = MakNoteRole.Neutral) }
        if (state.items.isEmpty()) {
            if (state.freeDay == null) MakEmptyState(state.emptyDayMessage)
        } else {
                Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
                state.items.forEach { item ->
                    ClassCard(item = item, onClick = { onOpenClass(item.id) })
                }
            }
        }
    }
}

@Composable
private fun WeekNavigationHeader(
    state: ScheduleUiState,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onEditWeek: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MakSpacing.xs, bottom = MakSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MakRoundButton("Poprzedni tydzień", Icons.AutoMirrored.Outlined.ArrowBack, onPreviousWeek)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(state.weekRangeLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    state.weekSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            MakRoundButton("Następny tydzień", Icons.AutoMirrored.Outlined.ArrowForward, onNextWeek)
        }
        WeekTypeBadge(
            weekTypeLabel = state.weekTypeLabel,
            weekSourceLabel = state.weekSourceLabel,
            canCorrect = state.canCorrectWeek,
            hint = state.weekCorrectionHint,
            onClick = onEditWeek
        )
    }
}

// Width in sp units below which the week row puts the action under the labels.
private const val WEEK_BADGE_ROW_MIN_WIDTH = 180f

@Composable
private fun WeekTypeBadge(
    weekTypeLabel: String,
    weekSourceLabel: String,
    canCorrect: Boolean,
    hint: String?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    // Without one calendar to correct the row is plain information, not an action that saves nothing.
    val action = if (canCorrect) {
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription =
                    "Zmień oznaczenie tygodnia, obecnie: $weekTypeLabel, źródło: $weekSourceLabel"
            }
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(
                width = 2.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape
            )
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .then(action)
            .padding(horizontal = MakSpacing.md, vertical = MakSpacing.xs),
        verticalArrangement = Arrangement.Center
    ) {
        // Type above source; with a large font scale the action moves to its own line, so no word
        // is broken inside.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)) {
            val stacked = maxWidth.value / LocalDensity.current.fontScale < WEEK_BADGE_ROW_MIN_WIDTH
            val labels: @Composable () -> Unit = {
                Text(
                    text = weekTypeLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                if (weekSourceLabel.isNotBlank()) {
                    Text(
                        text = weekSourceLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
            val correctAction: @Composable () -> Unit = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MakSpacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Zmień",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)) {
                    labels()
                    if (canCorrect) correctAction()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MakSpacing.sm)
                ) {
                    Column(modifier = Modifier.weight(1f)) { labels() }
                    if (canCorrect) correctAction()
                }
            }
        }
        hint?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = MakSpacing.xs)
            )
        }
    }
}

@Composable
private fun ScheduleFilterSection(
    filters: List<ScheduleFilterUi>,
    onFilterSelected: (Long?) -> Unit
) {
    val selectedFilter = filters.firstOrNull { it.isSelected } ?: filters.first()
    val labelById = filters.map { it.id }.zip(distinctLabels(filters.map { it.label })).toMap()
    val selectedLabel = labelById[selectedFilter.id].orEmpty()
    MakSelectField(
        label = "Kierunek",
        value = selectedLabel,
        options = filters,
        onSelected = { onFilterSelected(it.id) },
        optionLabel = { labelById[it.id].orEmpty() },
        modifier = Modifier.padding(bottom = MakSpacing.sm)
    )
}

@Composable
private fun DaySelector(
    days: List<ScheduleDayUi>,
    isSelectedDayFree: Boolean,
    onDaySelected: (String) -> Unit,
    onAddOneOff: () -> Unit,
    onMarkFree: () -> Unit
) {
    // A long press selects the day first, so the menu always acts on the selected day.
    // The menu keeps the pressed day's id, so it opens before the new selection reaches the state.
    var menuDayId by rememberSaveable { mutableStateOf<String?>(null) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = MakSpacing.md),
        // No gaps: seven day cells need at least 40 dp each at a 320 dp screen width.
        horizontalArrangement = Arrangement.Start
    ) {
        days.forEach { day ->
            val selected = day.isSelected
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .combinedClickable(
                            enabled = day.isEnabled,
                            role = Role.Tab,
                            onLongClickLabel = "Opcje dnia",
                            onLongClick = {
                                onDaySelected(day.id)
                                menuDayId = day.id
                            },
                            onClick = { onDaySelected(day.id) }
                        )
                        .heightIn(min = 48.dp)
                        .padding(vertical = MakSpacing.sm)
                        .semantics {
                            contentDescription = day.accessibilityLabel
                            this.selected = selected
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)
                ) {
                    Text(
                        day.shortLabel,
                        fontSize = 12.sp,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        day.dateLabel,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
                DayMenu(
                    expanded = menuDayId == day.id,
                    title = day.accessibilityLabel,
                    canMarkFree = !isSelectedDayFree,
                    onDismiss = { menuDayId = null },
                    onAddOneOff = onAddOneOff,
                    onMarkFree = onMarkFree
                )
            }
        }
    }
}

@Composable
private fun DayMenu(
    expanded: Boolean,
    title: String,
    canMarkFree: Boolean,
    onDismiss: () -> Unit,
    onAddOneOff: () -> Unit,
    onMarkFree: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = MakSpacing.lg, vertical = MakSpacing.sm)
        )
        DropdownMenuItem(
            text = { Text("Dodaj termin jednorazowy") },
            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            onClick = {
                onDismiss()
                onAddOneOff()
            }
        )
        if (canMarkFree) {
            DropdownMenuItem(
                text = { Text("Oznacz jako wolny") },
                leadingIcon = { Icon(Icons.Outlined.EventBusy, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onMarkFree()
                }
            )
        }
    }
}

@Composable
private fun CalendarView(
    state: ScheduleUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCalendarDaySelected: (String) -> Unit,
    onShowCancelledChanged: (Boolean) -> Unit,
    onAddOneOff: () -> Unit,
    onMarkFree: () -> Unit,
    onOpenClass: (String) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MakRoundButton("Poprzedni miesiąc", Icons.AutoMirrored.Outlined.ArrowBack, onPreviousMonth)
            Text(state.calendarMonthLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            MakRoundButton("Następny miesiąc", Icons.AutoMirrored.Outlined.ArrowForward, onNextMonth)
        }
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            shortDayNames.values.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        state.calendarDays.chunked(7).forEach { week ->
            // No gaps: seven day cells need at least 40 dp each at a 320 dp screen width.
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day -> CalendarDay(day, onCalendarDaySelected) }
                repeat(7 - week.size) {
                    Box(Modifier.weight(1f).heightIn(min = 48.dp))
                }
            }
        }
        CalendarLegend(state.calendarLegend)
        MakCheckbox(
            label = "Pokaż odwołane",
            checked = state.showCancelled,
            onCheckedChange = onShowCancelledChanged,
            modifier = Modifier.padding(bottom = MakSpacing.md)
        )
        MakRowTitle(title = state.calendarSelectedDayLabel, meta = state.calendarSelectedDayCountLabel)
        Column(
            verticalArrangement = Arrangement.spacedBy(MakSpacing.sm),
            modifier = Modifier.padding(bottom = MakSpacing.md)
        ) {
            MakSecondaryAction(
                text = "Dodaj termin jednorazowy",
                icon = Icons.Outlined.Add,
                onClick = onAddOneOff
            )
            if (state.calendarFreeDay == null) {
                MakSecondaryAction(
                    text = "Oznacz jako wolny",
                    icon = Icons.Outlined.EventBusy,
                    onClick = onMarkFree
                )
            }
        }
        state.calendarFreeDay?.let { MakNoteBanner(title = it.title, subtitle = it.subtitle, role = MakNoteRole.Neutral) }
        if (state.calendarItems.isEmpty()) {
            if (state.calendarFreeDay == null) MakEmptyState(state.emptyDayMessage)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(MakSpacing.md)) {
                state.calendarItems.forEach { item ->
                    ClassCard(item = item, onClick = { onOpenClass(item.id) })
                }
            }
        }
    }
}

@Composable
private fun RowScope.CalendarDay(day: CalendarDayUi, onSelected: (String) -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val fontScale = LocalDensity.current.fontScale
    val largeFont = fontScale >= 2f
    val markerSize = when {
        largeFont -> 6.dp
        day.markers.size <= 3 && !day.hasMoreMarkers -> 8.dp
        else -> 6.dp
    }
    val bandColor = MaterialTheme.colorScheme.secondaryContainer
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(
                if (day.isFreeDay) {
                    // A band across the cell; the rounded ends are dropped where it joins a free neighbour.
                    Modifier.drawBehind {
                        val bandHeight = 36.dp.toPx()
                        val radius = 18.dp.toPx()
                        val top = (size.height - bandHeight) / 2f
                        drawRoundRect(
                            color = bandColor,
                            topLeft = Offset(0f, top),
                            size = Size(size.width, bandHeight),
                            cornerRadius = CornerRadius(radius)
                        )
                        // Where the band joins a free neighbour, the rounded end is squared off.
                        if (day.joinsPrevious) {
                            drawRect(bandColor, Offset(0f, top), Size(radius, bandHeight))
                        }
                        if (day.joinsNext) {
                            drawRect(bandColor, Offset(size.width - radius, top), Size(radius, bandHeight))
                        }
                    }
                } else Modifier
            )
            .then(
                if (day.isToday && !day.isSelected) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape)
                } else Modifier
            )
            .background(if (day.isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .selectable(selected = day.isSelected, role = Role.Button, onClick = { onSelected(day.id) })
            .semantics {
                contentDescription = day.accessibilityLabel
                selected = day.isSelected
            }
            .testTag("calendar-day-${day.id}")
            .padding(top = 5.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            day.dayLabel,
            fontSize = 13.sp,
            color = when {
                day.isSelected -> MaterialTheme.colorScheme.onPrimary
                day.isFreeDay -> MaterialTheme.colorScheme.onSecondaryContainer
                day.isInCurrentMonth -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            },
            modifier = Modifier.testTag("calendar-day-number-${day.id}")
        )
        // Always drawn, also without markers, so every cell of a week has the same height.
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .padding(top = 2.dp)
                .height(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            day.markers.forEach { marker ->
                CalendarMarker(
                    color = if (day.isSelected) MaterialTheme.colorScheme.onPrimary else courseMarkerTint(marker.colorHex),
                    changed = marker.isChanged,
                    cancelled = marker.isCancelled,
                    size = markerSize,
                    modifier = Modifier.testTag("calendar-marker-${marker.id}")
                )
            }
            if (day.hasMoreMarkers) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (day.isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(8.dp).testTag("calendar-marker-overflow-${day.id}")
                )
            }
        }
    }
}

@Composable
private fun courseMarkerTint(hex: String?): Color =
    courseShapeColor(hex, MaterialTheme.colorScheme.background)

@Composable
private fun CalendarMarker(
    color: Color,
    changed: Boolean,
    cancelled: Boolean = false,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val shape = CircleShape
    val strokeWidth = if (size >= 8.dp) 1.5.dp else 1.dp
    Box(
        modifier = modifier
            .size(size)
            .then(
                when {
                    cancelled -> Modifier.drawBehind {
                        val stroke = strokeWidth.toPx()
                        val inset = stroke / 2f
                        drawLine(
                            color = color,
                            start = Offset(inset, inset),
                            end = Offset(this.size.width - inset, this.size.height - inset),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = color,
                            start = Offset(this.size.width - inset, inset),
                            end = Offset(inset, this.size.height - inset),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                    changed -> Modifier.border(strokeWidth, color, shape)
                    else -> Modifier.background(color, shape)
                }
            )
    )
}

@Composable
private fun CalendarLegend(items: List<CalendarLegendUi>) {
    if (items.isEmpty()) return
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MakSpacing.md, bottom = MakSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(MakSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MakSpacing.xs)
    ) {
        items.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.isFreeDay) {
                    Box(
                        Modifier
                            .size(width = 12.dp, height = 10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                    )
                } else {
                    CalendarMarker(
                        color = if (item.isChange || item.isCancelled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            courseMarkerTint(item.colorHex)
                        },
                        changed = item.isChange,
                        cancelled = item.isCancelled
                    )
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WeekCorrectionDialog(
    currentType: WeekType,
    hasOneWeekCorrection: Boolean,
    hasFromWeekCorrection: Boolean,
    onDismiss: () -> Unit,
    onSave: (WeekType, WeekOverrideScope) -> Unit,
    onClear: (WeekOverrideScope) -> Unit
) {
    var type by remember { mutableStateOf(currentType) }
    var scope by remember { mutableStateOf(WeekOverrideScope.ONE_WEEK) }
    MakDialog(
        title = "Zmień tydzień A/B",
        description = "Wybierz oznaczenie i zakres zmiany. W każdym momencie możesz wrócić do automatycznego planu.",
        onDismiss = onDismiss,
        dismissAction = MakDialogAction("Anuluj", onDismiss),
        confirmAction = MakDialogAction("Zapisz", { onSave(type, scope) })
    ) {
        WeekTypeSelectField(
            label = "Oznaczenie tygodnia",
            value = type,
            onSelected = { type = it }
        )
        WeekOverrideScopeChoice(selected = scope, onSelected = { scope = it })
        MakSecondaryAction(
            text = "Usuń korektę",
            onClick = { onClear(scope) },
            enabled = if (scope == WeekOverrideScope.ONE_WEEK) hasOneWeekCorrection else hasFromWeekCorrection
        )
    }
}
