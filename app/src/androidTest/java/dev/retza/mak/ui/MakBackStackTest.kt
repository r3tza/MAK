package dev.retza.mak.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.retza.mak.ui.edit.ClassEditEffect
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The back stack rules of `FEATURES.md`, with the route patterns and navigation functions of the app. */
@RunWith(AndroidJUnit4::class)
class MakBackStackTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var navController: NavHostController
    private var termExists by mutableStateOf(true)

    private fun setContent() {
        composeTestRule.setContent {
            navController = rememberNavController()
            NavHost(navController = navController, startDestination = MakRoutes.Today) {
                composable(MakRoutes.Today) { Text("today") }
                composable(MakRoutes.Schedule) { Text("schedule") }
                composable(MakRoutes.SetupRoute) { Text("setup") }
                composable(MakRoutes.Settings) { Text("settings") }
                composable(MakRoutes.Edit) { Text("edit") }
                composable(MakRoutes.SubjectTerms) { Text("terms") }
                composable(MakRoutes.Occurrence) { entry ->
                    // Only the term of class 1 can vanish.
                    val exists = termExists || entry.arguments?.getString("classId") != "1"
                    if (closesVanishedDetails(navController, entry, isShown = exists, isMissing = !exists)) {
                        return@composable
                    }
                    Text(if (exists) "details" else "not found")
                }
            }
        }
    }

    private fun act(action: () -> Unit) {
        composeTestRule.runOnUiThread(action)
        composeTestRule.waitForIdle()
    }

    private fun open(route: String) = act { navController.navigate(route) }

    private fun assertRoute(route: String) = assertEquals(route, navController.currentDestination?.route)

    @Test
    fun planTabOpensThePlanAfterTheWizardFinished() {
        setContent()
        act { openRoot(navController, MakRoutes.Schedule) }
        open(MakRoutes.Settings)
        act { openSetup(navController, fromSettings = true) }
        act { finishSetup(navController) }

        act { openRoot(navController, MakRoutes.Schedule) }

        assertRoute(MakRoutes.Schedule)
    }

    @Test
    fun planTabOpensThePlanAfterTheWizardOpenedFromThePlanFinished() {
        setContent()
        act { openRoot(navController, MakRoutes.Schedule) }
        act { openSetup(navController) }
        act { finishSetup(navController) }

        act { openRoot(navController, MakRoutes.Schedule) }

        assertRoute(MakRoutes.Schedule)
    }

    @Test
    fun closingAfterASplitLeavesTheListAndBothDetails() {
        setContent()
        act { openRoot(navController, MakRoutes.Schedule) }
        open(occurrenceRoute("1:2026-09-21"))
        open(subjectTermsRoute(1))
        open(occurrenceRoute("2:2026-09-28"))
        open(editRoute(2, "2026-09-28", "2026-09-28"))

        act { closeClassEditor(navController, ClassEditEffect.CloseEditorAndDetails) }

        assertRoute(MakRoutes.Schedule)
    }

    @Test
    fun detailsThatVanishedWhileCoveredCloseThemselves() {
        setContent()
        open(occurrenceRoute("1:2026-09-21"))
        open(subjectTermsRoute(1))
        act { termExists = false }

        act { navController.popBackStack() }

        assertRoute(MakRoutes.Today)
    }

    @Test
    fun detailsThatVanishOnScreenStay() {
        setContent()
        open(occurrenceRoute("1:2026-09-21"))

        act { termExists = false }

        composeTestRule.onNodeWithText("not found").assertExists()
        assertRoute(MakRoutes.Occurrence)
    }

    @Test
    fun detailsOfATermThatNeverExistedStay() {
        termExists = false
        setContent()

        open(occurrenceRoute("1:2026-09-21"))

        composeTestRule.onNodeWithText("not found").assertExists()
        assertRoute(MakRoutes.Occurrence)
    }
}
