package dev.retza.mak.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.retza.mak.ui.components.MakBrandMark
import dev.retza.mak.ui.components.MakActionMenu
import dev.retza.mak.ui.components.MakIconButton
import dev.retza.mak.ui.components.MakNavBar
import dev.retza.mak.ui.components.MakNavRail
import dev.retza.mak.ui.feedback.MakSnackbarHost
import dev.retza.mak.ui.feedback.UiFeedback
import dev.retza.mak.ui.settings.SettingsViewModel
import dev.retza.mak.ui.settings.SyncViewModel
import dev.retza.mak.update.UpdateViewModel
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakApp(
    viewModel: AppViewModel,
    settingsViewModel: SettingsViewModel,
    syncViewModel: SyncViewModel,
    updateViewModel: UpdateViewModel,
    feedback: Flow<UiFeedback>,
    openTodayRequests: Flow<Unit>,
    openPlanRequests: Flow<String>,
    openUpdateRequests: Flow<Unit>,
    onCreateExportDocument: () -> Unit,
    onImportPlan: () -> Unit,
    notificationsBlocked: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onGrantInstallPermission: () -> Unit = {}
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    val navController = rememberNavController()
    var pendingPlanDate by rememberSaveable { mutableStateOf<String?>(null) }
    val currentRoute = navController.currentBackStackEntryAsState().value
        ?.destination
        ?.route
    val topBarState = remember { TopBarState() }
    val isRoot = currentRoute == MakRoutes.Today || currentRoute == MakRoutes.Schedule
    val showBack = currentRoute != null && !isRoot && !isSetupRoute(currentRoute)
    val navigationLayout = makNavigationLayout(LocalMakWidthClass.current, isRoot)

    fun navigateBack() {
        if (!navController.popBackStack()) {
            openRoot(navController, MakRoutes.Today)
        }
    }

    val startSetup: () -> Unit = {
        if (state.hasLoadedData) {
            openSetup(navController, resumeExisting = state.canResumeSetup)
        }
    }

    val onAddClass: () -> Unit = {
        when (addAction(state.hasLoadedData, state.requiresSetup)) {
            AddAction.None -> Unit
            AddAction.Setup -> startSetup()
            AddAction.Editor -> openClassEditor(navController)
        }
    }

    val openOccurrenceById: (String) -> Unit = { id ->
        openOccurrence(navController, id)
    }

    LaunchedEffect(openTodayRequests, navController) {
        openTodayRequests.collect { openRoot(navController, MakRoutes.Today) }
    }

    LaunchedEffect(openPlanRequests, navController) {
        openPlanRequests.collect { date ->
            pendingPlanDate = date
            openRoot(navController, MakRoutes.Schedule)
        }
    }

    LaunchedEffect(openUpdateRequests, navController) {
        openUpdateRequests.collect {
            navController.navigate(MakRoutes.SettingsUpdate) { launchSingleTop = true }
        }
    }

    SettingsEffects(settingsViewModel, navController)

    BackHandler(enabled = showBack) { navigateBack() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            MakSnackbarHost(feedback = feedback)
        },
        topBar = {
            val spec = topBarState.specFor(currentRoute)
            val topBarActions = spec?.actions.orEmpty()
            MakTopBar(
                title = spec?.title ?: titleForRoute(currentRoute),
                showBack = showBack,
                showSettings = isRoot,
                onBack = spec?.onBack ?: ::navigateBack,
                onSettings = { openSettings(navController) },
                actions = if (topBarActions.isEmpty()) {
                    null
                } else {
                    {
                        MakActionMenu(
                            actions = topBarActions,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (navigationLayout == MakNavigationLayout.BottomBar) {
                MakNavBar(
                    todaySelected = currentRoute == MakRoutes.Today,
                    planSelected = currentRoute == MakRoutes.Schedule,
                    addSelected = false,
                    onToday = { openRoot(navController, MakRoutes.Today) },
                    onPlan = { openRoot(navController, MakRoutes.Schedule) },
                    onAdd = onAddClass
                )
            }
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (navigationLayout == MakNavigationLayout.Rail) {
                MakNavRail(
                    todaySelected = currentRoute == MakRoutes.Today,
                    planSelected = currentRoute == MakRoutes.Schedule,
                    onToday = { openRoot(navController, MakRoutes.Today) },
                    onPlan = { openRoot(navController, MakRoutes.Schedule) },
                    onAdd = onAddClass
                )
            }
            NavHost(
                navController = navController,
                startDestination = MakRoutes.Today,
                modifier = if (navigationLayout == MakNavigationLayout.Rail) {
                    Modifier.weight(1f).fillMaxHeight()
                } else {
                    Modifier.fillMaxSize()
                }
            ) {
                todayRoute(
                    appState = state,
                    updateViewModel = updateViewModel,
                    navController = navController,
                    onOpenOccurrence = openOccurrenceById,
                    startSetup = startSetup,
                    openSync = { navController.navigate(MakRoutes.SettingsSync) },
                    syncAttention = syncViewModel.attention
                )
                scheduleRoute(
                    appState = state,
                    navController = navController,
                    pendingPlanDate = { pendingPlanDate },
                    onPlanDateShown = { pendingPlanDate = null },
                    onOpenOccurrence = openOccurrenceById,
                    startSetup = startSetup,
                    openSync = { navController.navigate(MakRoutes.SettingsSync) },
                    openPrograms = { navController.navigate(MakRoutes.StudyPrograms) }
                )
                classEditRoute(
                    navController = navController,
                    onBack = ::navigateBack,
                    topBar = topBarState
                )
                classBatchRoute(
                    navController = navController,
                    onBack = ::navigateBack,
                    topBar = topBarState
                )
                occurrenceDetailsRoute(
                    navController = navController,
                    topBar = topBarState
                )
                subjectTermsRoute(onOpenOccurrence = openOccurrenceById)
                semesterRoutes(
                    navController = navController
                )
                settingsRoute(
                    settingsViewModel = settingsViewModel,
                    syncViewModel = syncViewModel,
                    updateViewModel = updateViewModel,
                    navController = navController,
                    onAddSemester = {
                        openSetup(navController, fromSettings = true)
                    },
                    onConfigureSemester = { id ->
                        openSemesterConfiguration(navController, id)
                    },
                    onExport = onCreateExportDocument,
                    onImport = onImportPlan,
                    notificationsBlocked = notificationsBlocked,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenAppSettings = onOpenAppSettings,
                    onGrantInstallPermission = onGrantInstallPermission
                )
                studyProgramRoutes(
                    navController = navController,
                    onBack = ::navigateBack
                )
                setupRoute(
                    navController = navController,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }
}

/** Switches to the „Dzisiaj” or „Plan” tab and keeps what was open in the other one. */
internal fun openRoot(navController: NavController, route: String) {
    navController.navigate(route) {
        popUpTo(MakRoutes.Today) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakTopBar(
    title: String,
    showBack: Boolean,
    showSettings: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    CenterAlignedTopAppBar(
        modifier = modifier,
        title = {
            if (showBack) {
                Text(title)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MakBrandMark()
                    Text(
                        text = "MAK",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp
                    )
                }
            }
        },
        navigationIcon = {
            if (showBack) {
                MakIconButton(
                    label = "Wstecz",
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    onClick = onBack,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        },
        actions = {
            if (actions != null) {
                actions.invoke(this)
            } else if (showSettings) {
                MakIconButton(
                    label = "Ustawienia i motyw",
                    icon = Icons.Outlined.Settings,
                    onClick = onSettings,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    )
}
