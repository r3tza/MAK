package dev.retza.mak.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.compose.ui.platform.LocalContext
import dev.retza.mak.R
import androidx.glance.layout.size
import androidx.glance.ImageProvider
import androidx.glance.Image
import androidx.glance.ColorFilter
import androidx.glance.GlanceTheme
import androidx.glance.color.ColorProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.semantics
import androidx.glance.semantics.testTag
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.retza.mak.MainActivity
import dev.retza.mak.domain.OccurrencePhase
import dev.retza.mak.ui.classCountLabel
import dev.retza.mak.ui.components.CurrentClassTint
import dev.retza.mak.ui.components.courseShapeColor
import dev.retza.mak.ui.components.courseTextColor
import dev.retza.mak.ui.components.parseHexColor
import dev.retza.mak.ui.theme.MakOrange
import dev.retza.mak.ui.theme.MakOrangeDark
import dev.retza.mak.ui.theme.MakOrangeSoft
import dev.retza.mak.ui.theme.MakOrangeSoftDark
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.stateIn
import org.koin.core.context.GlobalContext

class MakTodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(MakWidgetSizes.responsiveSizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) = coroutineScope {
        val koin = GlobalContext.get()
        // An update during a running session only recomposes, so the session follows the data itself.
        // The first state is read before the content, so the widget never draws an empty frame.
        val states = WidgetPlanLoader(
            semesterRepository = koin.get(),
            activePlanSource = koin.get(),
            activePlanProvider = koin.get(),
            clock = koin.get(),
            refreshScheduler = AlarmWidgetRefreshScheduler(context, koin.get()),
            timeTicks = WidgetTimeTicks.ticks
        ).states().stateIn(this)

        provideContent {
            val state by states.collectAsState()
            GlanceTheme {
                MakTodayWidgetContent(context, state)
            }
        }
    }
}
class MakTodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MakTodayWidget()
}

@Composable
private fun MakTodayWidgetContent(context: Context, state: WidgetUiState) {
    val layoutMode = widgetLayoutMode(LocalSize.current.width, LocalSize.current.height)
    val layoutPolicy = widgetLayoutPolicy(layoutMode)
    val openTodayAction = actionStartActivity(
        Intent(context, MainActivity::class.java).putExtra(
            MainActivity.EXTRA_OPEN_TODAY,
            true
        )
    )
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .appWidgetBackground()
            .cornerRadius(16.dp)
            .padding(12.dp)
            .clickable(openTodayAction),
        verticalAlignment = Alignment.Top,
        horizontalAlignment = Alignment.Start
    ) {
        WidgetHeader(state)
        Spacer(GlanceModifier.height(WidgetHeaderSpacing))
        when (state) {
            is WidgetUiState.NoActiveSemester -> WidgetMessage("Brak aktywnego semestru")
            is WidgetUiState.OutsideSemester -> WidgetMessage("Poza zakresem semestru")
            is WidgetUiState.AllProgramsHidden -> WidgetMessage("Wszystkie kierunki są ukryte na tym telefonie.")
            is WidgetUiState.EmptyDay -> {
                WidgetMessage(if (state.isTomorrow) "Jutro bez zajęć" else "Brak zajęć na dziś")
            }
            is WidgetUiState.FreeDay -> WidgetFreeDay(state)
            is WidgetUiState.Error -> WidgetMessage(state.message)
            is WidgetUiState.Ready -> {
                state.freeDayLabel?.let { label -> WidgetFreeDayLine(label) }
                WidgetOccurrenceList(
                    items = state.items,
                    openTodayAction = openTodayAction,
                    layoutPolicy = layoutPolicy,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                )
            }
        }
    }
}

@Composable
internal fun WidgetOccurrenceList(
    items: List<WidgetOccurrenceUi>,
    openTodayAction: androidx.glance.action.Action,
    layoutPolicy: WidgetLayoutPolicy,
    modifier: GlanceModifier
) {
    LazyColumn(
        modifier = modifier.semantics { testTag = "widget-list" }
    ) {
        itemsIndexed(
            items = items,
            itemId = { _, item -> widgetOccurrenceItemId(item.id) }
        ) { index, item ->
            WidgetOccurrenceListItem(
                item = item,
                openTodayAction = openTodayAction,
                layoutPolicy = layoutPolicy,
                showSeparator = index < items.lastIndex,
                separatorIndex = index
            )
        }
    }
}

