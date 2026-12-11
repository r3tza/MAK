package dev.retza.mak.ui.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.retza.mak.domain.WeekType
import dev.retza.mak.ui.FreeDayNoteUi
import dev.retza.mak.ui.components.ClassItemUi
import dev.retza.mak.ui.components.CalendarDayUi
import dev.retza.mak.ui.components.CalendarLegendUi
import dev.retza.mak.ui.components.CalendarMarkerUi
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScheduleScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun listShowsWeekStateAndOpensCorrectionWithoutDetachedMenuAt320Dp() {
        setScheduleContent(
            state = scheduleState(
                filters = listOf(
                    ScheduleFilterUi(null, "Wszystkie", true),
                    ScheduleFilterUi(3L, "Informatyka", false)
                )
            )
        )

        composeTestRule.onNodeWithText("Plan zajęć").assertDoesNotExist()
        composeTestRule.onNodeWithText("1 wrz - 7 wrz").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tydzień A").assertIsDisplayed()
        composeTestRule.onNodeWithText("Korekta ręczna").assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription(
                "Zmień oznaczenie tygodnia, obecnie: Tydzień A, źródło: Korekta ręczna"
            )
            .performClick()
        composeTestRule.onNodeWithText("Zmień tydzień A/B").assertIsDisplayed()
        composeTestRule.onAllNodesWithContentDescription("Więcej opcji").assertCountEquals(0)
    }

    @Test
    fun listShowsFreeDayBannerInsteadOfEmptyMessageAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                freeDay = FreeDayNoteUi("Dzień wolny: Rektorskie", "Zajęcia cykliczne się nie odbywają.")
            )
        )

        composeTestRule.onNodeWithText("Dzień wolny: Rektorskie").assertIsDisplayed()
        composeTestRule.onNodeWithText("Brak zajęć w tym dniu dla wybranego kierunku.").assertDoesNotExist()
    }

    @Test
    fun listDayLongPressSelectsDayAndOpensMenuWithBothActionsAt320Dp() {
        var selectedDay: String? = null
        var addedOneOff = 0
        var markedFree = 0
        setScheduleContent(
            state = scheduleState(),
            onDaySelected = { selectedDay = it },
            onListDayAddOneOff = { addedOneOff += 1 },
            onListDayMarkFree = { markedFree += 1 }
        )

        composeTestRule.onNodeWithContentDescription("Poniedziałek, 3 września 2026")
            .performTouchInput { longClick() }

        assertEquals("2026-09-03", selectedDay)
        composeTestRule.onNodeWithText("Poniedziałek, 3 września 2026").assertIsDisplayed()
        composeTestRule.onNodeWithText("Oznacz jako wolny").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dodaj termin jednorazowy").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("Oznacz jako wolny").assertDoesNotExist()
        assertEquals(1, addedOneOff)
        assertEquals(0, markedFree)
    }

    @Test
    fun listDayMenuOpensFromAccessibilityActionWithoutMarkFreeOnFreeDayAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                freeDay = FreeDayNoteUi("Dzień wolny: Rektorskie", "Zajęcia cykliczne się nie odbywają.")
            )
        )
        val day = composeTestRule.onNodeWithContentDescription("Poniedziałek, 1 września 2026")
        assertEquals("Opcje dnia", day.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnLongClick)?.label)

        day.performSemanticsAction(SemanticsActions.OnLongClick)

        composeTestRule.onNodeWithText("Dodaj termin jednorazowy").assertIsDisplayed()
        composeTestRule.onNodeWithText("Oznacz jako wolny").assertDoesNotExist()
    }

    @Test
    fun listShowsCancelledToggleSharedWithCalendarAt320Dp() {
        var showCancelled: Boolean? = null
        setScheduleContent(
            state = scheduleState(
                filters = listOf(
                    ScheduleFilterUi(null, "Wszystkie", true),
                    ScheduleFilterUi(3L, "Informatyka", false)
                )
            ),
            onShowCancelledChanged = { showCancelled = it }
        )

        val toggle = composeTestRule.onNodeWithText("Pokaż odwołane").assertIsDisplayed()
        val dayTitle = composeTestRule.onNodeWithText("Poniedziałek").assertIsDisplayed()
        assertTrue(toggle.fetchSemanticsNode().boundsInRoot.top < dayTitle.fetchSemanticsNode().boundsInRoot.top)
        toggle.performClick()
        assertEquals(true, showCancelled)
    }

    @Test
    fun weekRowWithoutCorrectableCalendarIsInformationOnlyAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                weekTypeLabel = "Różne tygodnie",
                weekSourceLabel = "Różne kalendarze",
                canCorrectWeek = false,
                weekCorrectionHint = "Wybierz kierunek w polu „Kierunek”, aby zmienić tydzień."
            )
        )

        composeTestRule.onNodeWithText("Wybierz kierunek w polu „Kierunek”, aby zmienić tydzień.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Zmień").assertDoesNotExist()
        composeTestRule.onAllNodes(hasClickAction() and hasText("Różne tygodnie", substring = true))
            .assertCountEquals(0)
    }

    @Test
    fun weekRowOutsideTheSemesterHasNoHintAndNoCorrectionAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                weekTypeLabel = "Poza semestrem",
                weekSourceLabel = "",
                canCorrectWeek = false,
                weekCorrectionHint = null
            )
        )

        composeTestRule.onNodeWithText("Poza semestrem").assertIsDisplayed()
        composeTestRule.onNodeWithText("Wybierz kierunek w polu „Kierunek”, aby zmienić tydzień.").assertDoesNotExist()
        composeTestRule.onNodeWithText("Zmień").assertDoesNotExist()
    }

    @Test
    fun calendarHidesMarkFreeActionOnlyOnAFreeDayAt320Dp() {
        val calendarState = scheduleState().copy(
            view = ScheduleView.Calendar,
            calendarMonthLabel = "listopad 2026",
            calendarSelectedDayLabel = "Niedziela, 1 listopada 2026",
            calendarSelectedDayCountLabel = "0 zajęć"
        )
        setScheduleContent(
            state = calendarState.copy(
                calendarFreeDay = FreeDayNoteUi("Dzień wolny: Wszystkich Świętych", "Zajęcia cykliczne się nie odbywają.")
            )
        )
        composeTestRule.onNodeWithText("Oznacz jako wolny").assertDoesNotExist()
    }

    @Test
    fun calendarShowsMarkFreeActionOnAWorkingDayAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                view = ScheduleView.Calendar,
                calendarMonthLabel = "wrzesień 2026",
                calendarSelectedDayLabel = "Wtorek, 1 września 2026",
                calendarSelectedDayCountLabel = "0 zajęć"
            )
        )
        composeTestRule.onNodeWithText("Oznacz jako wolny").assertIsDisplayed()
    }

    @Test
    fun filterShowsSelectedCourseInFieldAt320Dp() {
        val selectedCourse = "Bardzo długa nazwa kierunku Informatyka i analiza danych"
        setScheduleContent(
            state = scheduleState(
                filters = listOf(
                    ScheduleFilterUi(null, "Wszystkie", false),
                    ScheduleFilterUi(
                         3L,
                        selectedCourse,
                        true
                    )
                )
            )
        )

        composeTestRule.onNodeWithText("Kierunek").assertIsDisplayed()
        composeTestRule.onNodeWithText(selectedCourse).assertIsDisplayed()
    }

    @Test
    fun cardExposesNeutralConflictRangePartnerAndOrderedDetailsInDarkThemeAt390Dp() {
        val item = ClassItemUi(
            id = "class-1",
            name = "Bardzo długa nazwa zajęć z analizą danych",
            type = "Laboratorium",
            courseName = "Informatyka",
            startTime = "09:00",
            endTime = "10:30",
            room = "L204",
            building = "Budynek A",
            teacherName = "Bardzo długi tytuł i nazwisko prowadzącego",
            classNote = "Przynieś projekt",
            conflictLabel = "Kolizja 09:30-10:00",
            conflictWith = "Matematyka"
        )
        setScheduleContent(
            width = 390.dp,
            darkTheme = true,
            state = scheduleState(items = listOf(item))
        )

        composeTestRule.onNodeWithText("Laboratorium").assertIsDisplayed()
        composeTestRule.onNodeWithText("L204, Budynek A, Bardzo długi tytuł i nazwisko prowadzącego")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Kolizja 09:30-10:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("Z: Matematyka").assertIsDisplayed()
        composeTestRule.onNodeWithText("Przynieś projekt").assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription(
                "09:00-10:30, Bardzo długa nazwa zajęć z analizą danych, Informatyka, Laboratorium, L204, Budynek A, Bardzo długi tytuł i nazwisko prowadzącego, Kolizja 09:30-10:00, z: Matematyka, Notatka do zajęć: Przynieś projekt"
            )
            .assertIsDisplayed()
    }

    @Test
    fun cardShowsBothNoteLabelsAt320Dp() {
        val item = ClassItemUi(
            id = "class-notes",
            name = "Analiza danych",
            type = "Wykład",
            courseName = "Informatyka",
            startTime = "09:00",
            endTime = "10:30",
            classNote = "Przynieś projekt",
            occurrenceNote = "Kolokwium"
        )
        setScheduleContent(state = scheduleState(items = listOf(item)))

        composeTestRule.onNodeWithText("Informatyka").assertIsDisplayed()
        // Notes show as icon lines; the kind stays in the card description for TalkBack.
        composeTestRule.onNodeWithText("Notatka do zajęć").assertDoesNotExist()
        composeTestRule.onNodeWithText("Notatka do terminu").assertDoesNotExist()
        composeTestRule.onNode(hasContentDescription("Notatka do zajęć: Przynieś projekt", substring = true)).assertExists()
        composeTestRule.onNode(hasContentDescription("Notatka do terminu: Kolokwium", substring = true)).assertExists()
        composeTestRule.onNodeWithText("Przynieś projekt").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kolokwium").assertIsDisplayed()
    }

    @Test
    fun cardSeparatorSpansContentHeightWithLongNameAndBothNotesAt320Dp() {
        val name = "Bardzo długa nazwa zajęć z analizą danych i statystyką"
        val item = ClassItemUi(
            id = "class-divider",
            name = name,
            type = "Wykład",
            courseName = "Informatyka",
            startTime = "09:00",
            endTime = "10:30",
            classNote = "Przynieś projekt",
            occurrenceNote = "Kolokwium"
        )
        setScheduleContent(state = scheduleState(items = listOf(item)))

        val card = composeTestRule.onNode(hasContentDescription(name, substring = true))
            .fetchSemanticsNode().boundsInRoot
        val divider = composeTestRule.onNodeWithTag("class-card-divider", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val density = composeTestRule.density.density
        assertEquals("separator is 1 dp wide", density, divider.width, 1f)
        // The card pads its content by 12 dp at the top and at the bottom.
        assertEquals("separator spans the content height", card.height - 24f * density, divider.height, 1f)
    }

    @Test
    fun longCourseNameKeepsClassTypeVisibleAt320Dp() {
        val item = ClassItemUi(
            id = "class-long-course",
            name = "Analiza danych",
            type = "Laboratorium",
            courseName = "Bardzo długa nazwa kierunku Informatyka i analiza danych",
            startTime = "09:00",
            endTime = "10:30",
            room = "L204"
        )

        setScheduleContent(state = scheduleState(items = listOf(item)))

        composeTestRule.onNodeWithText(
            "Bardzo długa nazwa kierunku Informatyka i analiza danych"
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Laboratorium").assertIsDisplayed()
    }

    @Test
    fun filterWithRepeatedCourseNamesSelectsByIdAt320Dp() {
        var selected: Long? = null
        setScheduleContent(
            state = scheduleState(
                filters = listOf(
                    ScheduleFilterUi(null, "Wszystkie", true),
                    ScheduleFilterUi(1L, "Informatyka"),
                    ScheduleFilterUi(2L, "Informatyka")
                )
            ),
            onFilterSelected = { selected = it }
        )

        composeTestRule.onNodeWithText("Kierunek").performClick()
        composeTestRule.onNodeWithText("Informatyka (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Informatyka (2)").performClick()

        assertEquals(2L, selected)
    }

    @Test
    fun calendarShowsCancelledToggleAndOneOffActionWithoutExpansionAt320Dp() {
        var addedOneOff = 0
        var showCancelled: Boolean? = null
        setScheduleContent(
            state = scheduleState().copy(
                view = ScheduleView.Calendar,
                calendarMonthLabel = "wrzesień 2026",
                calendarDays = listOf(
                    CalendarDayUi(
                        id = "2026-09-01",
                        dayLabel = "1",
                        accessibilityLabel = "Wtorek, 1 września 2026",
                        isSelected = true
                    )
                ),
                calendarLegend = listOf(
                    CalendarLegendUi(label = "Informatyka"),
                    CalendarLegendUi(label = "Zmieniony termin", isChange = true)
                ),
                calendarSelectedDayLabel = "Wtorek, 1 września 2026",
                calendarSelectedDayCountLabel = "0 zajęć"
            ),
            onAddOneOff = { addedOneOff += 1 },
            onShowCancelledChanged = { showCancelled = it }
        )

        composeTestRule.onNodeWithText("Pokaż odwołane").assertIsDisplayed().performClick()
        val addAction = composeTestRule.onNodeWithText("Dodaj termin jednorazowy").assertIsDisplayed()
        val emptyState = composeTestRule.onNodeWithText("Brak zajęć w tym dniu.").assertIsDisplayed()
        assertTrue(addAction.fetchSemanticsNode().boundsInRoot.top < emptyState.fetchSemanticsNode().boundsInRoot.top)
        addAction.performClick()
        composeTestRule.onNodeWithContentDescription("opcje kalendarza").assertDoesNotExist()
        assertEquals(1, addedOneOff)
        assertEquals(true, showCancelled)
    }

    @Test
    fun calendarLegendShowsCancelledEntryAndDayShowsCancelledMarkerAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                view = ScheduleView.Calendar,
                calendarMonthLabel = "wrzesień 2026",
                calendarDays = listOf(
                    CalendarDayUi(
                        id = "2026-09-01",
                        dayLabel = "1",
                        accessibilityLabel = "Wtorek, 1 września 2026",
                        isSelected = true,
                        markers = listOf(
                            CalendarMarkerUi(
                                id = "cancelled-1",
                                contentDescription = "Zajęcia testowe, odwołane",
                                isCancelled = true,
                                colorHex = "#137B71"
                            )
                        )
                    )
                ),
                calendarLegend = listOf(
                    CalendarLegendUi(label = "Informatyka"),
                    CalendarLegendUi(label = "Odwołany termin", isCancelled = true)
                ),
                calendarSelectedDayLabel = "Wtorek, 1 września 2026",
                calendarSelectedDayCountLabel = "0 zajęć"
            )
        )

        composeTestRule.onNodeWithText("Odwołany termin").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calendar-marker-cancelled-1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun calendarOneOffActionWrapsWithoutClippingAtFontScaleTwoAt320Dp() {
        setScheduleContent(
            state = scheduleState().copy(
                view = ScheduleView.Calendar,
                calendarMonthLabel = "wrzesień 2026",
                calendarDays = listOf(
                    CalendarDayUi(
                        id = "2026-09-01",
                        dayLabel = "1",
                        accessibilityLabel = "Wtorek, 1 września 2026",
                        isSelected = true
                    )
                ),
                calendarLegend = listOf(CalendarLegendUi(label = "Informatyka")),
                calendarSelectedDayLabel = "Wtorek, 1 września 2026",
                calendarSelectedDayCountLabel = "0 zajęć"
            ),
            fontScale = 2f,
            height = 1400.dp
        )

        val node = composeTestRule.onNodeWithText(
            "Dodaj termin jednorazowy",
            useUnmergedTree = true
        ).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val layout = results.single()
        assertTrue(layout.lineCount > 1)
        assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
    }

    @Test
    fun calendarMarkersAndOverflowStayVisibleBelowGrowingDayNumberAtFontScaleTwoAt320Dp() {
        val selectedDate = "2026-09-01"
        val markerIds = (1..4).map { "marker-$it-$selectedDate" }
        setScheduleContent(
            width = 320.dp,
            state = scheduleState().copy(
                view = ScheduleView.Calendar,
                calendarMonthLabel = "wrzesień 2026",
                calendarDays = (1..7).map { day ->
                    val date = "2026-09-${day.toString().padStart(2, '0')}"
                    CalendarDayUi(
                        id = date,
                        dayLabel = day.toString(),
                        accessibilityLabel = "Dzień $day",
                        isSelected = date == selectedDate,
                        markers = if (date == selectedDate) {
                            markerIds.map { markerId ->
                                CalendarMarkerUi(
                                    id = markerId,
                                    contentDescription = "Zajęcia testowe",
                                    colorHex = "#137B71"
                                )
                            }
                        } else {
                            emptyList()
                        },
                        hasMoreMarkers = date == selectedDate
                    )
                },
                calendarSelectedDayLabel = "Wtorek, 1 września 2026",
                calendarSelectedDayCountLabel = "1 zajęcie"
            ),
            fontScale = 2f,
            height = 1400.dp
        )

        val cell = composeTestRule.onNodeWithTag("calendar-day-$selectedDate", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val number = composeTestRule.onNodeWithTag("calendar-day-number-$selectedDate", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val neighbourCell = composeTestRule.onNodeWithTag("calendar-day-2026-09-02", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val markers = markerIds.map { markerId ->
            composeTestRule.onNodeWithTag("calendar-marker-$markerId", useUnmergedTree = true)
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
        }
        val overflow = composeTestRule
            .onNodeWithTag("calendar-marker-overflow-$selectedDate", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        assertTrue(
            "cell is at least 48 dp tall",
            cell.height >= 48f * composeTestRule.density.density - 1f
        )
        assertEquals("days of one week have equal height", cell.height, neighbourCell.height, 1f)
        markers.forEach { marker ->
            assertTrue("marker has a nonzero size", marker.width > 0f && marker.height > 0f)
            assertEquals(6f * composeTestRule.density.density, marker.height, 1f)
            assertTrue("marker is inside the day cell", marker.left >= cell.left && marker.right <= cell.right)
            assertTrue("marker is inside the day cell", marker.top >= cell.top && marker.bottom <= cell.bottom)
            assertTrue("marker stays below the enlarged day number", marker.top >= number.bottom)
        }
        assertEquals(8f * composeTestRule.density.density, overflow.width, 1f)
        assertEquals(8f * composeTestRule.density.density, overflow.height, 1f)
        assertTrue("plus is inside the day cell", overflow.left >= cell.left && overflow.right <= cell.right)
        assertTrue("plus is inside the day cell", overflow.top >= cell.top && overflow.bottom <= cell.bottom)
        assertTrue("plus stays below the enlarged day number", overflow.top >= number.bottom)
    }

    @Test
    fun calendarCellsKeepFortyEightDpAndEqualWeekHeightAtFontScaleOneAt320Dp() {
        val selectedDate = "2026-09-01"
        setScheduleContent(
            width = 320.dp,
            state = scheduleState().copy(
                view = ScheduleView.Calendar,
                calendarMonthLabel = "wrzesień 2026",
                calendarDays = (1..7).map { day ->
                    val date = "2026-09-${day.toString().padStart(2, '0')}"
                    CalendarDayUi(
                        id = date,
                        dayLabel = day.toString(),
                        accessibilityLabel = "Dzień $day",
                        isSelected = date == selectedDate,
                        markers = if (date == selectedDate) {
                            listOf(
                                CalendarMarkerUi(
                                    id = "marker-1-$date",
                                    contentDescription = "Zajęcia testowe",
                                    colorHex = "#137B71"
                                )
                            )
                        } else {
                            emptyList()
                        }
                    )
                },
                calendarSelectedDayLabel = "Wtorek, 1 września 2026",
                calendarSelectedDayCountLabel = "1 zajęcie"
            )
        )

        val cell = composeTestRule.onNodeWithTag("calendar-day-$selectedDate", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val neighbourCell = composeTestRule.onNodeWithTag("calendar-day-2026-09-02", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(48f * composeTestRule.density.density, cell.height, 1f)
        assertEquals(cell.height, neighbourCell.height, 1f)
    }

    private fun setScheduleContent(
        width: androidx.compose.ui.unit.Dp = 320.dp,
        darkTheme: Boolean = false,
        state: ScheduleUiState,
        onFilterSelected: (Long?) -> Unit = {},
        onAddOneOff: () -> Unit = {},
        onShowCancelledChanged: (Boolean) -> Unit = {},
        onDaySelected: (String) -> Unit = {},
        onListDayAddOneOff: () -> Unit = {},
        onListDayMarkFree: () -> Unit = {},
        fontScale: Float? = null,
        height: androidx.compose.ui.unit.Dp = 720.dp
    ) {
        composeTestRule.setContent {
            val density = LocalDensity.current
            val testDensity = fontScale?.let { Density(density.density, it) } ?: density
            CompositionLocalProvider(LocalDensity provides testDensity) {
                MAKTheme(darkTheme = darkTheme) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        ScheduleScreen(
                            state = state,
                            onViewChanged = {},
                            onPreviousWeek = {},
                            onNextWeek = {},
                            onDaySelected = onDaySelected,
                            onFilterSelected = onFilterSelected,
                            onPreviousMonth = {},
                            onNextMonth = {},
                            onCalendarDaySelected = {},
                            onShowCancelledChanged = onShowCancelledChanged,
                            onAddOneOff = onAddOneOff,
                            onMarkFree = {},
                            onListDayAddOneOff = onListDayAddOneOff,
                            onListDayMarkFree = onListDayMarkFree,
                            onOpenClass = {},
                            onSaveWeekCorrection = { _, _ -> },
                            onClearWeekCorrection = {},
                            onStartSetup = {},
                        )
                    }
                }
            }
        }
    }

    private fun scheduleState(
        filters: List<ScheduleFilterUi> = listOf(ScheduleFilterUi(null, "Wszystkie", true)),
        items: List<ClassItemUi> = emptyList()
    ) = ScheduleUiState(
        weekRangeLabel = "1 wrz - 7 wrz",
        weekSubtitle = "Bieżący tydzień",
        weekTypeLabel = "Tydzień A",
        weekSourceLabel = "Korekta ręczna",
        weekType = WeekType.A,
        days = (1..7).map { day ->
            ScheduleDayUi(
                id = "2026-09-${day.toString().padStart(2, '0')}",
                shortLabel = "Pn",
                dateLabel = day.toString(),
                accessibilityLabel = "Poniedziałek, $day września 2026",
                isSelected = day == 1
            )
        },
        filters = filters,
        selectedDayLabel = "Poniedziałek",
        selectedDayCountLabel = "${items.size} zajęć",
        items = items
    )
}
