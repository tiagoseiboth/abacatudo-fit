package com.abacatudo.fit.ui.screens.treinar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutTemplate
import com.abacatudo.fit.ui.components.FitCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class TemplateEditorUiState(
    val templateId: String = "tpl_${UUID.randomUUID()}",
    val name: String = "",
    val description: String = "",
    val category: WorkoutCategory = WorkoutCategory.STRENGTH,
    val items: List<TemplateExerciseItem> = emptyList(),
    val allExercises: List<Exercise> = emptyList(),
)

class TemplateEditorViewModel(
    private val templateIdArg: String?,
    private val workoutRepository: WorkoutRepository,
    private val exerciseRepository: ExerciseRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TemplateEditorUiState())
    val state: StateFlow<TemplateEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val exercises = exerciseRepository.getAllActiveOnce()
            val existing = templateIdArg?.let { id ->
                workoutRepository.templatesFlow.first().firstOrNull { it.id == id }
            }
            _state.value = if (existing != null) {
                TemplateEditorUiState(
                    templateId = existing.id,
                    name = existing.name,
                    description = existing.description,
                    category = existing.defaultCategory,
                    items = existing.exercises,
                    allExercises = exercises,
                )
            } else {
                TemplateEditorUiState(allExercises = exercises)
            }
        }
    }

    fun updateMeta(name: String? = null, description: String? = null, category: WorkoutCategory? = null) {
        _state.update {
            it.copy(
                name = name ?: it.name,
                description = description ?: it.description,
                category = category ?: it.category,
            )
        }
    }

    fun addExercise(exercise: Exercise) {
        _state.update { cur ->
            val next = TemplateExerciseItem(
                id = "te_${UUID.randomUUID()}",
                templateId = cur.templateId,
                exerciseId = exercise.id,
                orderIndex = cur.items.size,
                targetSetsCount = 3,
                targetRepsLabel = "8-12",
                restSec = exercise.defaultRestSec,
            )
            cur.copy(items = cur.items + next)
        }
    }

    fun updateItem(index: Int, transform: (TemplateExerciseItem) -> TemplateExerciseItem) {
        _state.update { cur ->
            val mutable = cur.items.toMutableList()
            if (index in mutable.indices) {
                mutable[index] = transform(mutable[index])
            }
            cur.copy(items = mutable)
        }
    }

    fun moveItem(index: Int, delta: Int) {
        _state.update { cur ->
            val target = index + delta
            if (index !in cur.items.indices || target !in cur.items.indices) return@update cur
            val mutable = cur.items.toMutableList()
            val moved = mutable.removeAt(index)
            mutable.add(target, moved)
            cur.copy(items = mutable.mapIndexed { i, it -> it.copy(orderIndex = i) })
        }
    }

    fun toggleSupersetWithPrevious(index: Int) {
        _state.update { cur ->
            if (index <= 0 || index >= cur.items.size) return@update cur
            val mutable = cur.items.toMutableList()
            val prev = mutable[index - 1]
            val curr = mutable[index]
            if (curr.supersetGroupId != null && curr.supersetGroupId == prev.supersetGroupId) {
                mutable[index] = curr.copy(supersetGroupId = null)
            } else {
                val group = prev.supersetGroupId ?: "ss_${UUID.randomUUID().toString().take(6)}"
                mutable[index - 1] = prev.copy(supersetGroupId = group)
                mutable[index] = curr.copy(supersetGroupId = group)
            }
            cur.copy(items = mutable)
        }
    }

    fun removeItem(index: Int) {
        _state.update { cur ->
            val mutable = cur.items.toMutableList()
            if (index in mutable.indices) mutable.removeAt(index)
            cur.copy(items = mutable.mapIndexed { i, it -> it.copy(orderIndex = i) })
        }
    }

    fun save(onSaved: () -> Unit) {
        val cur = _state.value
        val cleanName = cur.name.trim().ifBlank { "Treino personalizado" }
        viewModelScope.launch {
            workoutRepository.saveTemplate(
                WorkoutTemplate(
                    id = cur.templateId,
                    name = cleanName,
                    description = cur.description.trim(),
                    defaultCategory = cur.category,
                    exercises = cur.items.mapIndexed { idx, it -> it.copy(orderIndex = idx) },
                ),
            )
            onSaved()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TemplateEditorScreen(
    viewModel: TemplateEditorViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val exercisesMap = remember(state.allExercises) { state.allExercises.associateBy { it.id } }
    var showPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.name.isBlank()) "Nova ficha" else "Editar ficha") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.save(onBack) }) {
                        Text("Salvar", fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { viewModel.updateMeta(name = it) },
                    label = { Text("Nome da ficha (ex.: Treino A - Peito)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = state.description,
                    onValueChange = { viewModel.updateMeta(description = it) },
                    label = { Text("Observações da ficha (opcional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorkoutCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.category == cat,
                            onClick = { viewModel.updateMeta(category = cat) },
                            label = { Text(cat.labelPtBr) },
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = { showPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Adicionar exercício")
                }
            }

            itemsIndexed(state.items, key = { _, it -> it.id }) { idx, item ->
                val ex = exercisesMap[item.exerciseId]
                FitCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex?.name ?: "Exercício", style = MaterialTheme.typography.titleSmall)
                                if (item.supersetGroupId != null) {
                                    Text("Bi-set / Superset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row {
                                if (idx > 0) {
                                    IconButton(onClick = { viewModel.toggleSupersetWithPrevious(idx) }) {
                                        Icon(Icons.Outlined.Link, contentDescription = "Unir em Bi-set com anterior")
                                    }
                                    IconButton(onClick = { viewModel.moveItem(idx, -1) }) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "Subir")
                                    }
                                }
                                if (idx < state.items.lastIndex) {
                                    IconButton(onClick = { viewModel.moveItem(idx, 1) }) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "Descer")
                                    }
                                }
                                IconButton(onClick = { viewModel.removeItem(idx) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = item.targetSetsCount.toString(),
                                onValueChange = { v ->
                                    v.toIntOrNull()?.let { n -> viewModel.updateItem(idx) { it.copy(targetSetsCount = n.coerceIn(1, 20)) } }
                                },
                                label = { Text("Séries") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = item.targetRepsLabel,
                                onValueChange = { v -> viewModel.updateItem(idx) { it.copy(targetRepsLabel = v) } },
                                label = { Text("Alvo (reps/tempo)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f),
                            )
                            OutlinedTextField(
                                value = item.restSec.toString(),
                                onValueChange = { v ->
                                    v.toIntOrNull()?.let { s -> viewModel.updateItem(idx) { it.copy(restSec = s.coerceIn(10, 600)) } }
                                },
                                label = { Text("Desc. (s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        ExercisePickerDialog(
            exercises = state.allExercises,
            onDismiss = { showPicker = false },
            onSelect = { ex ->
                viewModel.addExercise(ex)
                showPicker = false
            },
        )
    }
}

@Composable
fun ExercisePickerDialog(
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSelect: (Exercise) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(exercises, query) {
        val norm = WorkoutCalculators.normalizeSearchText(query)
        if (norm.isBlank()) exercises else exercises.filter {
            WorkoutCalculators.normalizeSearchText(it.name).contains(norm) ||
                WorkoutCalculators.normalizeSearchText(it.primaryMuscle.labelPtBr).contains(norm)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher exercício") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar por nome ou músculo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered.size.coerceAtMost(40)) { idx ->
                        val ex = filtered[idx]
                        OutlinedButton(
                            onClick = { onSelect(ex) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(ex.name, fontWeight = FontWeight.SemiBold)
                                Text("${ex.primaryMuscle.labelPtBr} • ${ex.equipment}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