@Composable
private fun WidgetOccurrenceListItem(
    item: WidgetOccurrenceUi,
    openTodayAction: androidx.glance.action.Action,
    layoutPolicy: WidgetLayoutPolicy,
    showSeparator: Boolean,
    separatorIndex: Int
) {
    Column {
        WidgetOccurrenceRow(item, openTodayAction, layoutPolicy)
        if (showSeparator) {
            Spacer(GlanceModifier.height(2.dp))
            Spacer(
                GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .semantics { testTag = "widget-separator-$separatorIndex" }
            )
            Spacer(GlanceModifier.height(2.dp))
        }
    }
}

@Composable
internal fun WidgetHeader(state: WidgetUiState) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .semantics { testTag = "widget-header" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = state.dateLabel,
                style = TextStyle(
                    color = GlanceTheme.colors.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            when (state) {
                is WidgetUiState.EmptyDay -> WidgetHeaderDetails(state.weekLabel, 0, 0)
                is WidgetUiState.FreeDay -> WidgetHeaderDetails(state.weekLabel, 0, 0)
                is WidgetUiState.Ready -> WidgetHeaderDetails(
                    state.weekLabel,
                    state.items.size,
                    state.collisionCount
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun WidgetHeaderDetails(weekLabel: String, count: Int, collisionCount: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetWeekLabel(weekLabel)
        Spacer(GlanceModifier.width(4.dp))
        Text(
            text = classCountLabel(count),
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 11.sp
            ),
            maxLines = 1
        )
        if (collisionCount > 0) {
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = widgetConflictCountLabel(collisionCount),
                style = TextStyle(
                    color = GlanceTheme.colors.error,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetWeekLabel(label: String) {
    Text(
        text = "$label,",
        style = TextStyle(
            color = GlanceTheme.colors.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1
    )
}

@Composable
private fun WidgetMessage(message: String) {
    Text(
        text = message,
        style = TextStyle(
            color = GlanceTheme.colors.onBackground,
            fontSize = 13.sp
        ),
        maxLines = 2
    )
}

@Composable
private fun WidgetFreeDay(state: WidgetUiState.FreeDay) {
    Column {
        Text(
            text = "Dzień wolny",
            style = TextStyle(
                color = GlanceTheme.colors.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        state.detail?.let { detail ->
            Text(
                text = detail,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp
                ),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun WidgetFreeDayLine(label: String) {
    Text(
        text = label,
        modifier = GlanceModifier.padding(bottom = 4.dp),
        style = TextStyle(
            color = GlanceTheme.colors.onBackground,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1
    )
}

@Composable
private fun WidgetOccurrenceRow(
    item: WidgetOccurrenceUi,
    openTodayAction: androidx.glance.action.Action,
    layoutPolicy: WidgetLayoutPolicy
) {
    val rawColor = item.courseColor?.let(::parseHexColor)
    val widgetBackground = if (item.phase == OccurrencePhase.CURRENT && rawColor != null) {
        GlanceTheme.colors.widgetBackground.getColor(LocalContext.current)
    } else null
    // Fitted to the resolved widget background only for the running class, which gets the tint.
    val currentTint = remember(item.courseColor, widgetBackground) {
        if (rawColor != null && widgetBackground != null) {
            val fittedColor = courseShapeColor(rawColor, widgetBackground)
            CurrentRowTint(
                gradient = currentGradient(fittedColor),
                labelColor = courseTextColor(fittedColor, CurrentClassTint.startBackground(fittedColor, widgetBackground))
            )
        } else null
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .then(currentTint?.let { GlanceModifier.background(it.gradient) } ?: GlanceModifier)
            .clickable(openTodayAction),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(layoutPolicy.accentHeight)
                .then(
                    rawColor?.let { GlanceModifier.background(widgetCourseColor(it)) }
                        ?: GlanceModifier.background(Color.Transparent)
                )
                .cornerRadius(2.dp)
        ) {}
        Spacer(GlanceModifier.width(8.dp))
        val past = item.phase == OccurrencePhase.PAST
        Text(
            text = "${item.startTime}-${item.endTime}",
            modifier = GlanceModifier.width(62.dp),
            style = TextStyle(
                color = if (past) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onBackground,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = truncateWidgetText(item.name, layoutPolicy.nameCharacterLimit),
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = if (past) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onBackground,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = layoutPolicy.nameMaxLines
                )
                if (item.phase == OccurrencePhase.CURRENT) {
                    Spacer(GlanceModifier.width(4.dp))
                    WidgetPhaseLabel(currentTint?.labelColor)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = widgetMetadataLabel(item, layoutPolicy),
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
            if (widgetShouldShowConflict(item)) {
                WidgetConflictAlert(item)
            }
            if (widgetShouldShowNotes(item, layoutPolicy)) {
                item.classNote?.let {
                    WidgetNoteLine(
                        icon = R.drawable.ic_widget_note,
                        contentDescription = "Notatka do zajęć",
                        text = it,
                        layoutPolicy = layoutPolicy,
                        occurrenceNote = false
                    )
                }
                item.occurrenceNote?.let {
                    WidgetNoteLine(
                        icon = R.drawable.ic_widget_calendar,
                        contentDescription = "Notatka do terminu",
                        text = it,
                        layoutPolicy = layoutPolicy,
                        occurrenceNote = true
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConflictAlert(item: WidgetOccurrenceUi) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ColorProvider(day = MakOrangeSoft, night = MakOrangeSoftDark))
            .cornerRadius(4.dp)
            .padding(4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(14.dp)
                .background(ColorProvider(day = MakOrange, night = MakOrangeDark))
        ) {}
        Spacer(GlanceModifier.width(4.dp))
        Text(
            text = item.conflictLabel.orEmpty(),
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = ColorProvider(day = MakOrange, night = MakOrangeDark),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun WidgetPhaseLabel(tintedColor: Color?) {
    // The tinted color already fits the resolved background, so both themes use it.
    val labelColor = tintedColor?.let { ColorProvider(day = it, night = it) } ?: GlanceTheme.colors.onBackground
    Text(
        text = "Teraz",
        style = TextStyle(
            color = labelColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1
    )
}

private class CurrentRowTint(val gradient: ImageProvider, val labelColor: Color)

/** A transparent overlay keeps the launcher's dynamic surface visible below the course tint. */
private fun currentGradient(color: Color): ImageProvider {
    val bitmap = Bitmap.createBitmap(256, 2, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            256f,
            0f,
            intArrayOf(
                color.copy(alpha = CurrentClassTint.START).toArgb(),
                color.copy(alpha = CurrentClassTint.MIDDLE).toArgb(),
                color.copy(alpha = 0f).toArgb()
            ),
            floatArrayOf(0f, CurrentClassTint.MIDDLE_STOP, 1f),
            Shader.TileMode.CLAMP
        )
    }
    Canvas(bitmap).drawRect(0f, 0f, 256f, 2f, paint)
    return ImageProvider(bitmap)
}

@Composable
private fun WidgetNoteLine(
    icon: Int,
    contentDescription: String,
    text: String,
    layoutPolicy: WidgetLayoutPolicy,
    occurrenceNote: Boolean
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = contentDescription,
            modifier = GlanceModifier.size(12.dp),
            colorFilter = ColorFilter.tint(
                if (occurrenceNote) GlanceTheme.colors.tertiary else GlanceTheme.colors.primary
            )
        )
        Spacer(GlanceModifier.width(4.dp))
        Text(
            text = truncateWidgetText(text, layoutPolicy.noteCharacterLimit),
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = GlanceTheme.colors.onBackground,
                fontSize = 11.sp
            ),
            maxLines = 1
        )
    }
}

internal fun widgetMetadataLabel(
    item: WidgetOccurrenceUi,
    layoutPolicy: WidgetLayoutPolicy
): String {
    return listOfNotNull(
        item.courseName.takeIf(String::isNotBlank),
        item.roomLabel.takeIf(String::isNotBlank),
        item.teacherName
            ?.takeIf { layoutPolicy.includeTeacher && it.isNotBlank() }
            ?.let { truncateWidgetText(it, 28) }
    ).joinToString(", ") {
        truncateWidgetText(it, layoutPolicy.metadataCharacterLimit)
    }
}

// The widget follows the system theme, so white and the app's dark card approximate its background.
private fun widgetCourseColor(color: Color): androidx.glance.unit.ColorProvider = ColorProvider(
    day = Color(courseShapeColor(color.toArgb(), WidgetDayBackground)),
    night = Color(courseShapeColor(color.toArgb(), WidgetNightBackground))
)

private val WidgetDayBackground = 0xFFFFFFFF.toInt()
private val WidgetNightBackground = 0xFF202B40.toInt()
