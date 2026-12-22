package dev.retza.mak.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClassBatchScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val algebra = ClassBatchRowUi(
        id = 1L,
        termLabel = "Poniedziałek, 08:00-09:30",
        name = "Algebra",
        detailsLabel = "Wykład, C12",
        programLabel = "Informatyka, Tydzień A"
    )

    @Test
    fun addingCallsBack() {
        var added = 0
        showScreen({ ClassBatchUiState() }, onAdd = { added++ })

        composeTestRule.onNodeWithText("Dodaj do listy").performScrollTo().performClick()

        assertEquals(1, added)
    }

    @Test
    fun rowShowsItsFactsAndOpensForEditing() {
        var edited: Long? = null
        showScreen({ ClassBatchUiState(rows = listOf(algebra)) }, onEditRow = { edited = it })

        composeTestRule.onNodeWithText("Do zapisania (1)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Poniedziałek, 08:00-09:30").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Wykład, C12").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Informatyka, Tydzień A").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Algebra").performScrollTo().performClick()
        assertEquals(1L, edited)
    }

    @Test
    fun removingAsksFirst() {
        var state by mutableStateOf(ClassBatchUiState(rows = listOf(algebra)))
        var removed = 0
        showScreen({ state }, onRemoveRow = { state = state.copy(rowToRemove = algebra) }, onConfirmRemoval = { removed++ })

        composeTestRule.onNodeWithContentDescription("Usuń z listy: Algebra").performScrollTo().performClick()

        composeTestRule.onNodeWithText("Usunąć z listy?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Algebra, Poniedziałek, 08:00-09:30").assertIsDisplayed()
        assertEquals(0, removed)
        composeTestRule.onNodeWithText("Usuń").performClick()
        assertEquals(1, removed)
    }

    @Test
    fun saveButtonUsesTheRightPlural() {
        var state by mutableStateOf(ClassBatchUiState())
        showScreen({ state })

        listOf(1 to "Zapisz 1 zajęcie", 3 to "Zapisz 3 zajęcia", 5 to "Zapisz 5 zajęć").forEach { (count, label) ->
            state = ClassBatchUiState(rows = List(count) { algebra.copy(id = it.toLong()) })
            composeTestRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun editReplacesActionsAndBlocksSaving() {
        showScreen({ ClassBatchUiState(rows = listOf(algebra.copy(isEdited = true))) })

        composeTestRule.onNodeWithText("Zapisz zmiany").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Anuluj edycję").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Edytowane teraz").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Zapisz 1 zajęcie").assertIsNotEnabled()
    }

    @Test
    fun examShowsTheDateAndKeepsTheSharedRecurrence() {
        showScreen({ ClassBatchUiState(form = ClassBatchForm(type = "Egzamin")) })

        composeTestRule.onNodeWithText("Egzamin będzie zajęciami jednorazowymi.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Co tydzień").assertIsDisplayed()
        composeTestRule.onNodeWithText("Data zajęć").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Dzień tygodnia").assertDoesNotExist()
    }

    private fun showScreen(
        state: () -> ClassBatchUiState,
        onAdd: () -> Unit = {},
        onEditRow: (Long) -> Unit = {},
        onRemoveRow: (Long) -> Unit = {},
        onConfirmRemoval: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            MAKTheme() {
                Box(modifier = Modifier.width(320.dp).height(700.dp)) {
                    ClassBatchScreen(
                        state = state(),
                        onFormChanged = {},
                        onAdd = onAdd,
                        onCancelEdit = {},
                        onEditRow = onEditRow,
                        onRemoveRow = onRemoveRow,
                        onConfirmRemoval = onConfirmRemoval,
                        onDismissRemoval = {},
                        onSave = {},
                        onConfirmSaveWithoutForm = {},
                        onDismissSaveWithoutForm = {},
                        onCancel = {},
                        onConfirmDiscard = {},
                        onDismissDiscard = {}
                    )
                }
            }
        }
    }
}
