package com.abacatudo.fit.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.abacatudo.fit.AbacatudoFitAppContainer
import com.abacatudo.fit.FitLaunchAction
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.ui.components.AppUpdateDialogHost
import com.abacatudo.fit.ui.components.MascotAvatar
import com.abacatudo.fit.ui.navigation.FitBottomTab
import com.abacatudo.fit.ui.navigation.FitRoutes
import com.abacatudo.fit.ui.screens.ativo.ActiveWorkoutScreen
import com.abacatudo.fit.ui.screens.ativo.ActiveWorkoutViewModel
import com.abacatudo.fit.ui.screens.ativo.FinishCheckinScreen
import com.abacatudo.fit.ui.screens.ativo.FinishCheckinViewModel
import com.abacatudo.fit.ui.screens.auth.AuthScreen
import com.abacatudo.fit.ui.screens.auth.AuthViewModel
import com.abacatudo.fit.ui.screens.evolucao.EvolucaoScreen
import com.abacatudo.fit.ui.screens.evolucao.EvolucaoViewModel
import com.abacatudo.fit.ui.screens.evolucao.SessionDetailScreen
import com.abacatudo.fit.ui.screens.exercicios.ExerciseDetailScreen
import com.abacatudo.fit.ui.screens.exercicios.ExerciciosScreen
import com.abacatudo.fit.ui.screens.exercicios.ExerciciosViewModel
import com.abacatudo.fit.ui.screens.amigos.AmigosScreen
import com.abacatudo.fit.ui.screens.amigos.AmigosViewModel
import com.abacatudo.fit.ui.screens.amigos.GrupoDetalheScreen
import com.abacatudo.fit.ui.screens.amigos.GrupoDetalheViewModel
import com.abacatudo.fit.ui.screens.perfil.BackupSettingsScreen
import com.abacatudo.fit.ui.screens.perfil.BackupSettingsViewModel
import com.abacatudo.fit.ui.screens.perfil.PerfilScreen
import com.abacatudo.fit.ui.screens.perfil.PerfilViewModel
import com.abacatudo.fit.ui.screens.treinar.TemplateEditorScreen
import com.abacatudo.fit.ui.screens.treinar.TemplateEditorViewModel
import com.abacatudo.fit.ui.screens.treinar.TreinarScreen
import com.abacatudo.fit.ui.screens.treinar.TreinarViewModel
import com.abacatudo.fit.ui.theme.AbacatudoFitTheme
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private sealed interface AuthGateState {
    data object Loading : AuthGateState
    data object Unauthenticated : AuthGateState
    data class Authenticated(val session: StoredSupabaseSession) : AuthGateState
}

