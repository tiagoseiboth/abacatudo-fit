package com.abacatudo.fit.ui.screens.exercicios

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.ExerciseMedia
import com.abacatudo.fit.domain.model.ExercisePrSummary
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.ViewPairType
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.ui.components.FitCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class ExerciciosUiState(
    val exercises: List<Exercise> = emptyList(),
    val mediaByExercise: Map<String, List<ExerciseMedia>> = emptyMap(),
    val prsByExercise: Map<String, ExercisePrSummary> = emptyMap(),
    val sessions: List<WorkoutSession> = emptyList(),
    val query: String = "",
    val selectedMuscle: MuscleGroup? = null,
)

class ExerciciosViewModel(
    private val exerciseRepository: ExerciseRepository,
    workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val muscleFilterFlow = MutableStateFlow<MuscleGroup?>(null)

    val uiState: StateFlow<ExerciciosUiState> = combine(
        exerciseRepository.exercisesFlow,
        exerciseRepository.mediaFlow,
        workoutRepository.sessionsFlow,
        queryFlow,
        muscleFilterFlow,
    ) { exercises, media, sessions, q, muscle ->
        val norm = WorkoutCalculators.normalizeSearchText(q)
        val filtered = exercises.filter { ex ->
            val matchMuscle = muscle == null || ex.primaryMuscle == muscle
            val matchQuery = norm.isBlank() ||
                WorkoutCalculators.normalizeSearchText(ex.name).contains(norm) ||
                WorkoutCalculators.normalizeSearchText(ex.equipment).contains(norm)
            matchMuscle && matchQuery
        }
        ExerciciosUiState(
            exercises = filtered,
            mediaByExercise = media.groupBy { it.exerciseId },
            prsByExercise = WorkoutCalculators.computeExercisePrs(sessions),
            sessions = sessions,
            query = q,
            selectedMuscle = muscle,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExerciciosUiState())

    fun setQuery(q: String) {
        queryFlow.value = q
    }

    fun selectMuscle(group: MuscleGroup?) {
        muscleFilterFlow.value = if (muscleFilterFlow.value == group) null else group
    }

    fun createCustomExercise(
        name: String,
        muscle: MuscleGroup,
        equipment: String,
        trackingType: TrackingType,
        instructions: String,
        restSec: Int,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = "custom_${UUID.randomUUID()}"
            val slug = WorkoutCalculators.normalizeSearchText(name).replace(Regex("[^a-z0-9]+"), "_") + "_${id.takeLast(5)}"
            exerciseRepository.saveExercise(
                Exercise(
                    id = id,
                    slug = slug,
                    name = name.trim(),
                    primaryMuscle = muscle,
                    equipment = equipment.ifBlank { "Livre" },
                    trackingType = trackingType,
                    illustrationKey = if (muscle == MuscleGroup.MOBILITY) "cat_cow" else "squat",
                    viewPairType = ViewPairType.LATERAL_FRONT,
                    instructionsText = instructions.trim().ifBlank { "Exercício personalizado." },
                    defaultRestSec = restSec.coerceIn(10, 600),
                    isCustom = true,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }
}

@Composable
fun ExerciciosScreen(
    viewModel: ExerciciosViewModel,
    onOpenExercise: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "Criar exercício")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Catálogo de Exercícios (${state.exercises.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 14.dp),
            )

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                label = { Text("Buscar exercício ou equipamento") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedMuscle == null,
                        onClick = { viewModel.selectMuscle(null) },
                        label = { Text("Todos") },
                    )
                }
                items(MuscleGroup.entries) { mg ->
                    FilterChip(
                        selected = state.selectedMuscle == mg,
                        onClick = { viewModel.selectMuscle(mg) },
                        label = { Text(mg.labelPtBr) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.exercises, key = { it.id }) { ex ->
                    val pr = state.prsByExercise[ex.id]
                    FitCard(onClick = { onOpenExercise(ex.id) }) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${ex.primaryMuscle.labelPtBr} • ${ex.equipment}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                pr?.maxWeightKg?.let { maxW ->
                                    Text(
                                        text = "PR: ${WorkoutCalculators.formatWeightKg(maxW)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (ex.isCustom) {
                                Text("Personalizado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCustomExerciseDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, muscle, equip, type, instr, rest ->
                viewModel.createCustomExercise(name, muscle, equip, type, instr, rest)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun CreateCustomExerciseDialog(
    onDismiss: () -> Unit,
    onSave: (String, MuscleGroup, String, TrackingType, String, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by remember { mutableStateOf("") }
    var trackingType by remember { mutableStateOf(TrackingType.WEIGHT_REPS) }
    var instructions by remember { mutableStateOf("") }
    var restStr by remember { mutableStateOf("90") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo exercício") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MuscleGroup.entries) { mg ->
                        FilterChip(selected = muscle == mg, onClick = { muscle = mg }, label = { Text(mg.labelPtBr) })
                    }
                }
                OutlinedTextField(value = equipment, onValueChange = { equipment = it }, label = { Text("Equipamento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackingType.entries) { tt ->
                        FilterChip(selected = trackingType == tt, onClick = { trackingType = tt }, label = { Text(tt.labelPtBr) })
                    }
                }
                OutlinedTextField(
                    value = restStr,
                    onValueChange = { restStr = it },
                    label = { Text("Descanso padrão (s)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Como executar (opcional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, muscle, equipment, trackingType, instructions, restStr.toIntOrNull() ?: 90) },
                enabled = name.isNotBlank(),
            ) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
