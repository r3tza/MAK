package dev.retza.mak.ui.occurrence

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso
import dev.retza.mak.ui.components.FieldErrorUi
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OccurrenceDetailsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun detailsOfferAllEditScopesAndOpenTheSingleEditDialogAt320Dp() {
        var showScope by mutableStateOf(false)
        var chosenScope: String? = null
        var state by mutableStateOf(
            OccurrenceDetailsUiState(
                subjectName = "Bardzo długa nazwa zajęć do sprawdzenia układu",
                courseName = "Informatyka",
                typeLabel = "Wykład",
                dateLabel = "Poniedziałek, 21 września",
                currentDate = "2026-09-21",
                startTime = "09:00",
                endTime = "10:30",
                room = "L204",
                baseDate = "2026-09-21",
                baseStartTime = "09:00",
                baseEndTime = "10:30",
                baseRoom = "L204",
                targetDateDraft = "2026-09-21",
                startTimeDraft = "09:00",
                endTimeDraft = "10:30",
                roomDraft = "L204",
                sharedNote = "Notatka wspólna",
                occurrenceNoteDraft = "Notatka tylko dla tego terminu",
                canChangeOccurrence = true,
                canRestoreOccurrence = false,
                canSaveOccurrenceEdit = true
            )
        )

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(900.dp)
                ) {
                    OccurrenceDetailsScreen(
                        state = state,
                        onDeleteBaseClass = {},
                        onDismissDeleteConfirmation = {},
                        onOpenOccurrenceEdit = { showScope = true },
                        onDismissOccurrenceEdit = { state = state.copy(showEditDialog = false) },
                        onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                        onSaveOccurrenceChange = {},
                        onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                        onOccurrenceNoteDraftChanged = {},
                        onSharedNoteDraftChanged = {},
                        onTargetDateDraftChanged = {},
                        onStartTimeDraftChanged = {},
                        onEndTimeDraftChanged = {},
                        onRoomDraftChanged = {},
                        onSaveSharedNote = {},
                        onSaveOccurrenceNote = {},
                        showEditScope = showScope,
                        onDismissEditScope = { showScope = false },
                        onEditSingleOccurrence = {
                            showScope = false
                            state = state.copy(showEditDialog = true)
                        },
                        onEditFromSelectedDate = {
                            showScope = false
                            chosenScope = "future"
                        },
                        onEditSeries = {
                            showScope = false
                            chosenScope = "series"
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Bardzo długa nazwa zajęć do sprawdzenia układu").assertIsDisplayed()
        composeTestRule.onNodeWithText("Notatki").assertIsDisplayed()
        composeTestRule.onNodeWithText("Notatka wspólna").assertIsDisplayed()
        composeTestRule.onNodeWithText("Notatka tylko dla tego terminu").assertIsDisplayed()
        composeTestRule.onNodeWithText("Zmień termin").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Zaplanowane").assertCountEquals(0)
        composeTestRule.onNodeWithText("Zamknij").assertDoesNotExist()
        composeTestRule.onAllNodesWithText("TERMIN").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Pokaż notatkę").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Pokaż zmiana terminu").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Zapisz zmianę").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Przenieś termin").assertCountEquals(0)

        composeTestRule.onNodeWithText("Zmień termin").performClick()
        composeTestRule.onNodeWithText("Zakres edycji").assertIsDisplayed()
        composeTestRule.onNodeWithText("Od wybranej daty").performClick()
        composeTestRule.runOnIdle { assertEquals("future", chosenScope) }
        composeTestRule.onNodeWithText("Zmień termin").performClick()
        composeTestRule.onNodeWithText("Cała seria").performClick()
        composeTestRule.runOnIdle { assertEquals("series", chosenScope) }
        composeTestRule.onNodeWithText("Zmień termin").performClick()
        composeTestRule.onNodeWithText("Tylko ten termin").performClick()
        composeTestRule.onNodeWithText("Edytuj ten termin").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Zmiany dotyczą tylko tego terminu. Pozostałe wystąpienia zajęć pozostaną bez zmian.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Od").assertIsDisplayed()
        composeTestRule.onNodeWithText("Do").assertIsDisplayed()
        composeTestRule.onNodeWithText("Anuluj").assertIsDisplayed()
        composeTestRule.onNodeWithText("Zapisz").assertIsDisplayed()
    }

    @Test
    fun oneOffAndCollisionDetailsShowOnlyMeaningfulStatusAndPartner() {
        composeTestRule.setContent {
            MAKTheme() {
                OccurrenceDetailsScreen(
                    state = OccurrenceDetailsUiState(
                        subjectName = "Laboratorium",
                        dateLabel = "Poniedziałek, 21 września",
                        currentDate = "2026-09-21",
                        startTime = "09:00",
                        endTime = "10:00",
                        status = OccurrenceStatusUi.OneOff,
                        conflictLabel = "Kolizja 09:30-10:00",
                        conflictWith = "Matematyka"
                    ),
                    onDeleteBaseClass = {}, onDismissDeleteConfirmation = {},
                    onOpenOccurrenceEdit = {}, onDismissOccurrenceEdit = {},
                    onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                    onSaveOccurrenceChange = {}, onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                    onOccurrenceNoteDraftChanged = {}, onSharedNoteDraftChanged = {},
                    onTargetDateDraftChanged = {}, onStartTimeDraftChanged = {},
                    onEndTimeDraftChanged = {}, onRoomDraftChanged = {},
                    onSaveSharedNote = {}, onSaveOccurrenceNote = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Jednorazowe").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kolizja 09:30-10:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("Z: Matematyka").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Zaplanowane").assertCountEquals(0)
    }

    @Test
    fun notesFieldsSaveIndependentlyAt320Dp() {
        var sharedSaves = 0
        var occurrenceSaves = 0

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(900.dp)
                ) {
                    OccurrenceDetailsScreen(
                        state = OccurrenceDetailsUiState(
                            dateLabel = "Poniedziałek, 21 września",
                            currentDate = "2026-09-21",
                            startTime = "09:00",
                            endTime = "10:30",
                            sharedNote = "Wspólna",
                            sharedNoteDraft = "Wspólna zmieniona",
                            occurrenceNote = "Daty",
                            occurrenceNoteDraft = "Daty zmienione"
                        ),
                        onDeleteBaseClass = {},
                        onDismissDeleteConfirmation = {},
                        onOpenOccurrenceEdit = {},
                        onDismissOccurrenceEdit = {},
                        onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                        onSaveOccurrenceChange = {},
                        onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                        onOccurrenceNoteDraftChanged = {},
                        onSharedNoteDraftChanged = {},
                        onTargetDateDraftChanged = {},
                        onStartTimeDraftChanged = {},
                        onEndTimeDraftChanged = {},
                        onRoomDraftChanged = {},
                        onSaveSharedNote = { sharedSaves += 1 },
                        onSaveOccurrenceNote = { occurrenceSaves += 1 },
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Notatka do zajęć").assertIsDisplayed()
        composeTestRule.onNodeWithText("Notatka do terminu").assertIsDisplayed()
        composeTestRule.onNodeWithText("Zapisz notatkę do zajęć").assertIsDisplayed().performClick()
        assertEquals(1, sharedSaves)
        assertEquals(0, occurrenceSaves)
        composeTestRule.onNodeWithText("Zapisz notatkę do terminu").assertIsDisplayed().performClick()
        assertEquals(1, occurrenceSaves)
    }

    @Test
    fun restoreCaseShowsAndRunsRestoreActionAt320Dp() {
        var restoreClicks = 0
        var requestClicks = 0

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(900.dp)
                ) {
                    OccurrenceDetailsScreen(
                        state = OccurrenceDetailsUiState(
                            subjectName = "Matematyka",
                            courseName = "Informatyka",
                            typeLabel = "Ćwiczenia",
                            dateLabel = "Wtorek, 22 września",
                            currentDate = "2026-09-22",
                            startTime = "11:00",
                            endTime = "12:30",
                            baseDate = "2026-09-22",
                            baseStartTime = "11:00",
                            baseEndTime = "12:30",
                            canChangeOccurrence = false,
                            canRestoreOccurrence = true
                        ),
                        onDeleteBaseClass = {},
                        onDismissDeleteConfirmation = {},
                        onOpenOccurrenceEdit = {},
                        onDismissOccurrenceEdit = {},
                        onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                        onSaveOccurrenceChange = {},
                        onRestoreOccurrence = { restoreClicks += 1 },
                        onRequestRestore = { requestClicks += 1 }, onDismissRestore = {},
                        onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                        onOccurrenceNoteDraftChanged = {},
                        onSharedNoteDraftChanged = {},
                        onTargetDateDraftChanged = {},
                        onStartTimeDraftChanged = {},
                        onEndTimeDraftChanged = {},
                        onRoomDraftChanged = {},
                        onSaveSharedNote = {},
                        onSaveOccurrenceNote = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Przywróć termin").assertIsDisplayed().performClick()
        assertEquals(1, requestClicks)
        assertEquals(0, restoreClicks)
        composeTestRule.onNodeWithText("Zamknij").assertDoesNotExist()
        composeTestRule.onAllNodesWithText("Zmień termin").assertCountEquals(0)
    }

    @Test
    fun restoreConfirmationShowsPlanTargetAndConfirmsAt320Dp() {
        var restoreClicks = 0

        composeTestRule.setContent {
            MAKTheme() {
                OccurrenceDetailsScreen(
                    state = OccurrenceDetailsUiState(
                        subjectName = "Analiza danych",
                        canChangeOccurrence = false,
                        canRestoreOccurrence = true,
                        showRestoreConfirmation = true,
                        restoreTargetLabel = "poniedziałek, 21 września 2026, 11:00 - 12:30"
                    ),
                    onDeleteBaseClass = {}, onDismissDeleteConfirmation = {},
                    onOpenOccurrenceEdit = {}, onDismissOccurrenceEdit = {},
                    onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                    onSaveOccurrenceChange = {}, onRestoreOccurrence = { restoreClicks += 1 },
                    onRequestRestore = {}, onDismissRestore = {},
                    onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                    onOccurrenceNoteDraftChanged = {}, onSharedNoteDraftChanged = {},
                    onTargetDateDraftChanged = {}, onStartTimeDraftChanged = {},
                    onEndTimeDraftChanged = {}, onRoomDraftChanged = {},
                    onSaveSharedNote = {}, onSaveOccurrenceNote = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Przywrócić termin?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Termin wróci do planu: poniedziałek, 21 września 2026, 11:00 - 12:30.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Przywróć").assertIsDisplayed().performClick()
        assertEquals(1, restoreClicks)
    }

    @Test
    fun cancelChangedConfirmationConfirmsAt320Dp() {
        var confirmClicks = 0

        composeTestRule.setContent {
            MAKTheme() {
                OccurrenceDetailsScreen(
                    state = OccurrenceDetailsUiState(
                        subjectName = "Analiza danych",
                        canRestoreOccurrence = true,
                        showCancelChangedConfirmation = true
                    ),
                    onDeleteBaseClass = {}, onDismissDeleteConfirmation = {},
                    onOpenOccurrenceEdit = {}, onDismissOccurrenceEdit = {},
                    onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                    onSaveOccurrenceChange = {}, onRestoreOccurrence = {},
                    onRequestRestore = {}, onDismissRestore = {},
                    onConfirmCancelChanged = { confirmClicks += 1 }, onDismissCancelChanged = {},
                    onOccurrenceNoteDraftChanged = {}, onSharedNoteDraftChanged = {},
                    onTargetDateDraftChanged = {}, onStartTimeDraftChanged = {},
                    onEndTimeDraftChanged = {}, onRoomDraftChanged = {},
                    onSaveSharedNote = {}, onSaveOccurrenceNote = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Odwołać zmieniony termin?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Odwołaj").assertIsDisplayed().performClick()
        assertEquals(1, confirmClicks)
    }

    @Test
    fun discardEditDialogShowsTextAndReportsBothChoices() {
        var confirmed = 0
        var kept = 0
        composeTestRule.setContent {
            MAKTheme() {
                OccurrenceDetailsScreen(
                    state = OccurrenceDetailsUiState(
                        subjectName = "Matematyka",
                        currentDate = "2026-09-21",
                        startTime = "09:00",
                        endTime = "10:30",
                        showDiscardEditConfirmation = true
                    ),
                    onDeleteBaseClass = {}, onDismissDeleteConfirmation = {},
                    onOpenOccurrenceEdit = {}, onDismissOccurrenceEdit = {},
                    onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = { confirmed++ }, onKeepEditing = { kept++ },
                    onSaveOccurrenceChange = {},
                    onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                    onOccurrenceNoteDraftChanged = {},
                    onSharedNoteDraftChanged = {},
                    onTargetDateDraftChanged = {},
                    onStartTimeDraftChanged = {},
                    onEndTimeDraftChanged = {},
                    onRoomDraftChanged = {},
                    onSaveSharedNote = {},
                    onSaveOccurrenceNote = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Odrzucić zmiany?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Wpisane dane nie zostaną zapisane.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Odrzuć").performClick()
        assertEquals(1, confirmed)
        composeTestRule.onNodeWithText("Anuluj").performClick()
        assertEquals(1, kept)
    }

    @Test
    fun editDialogIgnoresDismissWhileSavingAt320Dp() {
        var dismissCalls = 0

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(900.dp)
                ) {
                    OccurrenceDetailsScreen(
                        state = OccurrenceDetailsUiState(
                            subjectName = "Matematyka",
                            dateLabel = "Poniedziałek, 21 września",
                            currentDate = "2026-09-21",
                            startTime = "09:00",
                            endTime = "10:30",
                            targetDateDraft = "2026-09-21",
                            startTimeDraft = "09:00",
                            endTimeDraft = "10:30",
                            roomDraft = "L204",
                            baseDate = "2026-09-21",
                            baseStartTime = "09:00",
                            baseEndTime = "10:30",
                            baseRoom = "L204",
                            showEditDialog = true,
                            isSaving = true,
                            canSaveOccurrenceEdit = true
                        ),
                        onDeleteBaseClass = {},
                        onDismissDeleteConfirmation = {},
                        onOpenOccurrenceEdit = {},
                        onDismissOccurrenceEdit = { dismissCalls += 1 },
                        onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                        onSaveOccurrenceChange = {},
                        onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                        onOccurrenceNoteDraftChanged = {},
                        onSharedNoteDraftChanged = {},
                        onTargetDateDraftChanged = {},
                        onStartTimeDraftChanged = {},
                        onEndTimeDraftChanged = {},
                        onRoomDraftChanged = {},
                        onSaveSharedNote = {},
                        onSaveOccurrenceNote = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Edytuj ten termin").assertIsDisplayed()
        composeTestRule.onNodeWithText("Anuluj").assertIsNotEnabled()
        Espresso.pressBack()
        composeTestRule.onNodeWithText("Edytuj ten termin").assertIsDisplayed()
        assertEquals(0, dismissCalls)
    }

    @Test
    fun editDialogShowsFieldValidationErrorAt320Dp() {
        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(900.dp)
                ) {
                    OccurrenceDetailsScreen(
                        state = OccurrenceDetailsUiState(
                            dateLabel = "Poniedziałek, 21 września",
                            currentDate = "2026-09-21",
                            startTime = "09:00",
                            endTime = "10:30",
                            targetDateDraft = "2026-09-21",
                            startTimeDraft = "11:00",
                            endTimeDraft = "10:30",
                            baseDate = "2026-09-21",
                            baseStartTime = "09:00",
                            baseEndTime = "10:30",
                            showEditDialog = true,
                            draftErrors = mapOf(
                                OccurrenceEditField.EndTime to FieldErrorUi(
                                    "Koniec musi być późniejszy niż początek tego samego dnia."
                                )
                            )
                        ),
                        onDeleteBaseClass = {},
                        onDismissDeleteConfirmation = {},
                        onOpenOccurrenceEdit = {},
                        onDismissOccurrenceEdit = {},
                        onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                        onSaveOccurrenceChange = {},
                        onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                        onOccurrenceNoteDraftChanged = {},
                        onSharedNoteDraftChanged = {},
                        onTargetDateDraftChanged = {},
                        onStartTimeDraftChanged = {},
                        onEndTimeDraftChanged = {},
                        onRoomDraftChanged = {},
                        onSaveSharedNote = {},
                        onSaveOccurrenceNote = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Edytuj ten termin").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Koniec musi być późniejszy niż początek tego samego dnia.")
            .assertIsDisplayed()
    }

    @Test
    fun deleteDialogBlocksActionsWhileDeletingAt320Dp() {
        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(900.dp)
                ) {
                    OccurrenceDetailsScreen(
                        state = OccurrenceDetailsUiState(
                            subjectName = "Matematyka",
                            dateLabel = "Poniedziałek, 21 września",
                            currentDate = "2026-09-21",
                            startTime = "09:00",
                            endTime = "10:30",
                            showDeleteConfirmation = true,
                            isDeletingClass = true
                        ),
                        onDeleteBaseClass = {},
                        onDismissDeleteConfirmation = {},
                        onOpenOccurrenceEdit = {},
                        onDismissOccurrenceEdit = {},
                        onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                        onSaveOccurrenceChange = {},
                        onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                        onOccurrenceNoteDraftChanged = {},
                        onSharedNoteDraftChanged = {},
                        onTargetDateDraftChanged = {},
                        onStartTimeDraftChanged = {},
                        onEndTimeDraftChanged = {},
                        onRoomDraftChanged = {},
                        onSaveSharedNote = {},
                        onSaveOccurrenceNote = {},
                    )
                }
            }
        }

        // "Usuń zajęcia" is both the dialog title and the confirm button, so match the button by its role.
        composeTestRule
            .onNode(hasText("Usuń zajęcia") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsNotEnabled()
    }

    @Test
    fun allTermsButtonCallsItsCallback() {
        var opened = 0
        composeTestRule.setContent {
            MAKTheme() {
                OccurrenceDetailsScreen(
                    state = OccurrenceDetailsUiState(subjectName = "Matematyka", currentDate = "2026-09-21"),
                    onDeleteBaseClass = {}, onDismissDeleteConfirmation = {},
                    onOpenOccurrenceEdit = {}, onDismissOccurrenceEdit = {},
                    onRequestDismissOccurrenceEdit = {}, onConfirmDiscardEdit = {}, onKeepEditing = {},
                    onSaveOccurrenceChange = {}, onRestoreOccurrence = {}, onRequestRestore = {}, onDismissRestore = {}, onConfirmCancelChanged = {}, onDismissCancelChanged = {},
                    onOccurrenceNoteDraftChanged = {}, onSharedNoteDraftChanged = {},
                    onTargetDateDraftChanged = {}, onStartTimeDraftChanged = {},
                    onEndTimeDraftChanged = {}, onRoomDraftChanged = {},
                    onSaveSharedNote = {}, onSaveOccurrenceNote = {},
                    onOpenSubjectTerms = { opened++ }
                )
            }
        }

        composeTestRule.onNodeWithText("Wszystkie terminy").performScrollTo().performClick()
        composeTestRule.runOnIdle { assertEquals(1, opened) }
    }
}
