package com.abacatudo.fit.ui.screens.exercicios

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.abacatudo.fit.ui.components.FitEmptyStateCard
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.muscleGroupIcon
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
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
    val favoritesOnly: Boolean = false,
)

class ExerciciosViewModel(
    private val exerciseRepository: ExerciseRepository,
    workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val muscleFilterFlow = MutableStateFlow<MuscleGroup?>(null)
    private val favoritesOnlyFlow = MutableStateFlow(false)

    val uiState: StateFlow<ExerciciosUiState> = combine(
        exerciseRepository.exercisesFlow,
        exerciseRepository.mediaFlow,
        workoutRepository.sessionsFlow,
        queryFlow,
        combine(muscleFilterFlow, favoritesOnlyFlow) { m, f -> m to f },
    ) { exercises, media, sessions, q, muscleAndFav ->
        val (muscle, favOnly) = muscleAndFav
        val norm = WorkoutCalculators.normalizeSearchText(q)
        val filtered = exercises.filter { ex ->
            val matchFav = !favOnly || ex.isFavorite
            val matchMuscle = muscle == null || ex.primaryMuscle == muscle
            val matchQuery = norm.isBlank() ||
                WorkoutCalculators.normalizeSearchText(ex.name).contains(norm) ||
                WorkoutCalculators.normalizeSearchText(ex.equipment).contains(norm)
            matchFav && matchMuscle && matchQuery
        }.sortedWith(compareByDescending<Exercise> { it.isFavorite }.thenBy { it.name.lowercase() })
        ExerciciosUiState(
            exercises = filtered,
            mediaByExercise = media.groupBy { it.exerciseId },
            prsByExercise = WorkoutCalculators.computeExercisePrs(sessions),
            sessions = sessions,
            query = q,
            selectedMuscle = muscle,
            favoritesOnly = favOnly,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExerciciosUiState())

    fun setQuery(q: String) {
        queryFlow.value = q
    }

    fun selectMuscle(group: MuscleGroup?) {
        muscleFilterFlow.value = if (muscleFilterFlow.value == group) null else group
    }

    fun toggleFavoritesOnly() {
        favoritesOnlyFlow.value = !favoritesOnlyFlow.value
    }

    fun toggleFavorite(exercise: Exercise) {
        viewModelScope.launch {
            exerciseRepository.setExerciseFavorite(exercise.id, !exercise.isFavorite)
        }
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
    val extras = LocalAbacatudoFitColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
            ) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Exercícios",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                FitPillBadge(text = state.exercises.size.toString())
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text("Buscar exercício ou equipamento") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotBlank()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Limpar busca")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = extras.cardBorderColor,
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = state.favoritesOnly,
                        onClick = viewModel::toggleFavoritesOnly,
                        shape = RoundedCornerShape(999.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = if (state.favoritesOnly) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("Favoritos") },
                    )
                }
                item {
                    FilterChip(
                        selected = state.selectedMuscle == null && !state.favoritesOnly,
                        onClick = {
                            viewModel.selectMuscle(null)
                            if (state.favoritesOnly) viewModel.toggleFavoritesOnly()
                        },
                        shape = RoundedCornerShape(999.dp),
                        label = { Text("Todos") },
                    )
                }
                items(MuscleGroup.entries) { mg ->
                    FilterChip(
                        selected = state.selectedMuscle == mg,
                        onClick = { viewModel.selectMuscle(mg) },
                        shape = RoundedCornerShape(999.dp),
                        label = { Text(mg.labelPtBr) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.exercises.isEmpty()) {
                    item {
                        val hasFilter = state.query.isNotBlank() || state.selectedMuscle != null || state.favoritesOnly
                        FitEmptyStateCard(
                            icon = Icons.Outlined.Search,
                            title = "Nenhum exercício encontrado",
                            description = if (hasFilter) {
                                "Nenhum exercício corresponde aos filtros atuais."
                            } else {
                                "Toque no botão + para adicionar um exercício personalizado."
                            },
                            actionLabel = if (hasFilter) "Limpar filtros" else null,
                            onAction = if (hasFilter) {
                                {
                                    viewModel.setQuery("")
                                    if (state.selectedMuscle != null) viewModel.selectMuscle(null)
                                    if (state.favoritesOnly) viewModel.toggleFavoritesOnly()
                                }
                            } else {
                                null
                            },
                        )
                    }
                } else {
                    items(state.exercises, key = { it.id }) { ex ->
                        val pr = state.prsByExercise[ex.id]
                        FitCard(onClick = { onOpenExercise(ex.id) }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = muscleGroupIcon(ex.primaryMuscle),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ex.primaryMuscle.labelPtBr} • ${ex.equipment}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    pr?.maxWeightKg?.let { maxW ->
                                        FitPillBadge(text = "PR ${WorkoutCalculators.formatWeightKg(maxW)}")
                                    }
                                    if (ex.isCustom) {
                                        FitPillBadge(
                                            text = "Custom",
                                            containerColor = extras.pitAccentColor.copy(alpha = 0.16f),
                                            contentColor = extras.pitAccentColor,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleFavorite(ex) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (ex.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                            contentDescription = if (ex.isFavorite) "Remover dos favoritos" else "Favoritar",
                                            tint = if (ex.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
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
        shape = RoundedCornerShape(24.dp),
        title = { Text("Novo exercício") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MuscleGroup.entries) { mg ->
                        FilterChip(
                            selected = muscle == mg,
                            onClick = { muscle = mg },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(mg.labelPtBr) },
                        )
                    }
                }
                OutlinedTextField(
                    value = equipment,
                    onValueChange = { equipment = it },
                    label = { Text("Equipamento") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackingType.entries) { tt ->
                        FilterChip(
                            selected = trackingType == tt,
                            onClick = { trackingType = tt },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(tt.labelPtBr) },
                        )
                    }
                }
                OutlinedTextField(
                    value = restStr,
                    onValueChange = { restStr = it },
                    label = { Text("Descanso padrão (s)") },
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Como executar (opcional)") },
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, muscle, equipment, trackingType, instructions, restStr.toIntOrNull() ?: 90) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
