package dev.retza.mak.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import java.time.LocalDate
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import dev.retza.mak.ui.edit.ClassBatchEffect
import dev.retza.mak.ui.edit.ClassBatchScreen
import dev.retza.mak.ui.edit.ClassBatchViewModel
import dev.retza.mak.ui.edit.ClassEditEffect
import dev.retza.mak.ui.edit.ClassEditOpenState
import dev.retza.mak.ui.edit.ClassEditScreen
import dev.retza.mak.ui.edit.ClassEditViewModel
import dev.retza.mak.ui.components.OccurrenceStatusUi
import dev.retza.mak.ui.occurrence.OccurrenceDetailsScreen
import dev.retza.mak.ui.occurrence.OccurrenceEffect
import dev.retza.mak.ui.occurrence.OccurrenceViewModel
import dev.retza.mak.ui.subject.SubjectTermsScreen
import dev.retza.mak.ui.subject.SubjectTermsViewModel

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
    ) { entry ->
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
        val severalClassesSaved by entry.savedStateHandle.getStateFlow(SEVERAL_CLASSES_SAVED, false)
            .collectAsStateWithLifecycle()
        LaunchedEffect(severalClassesSaved) {
            if (!severalClassesSaved) return@LaunchedEffect
            entry.savedStateHandle[SEVERAL_CLASSES_SAVED] = false
            if (!classEditViewModel.hasUnsavedChanges()) classEditViewModel.requestClose()
        }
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
            modifier = Modifier.fillMaxSize(),
            onAddSeveral = { openClassBatch(navController) }.takeIf {
                offersSeveralClasses(
                    classId = entry.arguments?.getString("classId"),
                    date = entry.arguments?.getString("date")
                )
            }
        )
    }
}

internal fun openClassBatch(navController: NavController) {
    // Single top, so a double tap does not stack two lists.
    navController.navigate(MakRoutes.EditMany) { launchSingleTop = true }
}

internal fun NavGraphBuilder.classBatchRoute(
    navController: NavController,
    onBack: () -> Unit,
    topBar: TopBarState
) {
    composable(route = MakRoutes.EditMany) {
        val viewModel: ClassBatchViewModel = koinViewModel()
        val openState = viewModel.opened.collectAsStateWithLifecycle().value
        LaunchedEffect(Unit) { viewModel.openOnce() }
        if (openState != ClassEditOpenState.Open) {
            LaunchedEffect(openState) {
                if (openState == ClassEditOpenState.Missing) onBack()
            }
            PlanEditingWait()
            return@composable
        }
        val scrollState = rememberScrollState()
        val nameFocus = remember { FocusRequester() }
        LaunchedEffect(viewModel, navController) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    // Launched apart: a touch cancels the scroll and must not stop collecting effects.
                    // Focus comes last, because its own scroll would cancel this one halfway.
                    ClassBatchEffect.ShowForm -> launch {
                        scrollState.animateScrollTo(0)
                        nameFocus.requestFocus()
                    }

                    ClassBatchEffect.Saved, ClassBatchEffect.Close -> {
                        if (navController.currentBackStackEntry?.destination?.route == MakRoutes.EditMany) {
                            if (effect == ClassBatchEffect.Saved) {
                                navController.previousBackStackEntry?.savedStateHandle?.set(SEVERAL_CLASSES_SAVED, true)
                            }
                            navController.popBackStack()
                        }
                    }
                }
            }
        }
        BackHandler(onBack = viewModel::requestClose)
        DeclareTopBar(topBar, TopBarSpec(MakRoutes.EditMany, onBack = viewModel::requestClose))
        ClassBatchScreen(
            state = viewModel.state.collectAsStateWithLifecycle().value,
            onFormChanged = viewModel::update,
            onAdd = viewModel::submitForm,
            onCancelEdit = viewModel::cancelEdit,
            onEditRow = viewModel::startEdit,
            onRemoveRow = viewModel::requestRemoval,
            onConfirmRemoval = viewModel::confirmRemoval,
            onDismissRemoval = viewModel::dismissRemoval,
            onSave = viewModel::save,
            onConfirmSaveWithoutForm = viewModel::confirmSaveWithoutForm,
            onDismissSaveWithoutForm = viewModel::dismissSaveWithoutForm,
            onCancel = viewModel::requestClose,
            onConfirmDiscard = viewModel::confirmDiscard,
            onDismissDiscard = viewModel::dismissDiscard,
            modifier = Modifier.fillMaxSize(),
            scrollState = scrollState,
            nameFocus = nameFocus
        )
    }
}

