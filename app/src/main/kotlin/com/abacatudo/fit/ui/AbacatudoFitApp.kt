package com.abacatudo.fit.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.ui.components.AppUpdateDialogHost
import com.abacatudo.fit.ui.navigation.FitBottomTab
import com.abacatudo.fit.ui.navigation.FitRoutes
import com.abacatudo.fit.ui.screens.ativo.ActiveWorkoutScreen
import com.abacatudo.fit.ui.screens.ativo.ActiveWorkoutViewModel
import com.abacatudo.fit.ui.screens.ativo.FinishCheckinScreen
import com.abacatudo.fit.ui.screens.ativo.FinishCheckinViewModel
import com.abacatudo.fit.ui.screens.evolucao.EvolucaoScreen
import com.abacatudo.fit.ui.screens.evolucao.EvolucaoViewModel
import com.abacatudo.fit.ui.screens.evolucao.SessionDetailScreen
import com.abacatudo.fit.ui.screens.exercicios.ExerciseDetailScreen
import com.abacatudo.fit.ui.screens.exercicios.ExerciciosScreen
import com.abacatudo.fit.ui.screens.exercicios.ExerciciosViewModel
import com.abacatudo.fit.ui.screens.perfil.PerfilScreen
import com.abacatudo.fit.ui.screens.perfil.PerfilViewModel
import com.abacatudo.fit.ui.screens.treinar.TemplateEditorScreen
import com.abacatudo.fit.ui.screens.treinar.TemplateEditorViewModel
import com.abacatudo.fit.ui.screens.treinar.TreinarScreen
import com.abacatudo.fit.ui.screens.treinar.TreinarViewModel
import com.abacatudo.fit.ui.theme.AbacatudoFitTheme

@Composable
fun AbacatudoFitApp(
    container: AbacatudoFitAppContainer,
    onRequestNotificationPermissionIfNeeded: () -> Unit,
) {
    val prefs by container.settingsDataStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = com.abacatudo.fit.data.local.FitPreferences(),
    )
    val updateState by container.appUpdateManager.uiState.collectAsStateWithLifecycle()
    val timerState by container.restTimerController.state.collectAsStateWithLifecycle()
    val sessions by container.workoutRepository.sessionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val activeSession = sessions.firstOrNull { it.finishedAtEpochMs == null }

    AbacatudoFitTheme(themeMode = prefs.themeMode) {
        val navController = rememberNavController()
        val navEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navEntry?.destination?.route
        val isBottomTab = FitBottomTab.entries.any { it.route == currentRoute }

        Scaffold(
            bottomBar = {
                if (isBottomTab) {
                    Column {
                        if (activeSession != null || timerState.isRunning) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        activeSession?.let { navController.navigate(FitRoutes.activeWorkout(it.id)) }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = activeSession?.title ?: "Descanso em andamento",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (timerState.isRunning) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.Timer, contentDescription = null)
                                            Text(WorkoutCalculators.formatDurationMmSs(timerState.remainingSec), fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Text("Toque para retomar", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        NavigationBar {
                            FitBottomTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(FitBottomTab.TREINAR.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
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
                    .padding(innerPadding),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = FitBottomTab.TREINAR.route,
                ) {
                    composable(FitBottomTab.TREINAR.route) {
                        val vm: TreinarViewModel = viewModel(
                            factory = singleFactory { TreinarViewModel(container.workoutRepository, container.exerciseRepository) },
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
                                EvolucaoViewModel(container.workoutRepository, container.bodyRepository, container.socialCheckinRepository)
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

                    composable(FitBottomTab.PERFIL.route) {
                        val vm: PerfilViewModel = viewModel(
                            factory = singleFactory {
                                PerfilViewModel(
                                    container.settingsDataStore,
                                    container.socialCheckinRepository,
                                    container.zipBackupManager,
                                    container.cloudBackupCoordinator,
                                    container.appUpdateManager,
                                )
                            },
                        )
                        PerfilScreen(viewModel = vm)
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
