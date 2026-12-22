package dev.retza.mak.ui.semester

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
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SemesterClassesScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val state = SemesterClassesUiState(
        subjectCount = 2,
        programs = listOf(
            program(1L, "Informatyka", SubjectClassesUi(11L, "Programowanie", listOf("Wykład, pon. 09:00-10:30"))),
            program(2L, "Matematyka", SubjectClassesUi(22L, "Algebra", listOf("Ćwiczenia, śr. 10:00-11:30, tydzień A")))
        )
    )

    private fun program(id: Long, name: String, subject: SubjectClassesUi) =
        ProgramClassesUi(id, name, "#137B71", "1 przedmiot", listOf(subject))

    @Test
    fun subjectOpensItsTermsAt320Dp() {
        var opened = 0L
        setContent(state) { opened = it }

        composeTestRule.onNodeWithText("Algebra").assertIsDisplayed().performClick()

        composeTestRule.runOnIdle { assertEquals(22L, opened) }
    }

    @Test
    fun collapsedProgramHidesOnlyItsOwnSubjects() {
        setContent(state)

        composeTestRule.onNodeWithContentDescription("Informatyka, 1 przedmiot").performClick()

        composeTestRule.onNodeWithText("Programowanie").assertDoesNotExist()
        composeTestRule.onNodeWithText("Algebra").assertIsDisplayed()
    }

    @Test
    fun semesterWithoutClassesSaysSo() {
        setContent(SemesterClassesUiState())

        composeTestRule.onNodeWithText("Ten semestr nie ma jeszcze zajęć.").assertIsDisplayed()
    }

    private fun setContent(state: SemesterClassesUiState, onOpenSubject: (Long) -> Unit = {}) {
        composeTestRule.setContent {
            MAKTheme() {
                Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                    SemesterClassesScreen(state = state, onOpenSubject = onOpenSubject)
                }
            }
        }
    }
}
