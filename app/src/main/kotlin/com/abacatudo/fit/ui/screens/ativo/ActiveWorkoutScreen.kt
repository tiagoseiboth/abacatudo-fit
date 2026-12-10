package com.abacatudo.fit.ui.screens.ativo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.EffortType
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.screens.treinar.ExercisePickerDialog
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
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
    var addAsSuperset by remember { mutableStateOf(false) }
    var showRpeFields by remember(state.preferences.showRpeColumnDefault) {
        mutableStateOf(state.preferences.showRpeColumnDefault)
    }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var editNotesExercise by remember { mutableStateOf<SessionExercise?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(session?.title ?: "Treino", maxLines = 1)
                        Text(
                            text = "Tempo: ${WorkoutCalculators.formatDurationMmSs(state.elapsedSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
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
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text("Finalizar")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (session == null) {
            Column(modifier = Modifier.padding(innerPadding).padding(16.dp)) {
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = WorkoutCalculators.formatDurationMmSs(state.timerState.remainingSec),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (state.timerState.exerciseName.isNotBlank()) {
                                    Text(state.timerState.exerciseName, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { viewModel.adjustTimer(-15) }) { Text("-15s") }
                            TextButton(onClick = { viewModel.adjustTimer(30) }) { Text("+30s") }
                            TextButton(onClick = viewModel::skipTimer) { Text("Pular") }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val doneSets = WorkoutCalculators.computeCompletedSetsCount(session)
                        val vol = WorkoutCalculators.computeSessionVolumeKg(session)
                        Text(
                            text = "$doneSets série(s) • ${WorkoutCalculators.formatWeightKg(vol)} total",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilterChip(
                            selected = showRpeFields,
                            onClick = { showRpeFields = !showRpeFields },
                            label = { Text("RPE/RIR") },
                        )
                    }
                }

                itemsIndexed(session.exercises, key = { _, it -> it.id }) { exIdx, ex ->
                    val ref = ex.exerciseId?.let { state.lastRefsByExerciseId[it] }
                    val isSuperset = ex.supersetGroupId != null

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (isSuperset) 1.5.dp else 1.dp,
                            color = if (isSuperset) extras.supersetStripeColor else extras.cardBorderColor,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isSuperset) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    text = "Bi-set",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${exIdx + 1}. ${ex.exerciseNameSnapshot}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            append("Descanso: ${ex.restSec}s")
                                            if (ref != null) append(" • Última: ${ref.setSummary}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row {
                                    ex.exerciseId?.let { eid ->
                                        IconButton(onClick = { onOpenExerciseDetail(eid) }) {
                                            Icon(Icons.Outlined.Info, contentDescription = "Ver execução", modifier = Modifier.size(19.dp))
                                        }
                                    }
                                    IconButton(onClick = {
                                        onRequestNotificationPermissionIfNeeded()
                                        viewModel.startTimer(ex.restSec, ex.exerciseNameSnapshot)
                                    }) {
                                        Icon(Icons.Outlined.Timer, contentDescription = "Iniciar descanso", modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = { viewModel.removeExercise(ex.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }

                            if (ex.notes.isNotBlank()) {
                                Text(
                                    text = ex.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { editNotesExercise = ex },
                                )
                            } else {
                                Text(
                                    text = "+ Nota / descanso",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable { editNotesExercise = ex },
                                )
                            }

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
                                    onCycleType = { viewModel.cycleSetType(set) },
                                    onUpdateSet = { updated -> viewModel.updateSet(updated) },
                                    onToggleComplete = {
                                        onRequestNotificationPermissionIfNeeded()
                                        viewModel.toggleSetCompleted(ex, set)
                                    },
                                    onDeleteSet = { viewModel.deleteSet(set.id) },
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.addSet(ex) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Adicionar série")
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                addAsSuperset = false
                                showPicker = true
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Exercício")
                        }
                        if (session.exercises.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    addAsSuperset = true
                                    showPicker = true
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("+ Bi-set com último")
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
            title = { Text(targetEx.exerciseNameSnapshot) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nInput,
                        onValueChange = { nInput = it },
                        label = { Text("Anotação no exercício") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = rInput,
                        onValueChange = { rInput = it },
                        label = { Text("Descanso (segundos)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateExerciseNotesAndRest(targetEx, nInput, rInput.toIntOrNull() ?: targetEx.restSec)
                    editNotesExercise = null
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editNotesExercise = null }) { Text("Cancelar") } },
        )
    }

    if (showFinishDialog && session != null) {
        val completedCount = WorkoutCalculators.computeCompletedSetsCount(session)
        var updateBase by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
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
                                label = { Text("Atualizar ficha base com os exercícios de hoje") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (completedCount == 0) {
                    Button(onClick = {
                        showFinishDialog = false
                        viewModel.discardWorkout(onBack)
                    }) { Text("Descartar treino") }
                } else {
                    Button(onClick = {
                        showFinishDialog = false
                        viewModel.finishWorkout(updateBase, onFinishedNavigateToCheckin)
                    }) { Text("Concluir e registrar foto") }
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
            title = { Text("Descartar sessão?") },
            text = { Text("As séries marcadas nesta sessão serão removidas.") },
            confirmButton = {
                Button(onClick = {
                    showDiscardDialog = false
                    viewModel.discardWorkout(onBack)
                }) { Text("Descartar") }
            },
            dismissButton = { TextButton(onClick = { showDiscardDialog = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ActiveSetRow(
    badgeLabel: String,
    set: SessionSet,
    trackingType: TrackingType,
    showRpe: Boolean,
    onCycleType: () -> Unit,
    onUpdateSet: (SessionSet) -> Unit,
    onToggleComplete: () -> Unit,
    onDeleteSet: () -> Unit,
) {
    val extras = LocalAbacatudoFitColors.current
    var weightText by remember(set.id, set.weightKg) {
        mutableStateOf(set.weightKg?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty())
    }
    var repsText by remember(set.id, set.reps) { mutableStateOf(set.reps?.toString().orEmpty()) }
    var durationText by remember(set.id, set.durationSec) { mutableStateOf(set.durationSec?.toString().orEmpty()) }
    var distText by remember(set.id, set.distanceKm) { mutableStateOf(set.distanceKm?.toString().orEmpty()) }
    var rpeText by remember(set.id, set.effortValue) { mutableStateOf(set.effortValue?.toString().orEmpty()) }
    var stopwatchRunning by remember(set.id) { mutableStateOf(false) }
    var stopwatchSec by remember(set.id) { mutableIntStateOf(0) }

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning) {
            delay(1000L)
            stopwatchSec += 1
            durationText = stopwatchSec.toString()
            onUpdateSet(set.copy(durationSec = stopwatchSec))
        }
    }

    val badgeColor = when (set.setType) {
        SetType.WARMUP -> extras.warmupColor.copy(alpha = 0.2f) to extras.warmupColor
        SetType.DROPSET -> extras.dropsetColor.copy(alpha = 0.2f) to extras.dropsetColor
        SetType.FAILURE -> extras.failureColor.copy(alpha = 0.2f) to extras.failureColor
        SetType.WORKING -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowBg = if (set.isCompleted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.first,
                modifier = Modifier.clickable(onClick = onCycleType),
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor.second,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            when (trackingType) {
                TrackingType.WEIGHT_REPS -> {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw ->
                            weightText = raw
                            onUpdateSet(set.copy(weightKg = raw.replace(',', '.').toDoubleOrNull()))
                        },
                        label = { Text("kg") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            repsText = raw
                            onUpdateSet(set.copy(reps = raw.toIntOrNull()))
                        },
                        label = { Text("Reps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                TrackingType.BODYWEIGHT_REPS -> {
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            repsText = raw
                            onUpdateSet(set.copy(reps = raw.toIntOrNull()))
                        },
                        label = { Text("Repetições") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.5f),
                    )
                }
                TrackingType.DURATION_ONLY -> {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { raw ->
                            durationText = raw
                            onUpdateSet(set.copy(durationSec = raw.toIntOrNull()))
                        },
                        label = { Text("Seg") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                    IconButton(onClick = { stopwatchRunning = !stopwatchRunning }) {
                        Icon(
                            imageVector = if (stopwatchRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = "Cronômetro",
                        )
                    }
                }
                TrackingType.DURATION_DISTANCE -> {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { raw ->
                            durationText = raw
                            onUpdateSet(set.copy(durationSec = raw.toIntOrNull()))
                        },
                        label = { Text("Seg") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = distText,
                        onValueChange = { raw ->
                            distText = raw
                            onUpdateSet(set.copy(distanceKm = raw.replace(',', '.').toDoubleOrNull()))
                        },
                        label = { Text("km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (set.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    )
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
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover série", modifier = Modifier.size(16.dp))
            }
        }

        if (showRpe) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 34.dp),
            ) {
                val curType = set.effortType ?: EffortType.RPE
                FilterChip(
                    selected = set.effortType == EffortType.RPE,
                    onClick = {
                        val next = if (curType == EffortType.RPE) EffortType.RIR else EffortType.RPE
                        onUpdateSet(set.copy(effortType = next))
                    },
                    label = { Text(curType.labelPtBr) },
                )
                OutlinedTextField(
                    value = rpeText,
                    onValueChange = { raw ->
                        rpeText = raw
                        val v = raw.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 10.0)
                        onUpdateSet(set.copy(effortType = if (v != null) curType else null, effortValue = v))
                    },
                    label = { Text("0-10") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.width(96.dp),
                )
            }
        }
    }
}