/** Set on the destination below „Dodaj kilka zajęć” after its list was saved. */
private const val SEVERAL_CLASSES_SAVED = "severalClassesSaved"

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
    ) { entry ->
        val occurrenceViewModel: OccurrenceViewModel = koinViewModel()
        OccurrenceEffects(occurrenceViewModel, navController, entry)
        val details = occurrenceViewModel.details.collectAsStateWithLifecycle().value
        val isClosing = closesVanishedDetails(
            navController = navController,
            entry = entry,
            isShown = details.baseDate.isNotEmpty(),
            isMissing = details.notFound
        )
        if (isClosing) {
            PlanEditingWait()
            return@composable
        }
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
            onEditSeries = { openSeriesEditor(false) },
            onOpenSubjectTerms = {
                occurrenceViewModel.selectedClassId.value?.let { openSubjectTerms(navController, it) }
            }
        )
    }
}

internal fun NavGraphBuilder.subjectTermsRoute(onOpenOccurrence: (String) -> Unit) {
    composable(
        route = MakRoutes.SubjectTerms,
        arguments = listOf(
            navArgument("classId") { type = NavType.LongType },
            navArgument("semesterId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) {
        val subjectTermsViewModel: SubjectTermsViewModel = koinViewModel()
        SubjectTermsScreen(
            state = subjectTermsViewModel.state.collectAsStateWithLifecycle().value,
            onTypeSelected = subjectTermsViewModel::selectType,
            onOpenTerm = onOpenOccurrence,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Details opened from the list go back to it instead of stacking a second one. */
private fun openSubjectTerms(navController: NavController, classId: Long) {
    if (navController.previousBackStackEntry?.destination?.route == MakRoutes.SubjectTerms) {
        navController.popBackStack()
    } else {
        // Single top, so a double tap does not stack two lists.
        navController.navigate(subjectTermsRoute(classId)) { launchSingleTop = true }
    }
}

/** Two reasons can close the same details at once; only the first one may pop. */
private fun popIfCurrent(navController: NavController, entry: NavBackStackEntry) {
    if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack()
}

/**
 * Details that were shown and disappeared while another screen covered them close themselves when they come
 * back. Returns true while they close. Details missing from the start, or lost while on screen, stay.
 */
@Composable
internal fun closesVanishedDetails(
    navController: NavController,
    entry: NavBackStackEntry,
    isShown: Boolean,
    isMissing: Boolean
): Boolean {
    // Saved with the destination, so it outlives the composition that a covering screen disposes.
    var wasShown by rememberSaveable { mutableStateOf(false) }
    var isReturning by remember { mutableStateOf(wasShown) }
    SideEffect {
        if (isShown) {
            wasShown = true
            isReturning = false
        } else if (isMissing && !isReturning) {
            wasShown = false
        }
    }
    val closes = isReturning && isMissing
    if (closes) {
        // The details can be composed before they are current, for example during the back gesture.
        val currentEntry = navController.currentBackStackEntryAsState().value
        LaunchedEffect(currentEntry) { popIfCurrent(navController, entry) }
    }
    return closes
}

@Composable
internal fun OccurrenceEffects(
    occurrenceViewModel: OccurrenceViewModel,
    navController: NavController,
    entry: NavBackStackEntry
) {
    LaunchedEffect(occurrenceViewModel, navController) {
        occurrenceViewModel.effects.collect { effect ->
            when (effect) {
                OccurrenceEffect.CloseDetails -> popIfCurrent(navController, entry)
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
        classEditViewModel.effects.collect { effect -> closeClassEditor(navController, effect) }
    }
}

internal fun closeClassEditor(navController: NavController, effect: ClassEditEffect) {
    if (!shouldCloseClassEditor(navController.currentBackStackEntry?.destination?.route)) return
    navController.popBackStack()
    if (effect == ClassEditEffect.CloseEditorAndDetails) {
        while (isTermScreen(navController.currentBackStackEntry?.destination?.route)) {
            navController.popBackStack()
        }
    }
}