@Composable
fun AbacatudoFitApp(
    container: AbacatudoFitAppContainer,
    onRequestNotificationPermissionIfNeeded: () -> Unit,
    pendingLaunchActionFlow: StateFlow<FitLaunchAction?> = MutableStateFlow(null),
    onConsumeLaunchAction: () -> Unit = {},
) {
    val prefs by container.settingsDataStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = com.abacatudo.fit.data.local.FitPreferences(),
    )
    val pendingLaunchAction by pendingLaunchActionFlow.collectAsStateWithLifecycle()
    val authGateFlow = remember(container) {
        container.settingsDataStore.sessionFlow.map { sess ->
            if (sess == null) AuthGateState.Unauthenticated else AuthGateState.Authenticated(sess)
        }
    }
    val authGate by authGateFlow.collectAsStateWithLifecycle(initialValue = AuthGateState.Loading)
    val updateState by container.appUpdateManager.uiState.collectAsStateWithLifecycle()
    val timerState by container.restTimerController.state.collectAsStateWithLifecycle()
    val cloudBackupState by container.cloudBackupCoordinator.uiState.collectAsStateWithLifecycle()
    val sessions by container.workoutRepository.sessionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val unreadSocialBadge by container.socialHubRepository.observeUnreadBadgeCount()
        .collectAsStateWithLifecycle(initialValue = 0)
    val activeSession = sessions.firstOrNull { it.finishedAtEpochMs == null }
    val scope = rememberCoroutineScope()

    AbacatudoFitTheme(themeMode = prefs.themeMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (val gate = authGate) {
                AuthGateState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MascotAvatar(size = 96.dp)
                            Text(
                                text = "Abacatudo Fit",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                AuthGateState.Unauthenticated -> {
                    val authVm: AuthViewModel = viewModel(
                        key = "auth_screen",
                        factory = singleFactory {
                            AuthViewModel(container.socialCheckinRepository, container.cloudBackupCoordinator)
                        },
                    )
                    AuthScreen(viewModel = authVm)
                }

                is AuthGateState.Authenticated -> {
                    val authenticatedSession = gate.session
                    val navController = rememberNavController()
                    val navEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navEntry?.destination?.route
                    val isBottomTab = FitBottomTab.entries.any { it.route == currentRoute }
                    val extras = LocalAbacatudoFitColors.current

                    DisposableEffect(authenticatedSession.userId) {
                        onDispose {
                            container.supabaseRealtimeClient.disconnect()
                        }
                    }

                    LaunchedEffect(authenticatedSession.userId) {
                        container.socialHubRepository.ensureLoadedForCurrentUser()
                        if (authenticatedSession.accessToken.isNotBlank()) {
                            val config = container.settingsDataStore.getRuntimeConfig()
                            container.supabaseRealtimeClient.connect(config, authenticatedSession.accessToken)
                        }
                        launch { container.socialHubRepository.refreshAll() }
                        var debounceJob: Job? = null
                        container.supabaseRealtimeClient.events.collect {
                            debounceJob?.cancel()
                            debounceJob = launch {
                                delay(600L)
                                container.socialHubRepository.refreshAll()
                            }
                        }
                    }

                    LaunchedEffect(pendingLaunchAction) {
                        val action = pendingLaunchAction ?: return@LaunchedEffect
                        onConsumeLaunchAction()
                        val session = when (action) {
                            FitLaunchAction.StartFreeWorkout -> container.workoutRepository.startFreeSession()
                            is FitLaunchAction.StartTemplate -> {
                                val templates = container.workoutRepository.templatesFlow.first()
                                val chosen = action.templateId?.let { id -> templates.firstOrNull { it.id == id } }
                                    ?: templates.firstOrNull()
                                if (chosen != null) {
                                    container.workoutRepository.startSessionFromTemplate(chosen)
                                } else {
                                    container.workoutRepository.startFreeSession()
                                }
                            }
                        }
                        navController.navigate(FitRoutes.activeWorkout(session.id)) {
                            launchSingleTop = true
                        }
                    }

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = if (isBottomTab) {
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        } else {
                            WindowInsets(0, 0, 0, 0)
                        },
                        bottomBar = {
                            if (isBottomTab) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (activeSession != null || timerState.isRunning) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                            shadowElevation = 2.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    activeSession?.let { navController.navigate(FitRoutes.activeWorkout(it.id)) }
                                                },
                                        ) {
                                            Column {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(MaterialTheme.colorScheme.primary),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = if (timerState.isRunning) {
                                                                Icons.Outlined.Timer
                                                            } else {
                                                                FitBottomTab.TREINAR.selectedIcon
                                                            },
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = activeSession?.title ?: "Descanso em andamento",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = if (timerState.isRunning && timerState.exerciseName.isNotBlank()) {
                                                                timerState.exerciseName
                                                            } else {
                                                                "Toque para voltar ao treino"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    if (timerState.isRunning) {
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = MaterialTheme.colorScheme.surface,
                                                        ) {
                                                            Text(
                                                                text = WorkoutCalculators.formatDurationMmSs(timerState.remainingSec),
                                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                            )
                                                        }
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Rounded.ChevronRight,
                                                        contentDescription = "Retomar treino",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                                if (timerState.isRunning && timerState.totalSec > 0) {
                                                    val progress = (timerState.remainingSec.toFloat() / timerState.totalSec.toFloat()).coerceIn(0f, 1f)
                                                    LinearProgressIndicator(
                                                        progress = { progress },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(thickness = 1.dp, color = extras.cardBorderColor)
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 0.dp,
                                    ) {
                                        FitBottomTab.entries.forEach { tab ->
                                            val selected = currentRoute == tab.route
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    navController.navigate(tab.route) {
                                                        popUpTo(FitBottomTab.TREINAR.route) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                icon = {
                                                    if (tab == FitBottomTab.AMIGOS && unreadSocialBadge > 0) {
                                                        BadgedBox(
                                                            badge = {
                                                                Badge {
                                                                    Text(
                                                                        if (unreadSocialBadge > 99) "99+" else unreadSocialBadge.toString(),
                                                                    )
                                                                }
                                                            },
                                                        ) {
                                                            Icon(
                                                                imageVector = if (selected) tab.selectedIcon else tab.icon,
                                                                contentDescription = tab.label,
                                                            )
                                                        }
                                                    } else {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.icon,
                                                            contentDescription = tab.label,
                                                        )
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        text = tab.label,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding),
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = FitBottomTab.TREINAR.route,
                                enterTransition = { fadeIn(animationSpec = tween(180)) },
                                exitTransition = { fadeOut(animationSpec = tween(140)) },
                            ) {
                                composable(FitBottomTab.TREINAR.route) {
                                    val vm: TreinarViewModel = viewModel(
                                        factory = singleFactory {
                                            TreinarViewModel(
                                                workoutRepository = container.workoutRepository,
                                                exerciseRepository = container.exerciseRepository,
                                                preferencesStore = container.settingsDataStore,
                                                aiWorkoutClient = container.aiWorkoutClient,
                                            )
                                        },
                                    )
                                    TreinarScreen(
                                        viewModel = vm,
                                        onCreateTemplate = { navController.navigate(FitRoutes.templateEditor()) },
                                        onEditTemplate = { id -> navController.navigate(FitRoutes.templateEditor(id)) },
                                        onOpenActiveSession = { sid -> navController.navigate(FitRoutes.activeWorkout(sid)) },
                                    )
                                }

                                composable(FitBottomTab.EXERCICIOS.route) {
                                    val vm: ExerciciosViewModel = viewModel(
                                        factory = singleFactory { ExerciciosViewModel(container.exerciseRepository, container.workoutRepository) },
                                    )
                                    ExerciciosScreen(
                                        viewModel = vm,
                                        onOpenExercise = { eid -> navController.navigate(FitRoutes.exerciseDetail(eid)) },
                                    )
                                }

                                composable(FitBottomTab.EVOLUCAO.route) {
                                    val vm: EvolucaoViewModel = viewModel(
                                        factory = singleFactory {
                                            EvolucaoViewModel(
                                                workoutRepository = container.workoutRepository,
                                                bodyRepository = container.bodyRepository,
                                                socialRepo = container.socialCheckinRepository,
                                                onBodyDataChanged = { container.cloudBackupCoordinator.triggerAutoBackupOnBodyUpdate() },
                                                preferencesStore = container.settingsDataStore,
                                            )
                                        },
                                    )
                                    EvolucaoScreen(
                                        viewModel = vm,
                                        mediaStore = container.mediaStore,
                                        imageCompressor = container.imageCompressor,
                                        onOpenSessionDetail = { sid -> navController.navigate(FitRoutes.sessionDetail(sid)) },
                                        onOpenExerciseDetail = { eid -> navController.navigate(FitRoutes.exerciseDetail(eid)) },
                                        onPostSessionCheckin = { sid -> navController.navigate(FitRoutes.finishCheckin(sid)) },
                                    )
                                }

                                composable(FitBottomTab.AMIGOS.route) {
                                    val vm: AmigosViewModel = viewModel(
                                        factory = singleFactory {
                                            AmigosViewModel(
                                                socialHubRepository = container.socialHubRepository,
                                                realtimeClient = container.supabaseRealtimeClient,
                                            )
                                        },
                                    )
                                    AmigosScreen(
                                        viewModel = vm,
                                        imageCompressor = container.imageCompressor,
                                        onOpenGroup = { gid -> navController.navigate(FitRoutes.groupDetail(gid)) },
                                    )
                                }

                                composable(
                                    route = FitRoutes.GROUP_DETAIL,
                                    arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
                                ) { backStack ->
                                    val gid = backStack.arguments?.getString("groupId").orEmpty()
                                    val vm: GrupoDetalheViewModel = viewModel(
                                        key = "grp_$gid",
                                        factory = singleFactory {
                                            GrupoDetalheViewModel(
                                                groupId = gid,
                                                socialHubRepository = container.socialHubRepository,
                                                realtimeClient = container.supabaseRealtimeClient,
                                            )
                                        },
                                    )
                                    GrupoDetalheScreen(
                                        viewModel = vm,
                                        imageCompressor = container.imageCompressor,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(FitBottomTab.PERFIL.route) {
                                    val vm: PerfilViewModel = viewModel(
                                        factory = singleFactory {
                                            PerfilViewModel(
                                                preferencesStore = container.settingsDataStore,
                                                socialRepo = container.socialCheckinRepository,
                                                zipBackupManager = container.zipBackupManager,
                                                cloudBackupCoordinator = container.cloudBackupCoordinator,
                                                appUpdateManager = container.appUpdateManager,
                                                reseedCatalog = { container.catalogSeeder.ensureSeeded() },
                                            )
                                        },
                                    )
                                    PerfilScreen(
                                        viewModel = vm,
                                        onOpenBackupSettings = { navController.navigate(FitRoutes.BACKUP_SETTINGS) },
                                    )
                                }

                                composable(FitRoutes.BACKUP_SETTINGS) {
                                    val vm: BackupSettingsViewModel = viewModel(
                                        factory = singleFactory {
                                            BackupSettingsViewModel(
                                                preferencesStore = container.settingsDataStore,
                                                zipBackupManager = container.zipBackupManager,
                                                cloudBackupCoordinator = container.cloudBackupCoordinator,
                                            )
                                        },
                                    )
                                    BackupSettingsScreen(
                                        viewModel = vm,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(
                                    route = FitRoutes.TEMPLATE_EDITOR,
                                    arguments = listOf(navArgument("templateId") { type = NavType.StringType; nullable = true }),
                                ) { backStack ->
                                    val tid = backStack.arguments?.getString("templateId")
                                    val vm: TemplateEditorViewModel = viewModel(
                                        key = "tpl_ed_${tid.orEmpty()}",
                                        factory = singleFactory { TemplateEditorViewModel(tid, container.workoutRepository, container.exerciseRepository) },
                                    )
                                    TemplateEditorScreen(viewModel = vm, onBack = { navController.popBackStack() })
                                }

                                composable(
                                    route = FitRoutes.ACTIVE_WORKOUT,
                                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                                ) { backStack ->
                                    val sid = backStack.arguments?.getString("sessionId").orEmpty()
                                    val vm: ActiveWorkoutViewModel = viewModel(
                                        key = "active_$sid",
                                        factory = singleFactory {
                                            ActiveWorkoutViewModel(
                                                sid,
                                                container.workoutRepository,
                                                container.exerciseRepository,
                                                container.settingsDataStore,
                                                container.restTimerController,
                                                container.cloudBackupCoordinator,
                                            )
                                        },
                                    )
                                    ActiveWorkoutScreen(
                                        viewModel = vm,
                                        onBack = { navController.popBackStack() },
                                        onOpenExerciseDetail = { eid -> navController.navigate(FitRoutes.exerciseDetail(eid)) },
                                        onRequestNotificationPermissionIfNeeded = onRequestNotificationPermissionIfNeeded,
                                        onFinishedNavigateToCheckin = { finishedId ->
                                            navController.navigate(FitRoutes.finishCheckin(finishedId)) {
                                                popUpTo(FitRoutes.ACTIVE_WORKOUT) { inclusive = true }
                                            }
                                        },
                                    )
                                }

                                composable(
                                    route = FitRoutes.FINISH_CHECKIN,
                                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                                ) { backStack ->
                                    val sid = backStack.arguments?.getString("sessionId").orEmpty()
                                    val vm: FinishCheckinViewModel = viewModel(
                                        key = "finish_$sid",
                                        factory = singleFactory {
                                            FinishCheckinViewModel(
                                                sid,
                                                container.workoutRepository,
                                                container.socialCheckinRepository,
                                                container.cloudBackupCoordinator,
                                                onCheckinPublished = { container.socialHubRepository.refreshAll() },
                                            )
                                        },
                                    )
                                    FinishCheckinScreen(
                                        viewModel = vm,
                                        imageCompressor = container.imageCompressor,
                                        onDone = { navController.popBackStack() },
                                    )
                                }

                                composable(
                                    route = FitRoutes.EXERCISE_DETAIL,
                                    arguments = listOf(navArgument("exerciseId") { type = NavType.StringType }),
                                ) { backStack ->
                                    val eid = backStack.arguments?.getString("exerciseId").orEmpty()
                                    ExerciseDetailScreen(
                                        exerciseId = eid,
                                        exerciseRepository = container.exerciseRepository,
                                        workoutRepository = container.workoutRepository,
                                        mediaStore = container.mediaStore,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(
                                    route = FitRoutes.SESSION_DETAIL,
                                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                                ) { backStack ->
                                    val sid = backStack.arguments?.getString("sessionId").orEmpty()
                                    SessionDetailScreen(
                                        sessionId = sid,
                                        workoutRepository = container.workoutRepository,
                                        onBack = { navController.popBackStack() },
                                        onPostCheckin = { id -> navController.navigate(FitRoutes.finishCheckin(id)) },
                                    )
                                }
                            }
                        }
                    }

                    if (cloudBackupState.remoteBackupAvailableToRestore && !cloudBackupState.isRunning) {
                        AlertDialog(
                            onDismissRequest = container.cloudBackupCoordinator::dismissRemoteRestorePrompt,
                            shape = RoundedCornerShape(24.dp),
                            icon = { Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            title = { Text("Backup encontrado na nuvem") },
                            text = {
                                Text(
                                    text = "Encontramos um backup salvo para sua conta (${cloudBackupState.lastRemoteSessionsCount} treino(s) e ${cloudBackupState.lastRemoteMediaCount} mídia(s)). Deseja restaurar agora neste aparelho?",
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { scope.launch { container.cloudBackupCoordinator.restoreFromCloud() } },
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text("Restaurar agora") }
                            },
                            dismissButton = {
                                TextButton(onClick = container.cloudBackupCoordinator::dismissRemoteRestorePrompt) {
                                    Text("Depois")
                                }
                            },
                        )
                    }
                }
            }

            AppUpdateDialogHost(
                state = updateState,
                manager = container.appUpdateManager,
            )
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T : ViewModel> singleFactory(creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
