package dev.retza.mak.ui.subject

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubjectTermsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val movedTerm = SubjectTermsItem.Term(
        id = "1:2026-12-16",
        dayLabel = "17",
        weekdayLabel = "czw.",
        timeLabel = "08:00-09:30",
        detailsLabel = "L204",
        status = OccurrenceStatusUi.Moved,
        statusLabel = "Przeniesione, pierwotnie śr., 16 gru",
        isPast = false,
        nearestLabel = "Najbliższy termin",
        description = "czwartek, 17 grudnia 2026, 08:00-09:30"
    )
    private val oneTypeState = SubjectTermsUiState(
        subjectName = "Analiza",
        courseName = "Informatyka",
        courseColor = "#137B71",
        pastFraction = 0f,
        countLabel = "Pozostałe terminy: 1 z 1",
        items = listOf(SubjectTermsItem.Month("Grudzień 2026"), movedTerm)
    )

    @Test
    fun rowOpensItsTermAt320Dp() {
        var opened: String? = null
        setContent(oneTypeState, onOpenTerm = { opened = it })

        composeTestRule.onNodeWithContentDescription(movedTerm.description).performClick()

        composeTestRule.runOnIdle { assertEquals(movedTerm.id, opened) }
    }

    @Test
    fun rowOutsideThePlanIsNotAButton() {
        setContent(oneTypeState.copy(opensDetails = false))

        composeTestRule.onNodeWithContentDescription(movedTerm.description).assertIsDisplayed().assertHasNoClickAction()
    }

    @Test
    fun movedRowShowsItsOriginalDateAt320Dp() {
        setContent(oneTypeState)

        composeTestRule.onNodeWithText("Przeniesione, pierwotnie śr., 16 gru").assertIsDisplayed()
    }

    @Test
    fun typeFieldIsAbsentWithOneTypeAt320Dp() {
        setContent(oneTypeState)

        composeTestRule.onNodeWithText("Pozostałe terminy: 1 z 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Typ").assertDoesNotExist()
    }

    @Test
    fun nearestTermIsNamedAt320Dp() {
        setContent(oneTypeState)

        composeTestRule.onNodeWithText("Najbliższy termin").assertIsDisplayed()
    }

    @Test
    fun longestWeekdayAndTheTimeFitAt320DpWithLargestFont() {
        val sunday = movedTerm.copy(dayLabel = "20", weekdayLabel = "niedz.")
        setContent(oneTypeState.copy(items = listOf(SubjectTermsItem.Month("Grudzień 2026"), sunday)), fontScale = 2f)

        listOf("20", "niedz.", "08:00-09:30").forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            composeTestRule.onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertFalse(text, layout.multiParagraph.didExceedMaxLines)
            assertEquals(text, 1, layout.lineCount)
        }
    }

    @Test
    fun listOpensWithThePinnedMonthAboveTheNearestTermAt320Dp() {
        val past = (1..15).map {
            movedTerm.copy(id = "1:$it", dayLabel = "$it", isPast = true, nearestLabel = null, description = "minione $it")
        }
        val later = (18..31).map {
            movedTerm.copy(id = "1:$it", dayLabel = "$it", nearestLabel = null, description = "kolejne $it")
        }
        val items = listOf(SubjectTermsItem.Month("Grudzień 2026")) + past + movedTerm + later
        setContent(oneTypeState.copy(items = items, firstShownIndex = items.indexOf(movedTerm)))

        val month = composeTestRule.onNodeWithText("Grudzień 2026").assertIsDisplayed().getUnclippedBoundsInRoot()
        val term = composeTestRule.onNodeWithContentDescription(movedTerm.description).getUnclippedBoundsInRoot()

        assertTrue("month $month, term $term", term.top >= month.bottom && term.top - month.bottom < 8.dp)
    }

    private fun setContent(state: SubjectTermsUiState, fontScale: Float = 1f, onOpenTerm: (String) -> Unit = {}) {
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                MAKTheme() {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        SubjectTermsScreen(state = state, onTypeSelected = {}, onOpenTerm = onOpenTerm)
                    }
                }
            }
        }
    }
}
