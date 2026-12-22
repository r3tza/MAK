package dev.retza.mak.ui.subject

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubjectTermsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val movedTerm = SubjectTermsItem.Term(
        id = "1:2026-12-16",
        dateLabel = "czw., 17 gru",
        timeLabel = "08:00-09:30",
        detailsLabel = "L204",
        status = OccurrenceStatusUi.Moved,
        statusLabel = "Przeniesione, pierwotnie śr., 16 gru",
        isPast = false,
        description = "czwartek, 17 grudnia 2026, 08:00-09:30"
    )
    private val oneTypeState = SubjectTermsUiState(
        subjectName = "Analiza",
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

    private fun setContent(state: SubjectTermsUiState, onOpenTerm: (String) -> Unit = {}) {
        composeTestRule.setContent {
            MAKTheme() {
                Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                    SubjectTermsScreen(state = state, onTypeSelected = {}, onOpenTerm = onOpenTerm)
                }
            }
        }
    }
}
