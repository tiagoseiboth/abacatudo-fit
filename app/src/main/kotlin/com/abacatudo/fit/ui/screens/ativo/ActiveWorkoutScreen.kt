package com.abacatudo.fit.ui.screens.ativo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.EffortType
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.PlateCalculatorDialog
import com.abacatudo.fit.ui.components.SwapExerciseDialog
import com.abacatudo.fit.ui.components.formatDecimalPtBr
import com.abacatudo.fit.ui.illustration.ExerciseQuick3DModal
import com.abacatudo.fit.ui.screens.treinar.ExercisePickerDialog
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActiveWorkoutScreen(
    viewModel: ActiveWorkoutViewModel,
    onBack: () -> Unit,
    onOpenExerciseDetail: (String) -> Unit,
    onRequestNotificationPermissionIfNeeded: () -> Unit,
    onFinishedNavigateToCheckin: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val session = state.session
    val extras = LocalAbacatudoFitColors.current

    var showPicker by remember { mutableStateOf(false) }
    var plateCalcTarget by remember { mutableStateOf<Pair<SessionExercise, Double?>?>(null) }
    var addAsSuperset by remember { mutableStateOf(false) }
    var showRpeFields by remember(state.preferences.showRpeColumnDefault) {
        mutableStateOf(state.preferences.showRpeColumnDefault)
    }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var editNotesExercise by remember { mutableStateOf<SessionExercise?>(null) }
    var quick3DExercise by remember { mutableStateOf<Exercise?>(null) }
    var swapTarget by remember { mutableStateOf<Pair<SessionExercise, Exercise>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val view = LocalView.current

    DisposableEffect(view, state.preferences.keepScreenOnDuringWorkout) {
        val prev = view.keepScreenOn
        view.keepScreenOn = state.preferences.keepScreenOnDuringWorkout
        onDispose {
            view.keepScreenOn = prev
        }
    }

    LaunchedEffect(state.pendingUndo) {
        val undo = state.pendingUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = undo.message,
            actionLabel = "Desfazer",
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.performUndo(undo)
        } else {
            viewModel.clearPendingUndo()
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        if (state.pendingUndo == null) {
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        }
        viewModel.clearFeedback()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = session?.title ?: "Treino",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = WorkoutCalculators.formatDurationMmSs(state.elapsedSec),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Minimizar")
                    }
                },
                actions = {
                    TextButton(onClick = { showDiscardDialog = true }) {
                        Text("Descartar", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = { showFinishDialog = true },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text("Finalizar", fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { innerPadding ->
        if (session == null) {
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(16.dp),
            ) {
                Text("Sessão não encontrada.")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.timerState.isRunning) {
                val targetProgress = if (state.timerState.totalSec > 0) {
                    (state.timerState.remainingSec.toFloat() / state.timerState.totalSec.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = tween(durationMillis = 300),
                    label = "rest_timer_progress",
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Outlined.Timer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = WorkoutCalculators.formatDurationMmSs(state.timerState.remainingSec),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    if (state.timerState.exerciseName.isNotBlank()) {
                                        Text(
                                            text = state.timerState.exerciseName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TimerAdjustChip("-15s") { viewModel.adjustTimer(-15) }
                                TimerAdjustChip("+30s") { viewModel.adjustTimer(30) }
                                TimerAdjustChip("Pular") { viewModel.skipTimer() }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(30, 60, 90, 120, 180).forEach { presetSec ->
                                val label = if (presetSec >= 60 && presetSec % 60 == 0) "${presetSec / 60}m" else "${presetSec}s"
                                TimerAdjustChip(label) {
                                    viewModel.startTimer(presetSec, state.timerState.exerciseName)
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    val totalSets = session.exercises.sumOf { it.sets.size }
                    val doneSets = WorkoutCalculators.computeCompletedSetsCount(session)
                    val vol = WorkoutCalculators.computeSessionVolumeKg(session)
                    val overallFraction = if (totalSets > 0) (doneSets.toFloat() / totalSets.toFloat()).coerceIn(0f, 1f) else 0f
                    val animatedOverall by animateFloatAsState(
                        targetValue = overallFraction,
                        animationSpec = tween(durationMillis = 300),
                        label = "workout_sets_progress",
                    )

                    FitCard {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "$doneSets/$totalSets séries concluídas",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Volume total: ${WorkoutCalculators.formatWeightKg(vol)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                FilterChip(
                                    selected = showRpeFields,
                                    onClick = { showRpeFields = !showRpeFields },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text("RPE/RIR") },
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedOverall },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                }

                itemsIndexed(session.exercises, key = { _, it -> it.id }) { exIdx, ex ->
                    val ref = ex.exerciseId?.let { state.lastRefsByExerciseId[it] }
                    val isSuperset = ex.supersetGroupId != null

                    FitCard(
                        borderColor = if (isSuperset) extras.supersetStripeColor else extras.cardBorderColor,
                        borderWidth = if (isSuperset) 1.5.dp else 1.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                        ) {
                            if (isSuperset) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .background(extras.supersetStripeColor),
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${exIdx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = ex.exerciseNameSnapshot,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isSuperset) {
                                                FitPillBadge(text = "Bi-set")
                                            }
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { editNotesExercise = ex },
                                            ) {
                                                Text(
                                                    text = "Descanso ${ex.restSec}s",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                            if (ref != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                                ) {
                                                    Text(
                                                        text = "Última: ${ref.setSummary}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row {
                                        ex.exerciseId?.let { eid ->
                                            val found = state.allExercises.firstOrNull { it.id == eid }
                                            if (found != null) {
                                                IconButton(
                                                    onClick = { swapTarget = ex to found },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = "Trocar exercício", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (found != null) {
                                                        quick3DExercise = found
                                                    } else {
                                                        onOpenExerciseDetail(eid)
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Outlined.Info, contentDescription = "Ver execução", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (ex.trackingTypeSnapshot == TrackingType.WEIGHT_REPS) {
                                            IconButton(
                                                onClick = {
                                                    val seedW = ex.sets.firstOrNull { !it.isCompleted }?.weightKg
                                                        ?: ex.sets.lastOrNull()?.weightKg
                                                    plateCalcTarget = ex to seedW
                                                },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Outlined.Calculate, contentDescription = "Calculadora de anilhas", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                onRequestNotificationPermissionIfNeeded()
                                                viewModel.startTimer(ex.restSec, ex.exerciseNameSnapshot)
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(Icons.Outlined.Timer, contentDescription = "Iniciar descanso", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.removeExercise(ex.id) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remover",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { editNotesExercise = ex },
                                ) {
                                    Text(
                                        text = if (ex.notes.isNotBlank()) ex.notes else "+ Adicionar nota ou ajustar descanso",
                                        style = if (ex.notes.isNotBlank()) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelSmall,
                                        color = if (ex.notes.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }

                                val suggestion = ex.exerciseId?.let { state.suggestionsByExerciseId[it] }
                                if (suggestion != null && ex.sets.any { !it.isCompleted }) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.TrendingUp,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    suggestion.labelPtBr,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    suggestion.reasonPtBr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { viewModel.applySuggestionToPendingSets(ex, suggestion) },
                                            ) {
                                                Text(
                                                    "Aplicar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Micro-cabeçalho alinhado das colunas de séries
                                SetColumnHeadersRow(trackingType = ex.trackingTypeSnapshot)

                                var workingIdx = 0
                                ex.sets.forEach { set ->
                                    val badge = if (set.setType == SetType.WORKING) {
                                        workingIdx += 1
                                        workingIdx.toString()
                                    } else {
                                        set.setType.shortCode
                                    }
                                    ActiveSetRow(
                                        badgeLabel = badge,
                                        set = set,
                                        trackingType = ex.trackingTypeSnapshot,
                                        showRpe = showRpeFields,
                                        quickWeightStepKg = state.preferences.quickWeightStepKg,
                                        livePrLabel = state.livePrLabelsBySetId[set.id],
                                        canCopyDown = set.weightKg != null && ex.sets.any { it.orderIndex > set.orderIndex && !it.isCompleted },
                                        onCopyWeightDown = { viewModel.copyWeightToNextSets(ex, set) },
                                        onCycleType = { viewModel.cycleSetType(set) },
                                        onUpdateSet = { updated -> viewModel.updateSet(updated) },
                                        onToggleComplete = {
                                            onRequestNotificationPermissionIfNeeded()
                                            viewModel.toggleSetCompleted(ex, set)
                                        },
                                        onDeleteSet = { viewModel.deleteSet(set.id) },
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (ex.trackingTypeSnapshot == TrackingType.WEIGHT_REPS) {
                                        OutlinedButton(
                                            onClick = { viewModel.addWarmupSets(ex) },
                                            shape = RoundedCornerShape(11.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(38.dp),
                                        ) {
                                            Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("+ Aquecimento", maxLines = 1)
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = { viewModel.addSet(ex) },
                                        shape = RoundedCornerShape(11.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp),
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Adicionar série", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                addAsSuperset = false
                                showPicker = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Exercício")
                        }
                        if (session.exercises.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    addAsSuperset = true
                                    showPicker = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                            ) {
                                Text("+ Bi-set com último", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showPicker) {
        ExercisePickerDialog(
            exercises = state.allExercises,
            onDismiss = { showPicker = false },
            onSelect = { ex ->
                viewModel.addExercise(ex, asSupersetWithLast = addAsSuperset)
                showPicker = false
            },
        )
    }

    editNotesExercise?.let { targetEx ->
        var nInput by remember(targetEx.id) { mutableStateOf(targetEx.notes) }
        var rInput by remember(targetEx.id) { mutableStateOf(targetEx.restSec.toString()) }
        AlertDialog(
            onDismissRequest = { editNotesExercise = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(targetEx.exerciseNameSnapshot) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nInput,
                        onValueChange = { nInput = it },
                        label = { Text("Anotação no exercício") },
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = rInput,
                        onValueChange = { rInput = it },
                        label = { Text("Descanso (segundos)") },
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateExerciseNotesAndRest(targetEx, nInput, rInput.toIntOrNull() ?: targetEx.restSec)
                        editNotesExercise = null
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editNotesExercise = null }) { Text("Cancelar") } },
        )
    }

    plateCalcTarget?.let { (targetEx, seedWeight) ->
        PlateCalculatorDialog(
            initialTargetWeightKg = seedWeight,
            onDismiss = { plateCalcTarget = null },
            onApplyTargetWeight = { achievedWeightKg ->
                viewModel.applyWeightToPendingSets(targetEx, achievedWeightKg)
                plateCalcTarget = null
            },
        )
    }

    if (showFinishDialog && session != null) {
        val completedCount = WorkoutCalculators.computeCompletedSetsCount(session)
        var updateBase by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (completedCount == 0) "Nenhuma série marcada" else "Finalizar treino") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (completedCount == 0) {
                        Text("Você ainda não marcou nenhuma série como concluída. Deseja descartar este treino ou continuar marcando?")
                    } else {
                        Text("$completedCount série(s) concluída(s) em ${WorkoutCalculators.formatDurationMmSs(state.elapsedSec)}.")
                        if (state.hasStructuralDiffFromTemplate) {
                            FilterChip(
                                selected = updateBase,
                                onClick = { updateBase = !updateBase },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text("Atualizar ficha base com os exercícios de hoje") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (completedCount == 0) {
                    Button(
                        onClick = {
                            showFinishDialog = false
                            viewModel.discardWorkout(onBack)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) { Text("Descartar treino") }
                } else {
                    Button(
                        onClick = {
                            showFinishDialog = false
                            viewModel.finishWorkout(updateBase, onFinishedNavigateToCheckin)
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Concluir e registrar foto") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Continuar treinando") }
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Descartar sessão?") },
            text = { Text("As séries marcadas nesta sessão serão removidas.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        viewModel.discardWorkout(onBack)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Descartar") }
            },
            dismissButton = { TextButton(onClick = { showDiscardDialog = false }) { Text("Cancelar") } },
        )
    }

    swapTarget?.let { (sessionEx, currentCatalogEx) ->
        SwapExerciseDialog(
            currentExercise = currentCatalogEx,
            allExercises = state.allExercises,
            onDismiss = { swapTarget = null },
            onSelect = { replacement ->
                viewModel.swapExercise(sessionEx, replacement)
                swapTarget = null
            },
        )
    }

    quick3DExercise?.let { targetEx ->
        ExerciseQuick3DModal(
            exercise = targetEx,
            onDismiss = { quick3DExercise = null },
            onOpenFullDetail = {
                val targetId = targetEx.id
                quick3DExercise = null
                onOpenExerciseDetail(targetId)
            },
        )
    }
}

@Composable
private fun TimerAdjustChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun SetColumnHeadersRow(trackingType: TrackingType) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "SÉRIE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(34.dp),
        )
        when (trackingType) {
            TrackingType.WEIGHT_REPS -> {
                Text(
                    text = "KG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "REPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
            TrackingType.BODYWEIGHT_REPS -> {
                Text(
                    text = "REPETIÇÕES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.5f),
                )
            }
            TrackingType.DURATION_ONLY -> {
                Text(
                    text = "TEMPO (S)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.2f),
                )
                Spacer(Modifier.width(34.dp))
            }
            TrackingType.DURATION_DISTANCE -> {
                Text(
                    text = "TEMPO (S)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "KM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            text = "OK",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(40.dp),
        )
        Spacer(Modifier.width(28.dp))
    }
}

@Composable
private fun CompactNumericCell(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    isCompleted: Boolean,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = if (isCompleted) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> MaterialTheme.colorScheme.primary
            isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        },
        label = "cell_border",
    )

    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(11.dp))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused },
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

private fun formatCleanDecimal(value: Double?): String =
    value?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()

@Composable
private fun ActiveSetRow(
    badgeLabel: String,
    set: SessionSet,
    trackingType: TrackingType,
    showRpe: Boolean,
    quickWeightStepKg: Double,
    livePrLabel: String?,
    canCopyDown: Boolean,
    onCopyWeightDown: () -> Unit,
    onCycleType: () -> Unit,
    onUpdateSet: (SessionSet) -> Unit,
    onToggleComplete: () -> Unit,
    onDeleteSet: () -> Unit,
) {
    val extras = LocalAbacatudoFitColors.current

    var weightText by remember(set.id) { mutableStateOf(formatCleanDecimal(set.weightKg)) }
    LaunchedEffect(set.id, set.weightKg) {
        if (weightText.replace(',', '.').toDoubleOrNull() != set.weightKg) {
            weightText = formatCleanDecimal(set.weightKg)
        }
    }

    var repsText by remember(set.id) { mutableStateOf(set.reps?.toString().orEmpty()) }
    LaunchedEffect(set.id, set.reps) {
        if (repsText.toIntOrNull() != set.reps) {
            repsText = set.reps?.toString().orEmpty()
        }
    }

    var durationText by remember(set.id) { mutableStateOf(set.durationSec?.toString().orEmpty()) }
    LaunchedEffect(set.id, set.durationSec) {
        if (durationText.toIntOrNull() != set.durationSec) {
            durationText = set.durationSec?.toString().orEmpty()
        }
    }

    var distText by remember(set.id) { mutableStateOf(formatCleanDecimal(set.distanceKm)) }
    LaunchedEffect(set.id, set.distanceKm) {
        if (distText.replace(',', '.').toDoubleOrNull() != set.distanceKm) {
            distText = formatCleanDecimal(set.distanceKm)
        }
    }

    var rpeText by remember(set.id) { mutableStateOf(formatCleanDecimal(set.effortValue)) }
    LaunchedEffect(set.id, set.effortValue) {
        if (rpeText.replace(',', '.').toDoubleOrNull() != set.effortValue) {
            rpeText = formatCleanDecimal(set.effortValue)
        }
    }

    var stopwatchRunning by remember(set.id) { mutableStateOf(false) }
    var stopwatchSec by remember(set.id) { mutableIntStateOf(set.durationSec ?: 0) }
    val latestSet by rememberUpdatedState(set)

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning) {
            delay(1000L)
            stopwatchSec += 1
            durationText = stopwatchSec.toString()
            onUpdateSet(latestSet.copy(durationSec = stopwatchSec))
        }
    }

    val badgeColor = when (set.setType) {
        SetType.WARMUP -> extras.warmupColor.copy(alpha = 0.2f) to extras.warmupColor
        SetType.DROPSET -> extras.dropsetColor.copy(alpha = 0.2f) to extras.dropsetColor
        SetType.FAILURE -> extras.failureColor.copy(alpha = 0.2f) to extras.failureColor
        SetType.WORKING -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowBg by animateColorAsState(
        targetValue = if (set.isCompleted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "set_row_bg",
    )

    val checkBg by animateColorAsState(
        targetValue = if (set.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        label = "set_check_bg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = badgeColor.first,
                modifier = Modifier
                    .width(34.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCycleType),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor.second,
                    )
                }
            }

            when (trackingType) {
                TrackingType.WEIGHT_REPS -> {
                    CompactNumericCell(
                        value = weightText,
                        onValueChange = { raw ->
                            weightText = raw
                            onUpdateSet(set.copy(weightKg = raw.replace(',', '.').toDoubleOrNull()))
                        },
                        placeholder = "–",
                        keyboardType = KeyboardType.Decimal,
                        isCompleted = set.isCompleted,
                        modifier = Modifier.weight(1f),
                    )
                    CompactNumericCell(
                        value = repsText,
                        onValueChange = { raw ->
                            repsText = raw
                            onUpdateSet(set.copy(reps = raw.toIntOrNull()))
                        },
                        placeholder = "–",
                        keyboardType = KeyboardType.Number,
                        isCompleted = set.isCompleted,
                        modifier = Modifier.weight(1f),
                    )
                }
                TrackingType.BODYWEIGHT_REPS -> {
                    CompactNumericCell(
                        value = repsText,
                        onValueChange = { raw ->
                            repsText = raw
                            onUpdateSet(set.copy(reps = raw.toIntOrNull()))
                        },
                        placeholder = "–",
                        keyboardType = KeyboardType.Number,
                        isCompleted = set.isCompleted,
                        modifier = Modifier.weight(1.5f),
                    )
                }
                TrackingType.DURATION_ONLY -> {
                    CompactNumericCell(
                        value = durationText,
                        onValueChange = { raw ->
                            durationText = raw
                            val sec = raw.toIntOrNull()
                            stopwatchSec = sec ?: 0
                            onUpdateSet(set.copy(durationSec = sec))
                        },
                        placeholder = "–",
                        keyboardType = KeyboardType.Number,
                        isCompleted = set.isCompleted,
                        modifier = Modifier.weight(1.2f),
                    )
                    IconButton(
                        onClick = { stopwatchRunning = !stopwatchRunning },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (stopwatchRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = "Cronômetro",
                            tint = if (stopwatchRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                TrackingType.DURATION_DISTANCE -> {
                    CompactNumericCell(
                        value = durationText,
                        onValueChange = { raw ->
                            durationText = raw
                            onUpdateSet(set.copy(durationSec = raw.toIntOrNull()))
                        },
                        placeholder = "–",
                        keyboardType = KeyboardType.Number,
                        isCompleted = set.isCompleted,
                        modifier = Modifier.weight(1f),
                    )
                    CompactNumericCell(
                        value = distText,
                        onValueChange = { raw ->
                            distText = raw
                            onUpdateSet(set.copy(distanceKm = raw.replace(',', '.').toDoubleOrNull()))
                        },
                        placeholder = "–",
                        keyboardType = KeyboardType.Decimal,
                        isCompleted = set.isCompleted,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(checkBg)
                    .clickable(onClick = onToggleComplete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Concluir série",
                    tint = if (set.isCompleted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(onClick = onDeleteSet, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Remover série",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (livePrLabel != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.padding(start = 40.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "PR! $livePrLabel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }

        if (trackingType == TrackingType.WEIGHT_REPS && !set.isCompleted) {
            val stepLabel = formatDecimalPtBr(quickWeightStepKg)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 40.dp),
            ) {
                TimerAdjustChip("-$stepLabel") {
                    val next = ((set.weightKg ?: 0.0) - quickWeightStepKg).coerceAtLeast(0.0)
                    val rounded = kotlin.math.round(next * 100.0) / 100.0
                    weightText = formatCleanDecimal(rounded)
                    onUpdateSet(set.copy(weightKg = rounded))
                }
                TimerAdjustChip("+$stepLabel") {
                    val next = ((set.weightKg ?: 0.0) + quickWeightStepKg).coerceAtLeast(0.0)
                    val rounded = kotlin.math.round(next * 100.0) / 100.0
                    weightText = formatCleanDecimal(rounded)
                    onUpdateSet(set.copy(weightKg = rounded))
                }
                if (canCopyDown) {
                    Surface(
                        onClick = onCopyWeightDown,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Copiar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        if (showRpe) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 40.dp),
            ) {
                val curType = set.effortType ?: EffortType.RPE
                FilterChip(
                    selected = set.effortType == EffortType.RPE,
                    onClick = {
                        val next = if (curType == EffortType.RPE) EffortType.RIR else EffortType.RPE
                        onUpdateSet(set.copy(effortType = next))
                    },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text(curType.labelPtBr) },
                )
                CompactNumericCell(
                    value = rpeText,
                    onValueChange = { raw ->
                        rpeText = raw
                        val v = raw.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 10.0)
                        onUpdateSet(set.copy(effortType = if (v != null) curType else null, effortValue = v))
                    },
                    placeholder = "0-10",
                    keyboardType = KeyboardType.Decimal,
                    isCompleted = set.isCompleted,
                    modifier = Modifier.width(86.dp),
                )
            }
        }
    }
}
