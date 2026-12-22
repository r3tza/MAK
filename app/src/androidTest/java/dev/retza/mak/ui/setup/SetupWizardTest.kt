package dev.retza.mak.ui.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.retza.mak.domain.WeekType
import dev.retza.mak.ui.theme.MAKTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupWizardTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun emptyWizardShowsSemesterStepAndAcceptsBasicActionsAt320Dp() {
        var nextClicks = 0
        var selectedWeek = WeekType.A

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(700.dp)
                ) {
                    SetupWizard(
                        state = SetupWizardUiState(),
                        onSemesterNameChanged = {},
                        onStartDateChanged = {},
                        onEndDateChanged = {},
                        onFirstWeekChanged = { selectedWeek = it },
                        onCourseNameChanged = {},
                        onCourseColorChanged = {},
                        onProgramModeChanged = {},
                        onProgramSelected = {},
                        onNext = { nextClicks += 1 },
                        onBack = {},
                        onAddClass = {},
                        onActivateAndAddClass = {},
                        onFinish = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Nazwa semestru").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pierwszy tydzień").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tydzień A").performClick()
        composeTestRule.onNodeWithText("Tydzień B").performClick()
        // The step title repeats the button label, so target the clickable node.
        composeTestRule.onNode(hasText("Utwórz semestr") and hasClickAction()).performClick()

        assertEquals(WeekType.B, selectedWeek)
        assertEquals(1, nextClicks)
    }

    @Test
    fun classesStepListsProgramsAndOffersAnotherProgramAt320Dp() {
        var anotherClicks = 0
        showWizard(
            SetupWizardUiState(step = SetupStep.Classes, semesterPrograms = listOf(program(1, "Informatyka"), program(2, "Fizyka"))),
            onAddAnotherProgram = { anotherClicks += 1 }
        )

        composeTestRule.onNodeWithText("Krok 3 z 3. Semestr i kierunki są gotowe.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kierunki w semestrze").assertIsDisplayed()
        composeTestRule.onNodeWithText("Informatyka, Fizyka").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dodaj kolejny kierunek").assertIsDisplayed().performClick()
        assertEquals(1, anotherClicks)
    }

    @Test
    fun activeSemesterOffersAddingSeveralClassesAt320Dp() {
        var clicks = 0
        showWizard(
            SetupWizardUiState(step = SetupStep.Classes, semesterPrograms = listOf(program(1, "Informatyka"))),
            onAddSeveralClasses = { clicks += 1 }
        )

        composeTestRule.onNodeWithText("Dodaj kilka zajęć").assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun anotherProgramStepOffersWeekChoiceAt320Dp() {
        var mode: SetupCalendarMode? = null
        showWizard(
            SetupWizardUiState(
                step = SetupStep.Course,
                semesterName = "Zimowy",
                isAddingAnotherProgram = true,
                semesterPrograms = listOf(program(1, "Informatyka"))
            ),
            onCalendarModeChanged = { mode = it }
        )

        composeTestRule.onNodeWithText("Dodaj kolejny kierunek").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tygodnie A/B").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Wspólne z pierwszym kierunkiem").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Osobne dla tego kierunku").performScrollTo().performClick()
        assertEquals(SetupCalendarMode.Separate, mode)
    }

    private val courseStepWithPreviousSemester = SetupWizardUiState(
        step = SetupStep.Course,
        previousSemester = PreviousSemesterUi(
            id = 1,
            name = "Zimowy",
            programs = listOf(
                PreviousSemesterProgramUi(program(1, "Informatyka"), hasSeparateCalendar = false),
                PreviousSemesterProgramUi(program(2, "Fizyka"), hasSeparateCalendar = true)
            )
        )
    )

    @Test
    fun courseStepOpensPreviousProgramsAt320Dp() {
        var opens = 0
        showWizard(courseStepWithPreviousSemester, onOpenPreviousPrograms = { opens += 1 })

        composeTestRule.onNodeWithText("Użyj kierunków z poprzedniego semestru").assertIsDisplayed().performClick()
        assertEquals(1, opens)
    }

    @Test
    fun previousProgramsDialogShowsCheckedRowsAndCountAt320Dp() {
        val toggled = mutableListOf<Long>()
        var adds = 0
        showWizard(
            courseStepWithPreviousSemester.copy(checkedPreviousProgramIds = setOf(1, 2)),
            onTogglePreviousProgram = { toggled += it },
            onAddPreviousPrograms = { adds += 1 }
        )

        composeTestRule.onNodeWithText("Kierunki z semestru „Zimowy”").assertIsDisplayed()
        composeTestRule.onNode(isToggleable() and hasText("Informatyka")).assertIsOn()
        composeTestRule.onNode(isToggleable() and hasText("Fizyka") and hasText("Osobne tygodnie A/B"))
            .assertIsOn()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithText("Dodaj 2").performScrollTo().performClick()
        assertEquals(listOf(2L), toggled)
        assertEquals(1, adds)
    }

    @Test
    fun previousProgramsDialogBlocksAddingWithNothingCheckedAt320Dp() {
        showWizard(courseStepWithPreviousSemester.copy(checkedPreviousProgramIds = emptySet()))

        composeTestRule.onNode(isToggleable() and hasText("Informatyka")).assertIsOff()
        composeTestRule.onNode(hasText("Dodaj") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun exitActionIsTextButtonAtStartAt320Dp() {
        var backClicks = 0
        showWizard(SetupWizardUiState(step = SetupStep.Classes), onBack = { backClicks += 1 })

        assertTextActionAtStart(exitAction = "Wstecz", primaryAction = "Dodaj zajęcia")
        composeTestRule.onNode(hasText("Wstecz") and hasClickAction()).performScrollTo().performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun semesterStepOffersReturnToSettingsAsTextButtonAt320Dp() {
        var returns = 0
        showWizard(
            SetupWizardUiState(),
            onReturnToSettings = { returns += 1 },
            showReturnToSettings = true
        )

        assertTextActionAtStart(exitAction = "Wróć do ustawień", primaryAction = "Utwórz semestr")
        composeTestRule.onNode(hasText("Wróć do ustawień") and hasClickAction()).performScrollTo().performClick()
        assertEquals(1, returns)
    }

    @Test
    fun backGestureGoesToPreviousStepFromClassesStep() {
        var backCalls = 0
        showWizard(SetupWizardUiState(step = SetupStep.Classes), onBack = { backCalls += 1 })

        Espresso.pressBack()
        assertEquals(1, backCalls)
    }

    @Test
    fun backGestureClosesAnotherProgramForm() {
        var backCalls = 0
        showWizard(
            SetupWizardUiState(step = SetupStep.Course, isAddingAnotherProgram = true),
            onBack = { backCalls += 1 }
        )

        Espresso.pressBack()
        assertEquals(1, backCalls)
    }

    @Test
    fun backGestureReturnsToSettingsFromSemesterStep() {
        var backCalls = 0
        var returns = 0
        showWizard(
            SetupWizardUiState(),
            onBack = { backCalls += 1 },
            onReturnToSettings = { returns += 1 },
            showReturnToSettings = true
        )

        Espresso.pressBack()
        assertEquals(1, returns)
        assertEquals(0, backCalls)
    }

    @Test
    fun backGestureIsIgnoredWhileSaving() {
        var backCalls = 0
        showWizard(SetupWizardUiState(step = SetupStep.Course, isSaving = true), onBack = { backCalls += 1 })

        Espresso.pressBack()
        composeTestRule.onNodeWithText("Krok 2 z 3. Kierunek oddziela zajęcia w planie.").assertIsDisplayed()
        assertEquals(0, backCalls)
    }

    // A text button keeps its content width, so it is narrower than the full-width primary action.
    private fun assertTextActionAtStart(exitAction: String, primaryAction: String) {
        val exit = composeTestRule.onNode(hasText(exitAction) and hasClickAction())
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        val primary = composeTestRule.onNode(hasText(primaryAction) and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue(exit.left >= primary.left && exit.left - primary.left <= 4.dp)
        assertTrue(exit.width < primary.width)
    }

    private fun showWizard(
        state: SetupWizardUiState,
        onAddAnotherProgram: () -> Unit = {},
        onCalendarModeChanged: (SetupCalendarMode) -> Unit = {},
        onBack: () -> Unit = {},
        onReturnToSettings: () -> Unit = {},
        showReturnToSettings: Boolean = false,
        onOpenPreviousPrograms: () -> Unit = {},
        onTogglePreviousProgram: (Long) -> Unit = {},
        onAddPreviousPrograms: () -> Unit = {},
        onAddSeveralClasses: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            MAKTheme() {
                Box(modifier = Modifier.width(320.dp).height(700.dp)) {
                    SetupWizard(
                        state = state,
                        onSemesterNameChanged = {},
                        onStartDateChanged = {},
                        onEndDateChanged = {},
                        onFirstWeekChanged = {},
                        onCourseNameChanged = {},
                        onCourseColorChanged = {},
                        onProgramModeChanged = {},
                        onProgramSelected = {},
                        onNext = {},
                        onBack = onBack,
                        onAddClass = {},
                        onActivateAndAddClass = {},
                        onFinish = {},
                        onReturnToSettings = onReturnToSettings,
                        showReturnToSettings = showReturnToSettings,
                        onAddAnotherProgram = onAddAnotherProgram,
                        onCalendarModeChanged = onCalendarModeChanged,
                        onOpenPreviousPrograms = onOpenPreviousPrograms,
                        onTogglePreviousProgram = onTogglePreviousProgram,
                        onAddPreviousPrograms = onAddPreviousPrograms,
                        onAddSeveralClasses = onAddSeveralClasses
                    )
                }
            }
        }
    }

    @Test
    fun classesStepForInactiveSemesterOffersActivationAt320Dp() {
        var activations = 0
        var addClicks = 0

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(700.dp)
                ) {
                    SetupWizard(
                        state = SetupWizardUiState(step = SetupStep.Classes, isSemesterActive = false),
                        onSemesterNameChanged = {},
                        onStartDateChanged = {},
                        onEndDateChanged = {},
                        onFirstWeekChanged = {},
                        onCourseNameChanged = {},
                        onCourseColorChanged = {},
                        onProgramModeChanged = {},
                        onProgramSelected = {},
                        onNext = {},
                        onBack = {},
                        onAddClass = { addClicks += 1 },
                        onActivateAndAddClass = { activations += 1 },
                        onFinish = {},
                    )
                }
            }
        }

        composeTestRule
            .onNodeWithText("Zacznie obowiązywać, gdy wybierzesz go jako aktywny w ustawieniach.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Zakończ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ustaw jako aktywny i dodaj zajęcia").performClick()

        assertEquals(1, activations)
        assertEquals(0, addClicks)
    }

    @Test
    fun courseStepOffersExistingProgramAndHidesColorAt320Dp() {
        var state by mutableStateOf(
            SetupWizardUiState(
                step = SetupStep.Course,
                programOptions = listOf(SetupProgramOptionUi(1L, "Informatyka", "#137B71"))
            )
        )
        var selectedProgram: Long? = null

        composeTestRule.setContent {
            MAKTheme() {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(700.dp)
                ) {
                    SetupWizard(
                        state = state,
                        onSemesterNameChanged = {},
                        onStartDateChanged = {},
                        onEndDateChanged = {},
                        onFirstWeekChanged = {},
                        onCourseNameChanged = {},
                        onCourseColorChanged = {},
                        onProgramModeChanged = { mode -> state = state.copy(programMode = mode) },
                        onProgramSelected = { selectedProgram = it },
                        onNext = {},
                        onBack = {},
                        onAddClass = {},
                        onActivateAndAddClass = {},
                        onFinish = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Kolor kierunku").assertIsDisplayed()
        composeTestRule.onNodeWithText("Wybierz istniejący").performClick()
        composeTestRule.onNodeWithText("Kolor kierunku").assertDoesNotExist()
        composeTestRule.onNodeWithText("Nazwa kierunku").assertDoesNotExist()
        composeTestRule.onNodeWithText("Istniejący kierunek").performClick()
        composeTestRule.onNodeWithText("Informatyka").performClick()
        assertEquals(1L, selectedProgram)
    }
}

private fun program(id: Long, name: String) = SetupProgramOptionUi(id, name, "#137B71")
