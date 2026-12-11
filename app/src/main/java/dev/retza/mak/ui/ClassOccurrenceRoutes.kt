package dev.retza.mak.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import java.time.LocalDate
import org.koin.compose.viewmodel.koinViewModel
import dev.retza.mak.ui.edit.ClassEditEffect
import dev.retza.mak.ui.edit.ClassEditOpenState
import dev.retza.mak.ui.edit.ClassEditScreen
import dev.retza.mak.ui.edit.ClassEditViewModel
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.occurrence.OccurrenceDetailsScreen
import dev.retza.mak.ui.occurrence.OccurrenceEffect
import dev.retza.mak.ui.occurrence.OccurrenceViewModel

internal fun openOccurrence(navController: NavController, occurrenceId: String) {
    navController.navigate(occurrenceRoute(occurrenceId))
}

internal fun openClassEditor(
    navController: NavController,
    date: LocalDate? = null
) {
    navController.navigate(newClassRoute(date))
}

internal fun NavGraphBuilder.classEditRoute(
    navController: NavController,
    onBack: () -> Unit,
    topBar: TopBarState
) {
    composable(
        route = MakRoutes.Edit,
        arguments = listOf(
            navArgument("classId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("date") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("fromDate") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) { _ ->
        val classEditViewModel: ClassEditViewModel = koinViewModel()
        val openState = classEditViewModel.opened.collectAsStateWithLifecycle().value
        LaunchedEffect(Unit) { classEditViewModel.openOnce() }
        if (openState != ClassEditOpenState.Open) {
            LaunchedEffect(openState) {
                if (openState == ClassEditOpenState.Missing) onBack()
            }
            PlanEditingWait()
            return@composable
        }
        ClassEditEffects(classEditViewModel, navController)
        val editorState = classEditViewModel.editor.collectAsStateWithLifecycle().value
        val requestClose = remember(classEditViewModel) { { classEditViewModel.requestClose() } }
        BackHandler(onBack = requestClose)
        DeclareTopBar(topBar, TopBarSpec(MakRoutes.Edit, title = editorState.title, onBack = requestClose))
        ClassEditScreen(
            state = editorState,
            onNameChanged = { value -> classEditViewModel.update { it.copy(name = value) } },
            onCourseChanged = classEditViewModel::selectCourse,
            onTypeChanged = classEditViewModel::selectType,
            onDayChanged = { value -> classEditViewModel.update { it.copy(dayLabel = value) } },
            onStartTimeChanged = { value -> classEditViewModel.update { it.copy(startTime = value) } },
            onEndTimeChanged = { value -> classEditViewModel.update { it.copy(endTime = value) } },
            onRecurrenceChanged = classEditViewModel::selectRecurrence,
            onOccurrenceDateChanged = { value -> classEditViewModel.update { it.copy(occurrenceDate = value) } },
            onRoomChanged = { value -> classEditViewModel.update { it.copy(room = value) } },
            onBuildingChanged = { value -> classEditViewModel.update { it.copy(building = value) } },
            onGroupChanged = { value -> classEditViewModel.update { it.copy(group = value) } },
            onTeacherChanged = { value -> classEditViewModel.update { it.copy(teacher = value) } },
            onNoteChanged = { value -> classEditViewModel.update { it.copy(note = value) } },
            onSave = classEditViewModel::save,
            onConfirmHiddenData = classEditViewModel::confirmSaveWithHiddenData,
            onDismissHiddenData = classEditViewModel::dismissHiddenData,
            onCancel = requestClose,
            onConfirmDiscard = classEditViewModel::confirmDiscard,
            onDismissDiscard = classEditViewModel::dismissDiscard,
            modifier = Modifier.fillMaxSize()
        )
    }
}

internal fun NavGraphBuilder.occurrenceDetailsRoute(
    navController: NavController,
    topBar: TopBarState
) {
    composable(
        route = MakRoutes.Occurrence,
        arguments = listOf(
            navArgument("classId") { type = NavType.StringType },
            navArgument("date") { type = NavType.StringType }
        )
    ) { _ ->
        val occurrenceViewModel: OccurrenceViewModel = koinViewModel()
        OccurrenceEffects(occurrenceViewModel, navController)
        val details = occurrenceViewModel.details.collectAsStateWithLifecycle().value
        var showEditScope by rememberSaveable { mutableStateOf(false) }
        fun openSeriesEditor(fromSelectedDate: Boolean) {
            val classId = occurrenceViewModel.selectedClassId.value ?: return
            val baseDate = occurrenceViewModel.details.value.baseDate
            showEditScope = false
            navController.navigate(editRoute(classId, baseDate, baseDate.takeIf { fromSelectedDate }))
        }
        val oneOff = details.status == OccurrenceStatusUi.OneOff
        val actions: List<Pair<String, () -> Unit>> = buildList {
            if (details.canCancelOccurrence) add("Odwołaj termin" to occurrenceViewModel::requestCancelOccurrence)
            if (details.canEditBaseClass && (oneOff || details.canRestoreOccurrence)) {
                add("Edytuj zajęcia" to { if (oneOff) openSeriesEditor(false) else showEditScope = true })
            }
            if (details.canDeleteBaseClass) add("Usuń zajęcia" to occurrenceViewModel::requestClassDeletion)
        }
        DeclareTopBar(topBar, TopBarSpec(MakRoutes.Occurrence, actions = actions))
        OccurrenceDetailsScreen(
            state = details,
            onDeleteBaseClass = occurrenceViewModel::deleteSelectedClass,
            onDismissDeleteConfirmation = occurrenceViewModel::cancelClassDeletion,
            onOpenOccurrenceEdit = { showEditScope = true },
            onDismissOccurrenceEdit = occurrenceViewModel::dismissEditDialog,
            onRequestDismissOccurrenceEdit = occurrenceViewModel::requestDismissEditDialog,
            onConfirmDiscardEdit = occurrenceViewModel::confirmDiscardEdit,
            onKeepEditing = occurrenceViewModel::keepEditing,
            onSaveOccurrenceChange = occurrenceViewModel::saveOccurrenceChange,
            onRestoreOccurrence = occurrenceViewModel::restoreOccurrence,
            onRequestRestore = occurrenceViewModel::requestRestoreOccurrence,
            onDismissRestore = occurrenceViewModel::dismissRestoreConfirmation,
            onConfirmCancelChanged = occurrenceViewModel::cancelOccurrence,
            onDismissCancelChanged = occurrenceViewModel::dismissCancelChangedConfirmation,
            onOccurrenceNoteDraftChanged = occurrenceViewModel::updateOccurrenceNoteDraft,
            onSharedNoteDraftChanged = occurrenceViewModel::updateSharedNoteDraft,
            onTargetDateDraftChanged = occurrenceViewModel::updateTargetDateDraft,
            onStartTimeDraftChanged = occurrenceViewModel::updateStartTimeDraft,
            onEndTimeDraftChanged = occurrenceViewModel::updateEndTimeDraft,
            onRoomDraftChanged = occurrenceViewModel::updateRoomDraft,
            onSaveSharedNote = occurrenceViewModel::saveSharedNote,
            onSaveOccurrenceNote = occurrenceViewModel::saveOccurrenceNote,
            modifier = Modifier.fillMaxSize(),
            showEditScope = showEditScope,
            onDismissEditScope = { showEditScope = false },
            onEditSingleOccurrence = {
                showEditScope = false
                occurrenceViewModel.openEditDialog()
            },
            onEditFromSelectedDate = { openSeriesEditor(true) },
            onEditSeries = { openSeriesEditor(false) }
        )
    }
}

@Composable
internal fun OccurrenceEffects(
    occurrenceViewModel: OccurrenceViewModel,
    navController: NavController
) {
    LaunchedEffect(occurrenceViewModel, navController) {
        occurrenceViewModel.effects.collect { effect ->
            when (effect) {
                OccurrenceEffect.CloseDetails -> {
                    if (shouldCloseOccurrenceDetails(navController.currentBackStackEntry?.destination?.route)) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClassEditEffects(
    classEditViewModel: ClassEditViewModel,
    navController: NavController
) {
    LaunchedEffect(classEditViewModel, navController) {
        classEditViewModel.effects.collect { effect ->
            when (effect) {
                ClassEditEffect.CloseEditor, ClassEditEffect.CloseSplitEditor -> {
                    if (shouldCloseClassEditor(navController.currentBackStackEntry?.destination?.route)) {
                        navController.popBackStack()
                        if (effect == ClassEditEffect.CloseSplitEditor &&
                            shouldCloseOccurrenceDetails(navController.currentBackStackEntry?.destination?.route)
                        ) {
                            navController.popBackStack()
                        }
                    }
                }
            }
        }
    }
}
