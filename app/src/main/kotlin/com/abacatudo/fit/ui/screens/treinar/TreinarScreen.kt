package com.abacatudo.fit.ui.screens.treinar

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.data.transfer.TemplateTransferSerializer
import com.abacatudo.fit.domain.catalog.StarterWorkoutTemplates
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.domain.model.WorkoutTemplate
import com.abacatudo.fit.ui.components.FitCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class TreinarUiState(
    val templates: List<WorkoutTemplate> = emptyList(),
    val exercisesById: Map<String, Exercise> = emptyMap(),
    val activeSession: WorkoutSession? = null,
    val feedbackMessage: String? = null,
)

class TreinarViewModel(
    private val workoutRepository: WorkoutRepository,
    private val exerciseRepository: ExerciseRepository,
) : ViewModel() {

    private val feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TreinarUiState> = combine(
        workoutRepository.templatesFlow,
        exerciseRepository.exercisesFlow,
        workoutRepository.sessionsFlow,
        feedback,
    ) { templates, exercises, sessions, msg ->
        TreinarUiState(
            templates = templates,
            exercisesById = exercises.associateBy { it.id },
            activeSession = sessions.firstOrNull { it.finishedAtEpochMs == null },
            feedbackMessage = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TreinarUiState())

    fun startFromTemplate(template: WorkoutTemplate, onStarted: (String) -> Unit) {
        viewModelScope.launch {
            val session = workoutRepository.startSessionFromTemplate(template)
            onStarted(session.id)
        }
    }

    fun startFreeWorkout(onStarted: (String) -> Unit) {
        viewModelScope.launch {
            val session = workoutRepository.startFreeSession()
            onStarted(session.id)
        }
    }

    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            workoutRepository.deleteTemplate(templateId)
            feedback.value = "Ficha excluída."
        }
    }

    fun installStarterPreset(preset: StarterWorkoutTemplates.StarterPreset) {
        viewModelScope.launch {
            val tpl = StarterWorkoutTemplates.instantiate(preset, System.currentTimeMillis())
            workoutRepository.saveTemplate(tpl)
            feedback.value = "Ficha \"${tpl.name}\" adicionada!"
        }
    }

    fun importTemplateJson(rawJson: String) {
        viewModelScope.launch {
            val existing = exerciseRepository.getAllActiveOnce()
            val parsed = TemplateTransferSerializer.importFromJson(rawJson, existing)
            parsed.onSuccess { plan ->
                plan.missingExercisesToCreate.forEach { exerciseRepository.saveExercise(it) }
                workoutRepository.saveTemplate(plan.template)
                val extraMsg = if (plan.missingExercisesToCreate.isNotEmpty()) {
                    " (${plan.missingExercisesToCreate.size} exercício(s) criado(s))"
                } else {
                    ""
                }
                feedback.value = "Ficha \"${plan.template.name}\" importada$extraMsg!"
            }.onFailure { err ->
                feedback.value = err.message ?: "Não foi possível importar a ficha."
            }
        }
    }

    fun clearFeedback() {
        feedback.value = null
    }
}

@Composable
fun TreinarScreen(
    viewModel: TreinarViewModel,
    onCreateTemplate: () -> Unit,
    onEditTemplate: (String) -> Unit,
    onOpenActiveSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var showImportDialog by remember { mutableStateOf(false) }
    var showStarterPresetsDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var shareTarget by remember { mutableStateOf<WorkoutTemplate?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
                if (text != null) {
                    viewModel.importTemplateJson(text)
                    showImportDialog = false
                }
            }
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Abacatudo Fit",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Escolha uma ficha ou inicie um treino livre",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.activeSession?.let { active ->
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Treino em andamento", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(active.title, style = MaterialTheme.typography.titleMedium)
                            }
                            Button(onClick = { onOpenActiveSession(active.id) }) {
                                Text("Retomar")
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.startFreeWorkout(onOpenActiveSession) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Treino livre")
                    }
                    OutlinedButton(
                        onClick = onCreateTemplate,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Nova ficha")
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Importar ficha")
                    }
                    OutlinedButton(
                        onClick = { showStarterPresetsDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Modelos A/B/C")
                    }
                }
            }

            item {
                Text(
                    text = "Minhas fichas (${state.templates.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (state.templates.isEmpty()) {
                item {
                    FitCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Nenhuma ficha criada ainda", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Toque em \"Nova ficha\", importe a ficha de um amigo ou carregue um modelo pronto (A/B/C ou Mobilidade).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(state.templates, key = { it.id }) { tpl ->
                    FitCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${tpl.defaultCategory.labelPtBr} • ${tpl.exercises.size} exercício(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row {
                                    IconButton(onClick = { shareTarget = tpl }) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Compartilhar ficha")
                                    }
                                    IconButton(onClick = { onEditTemplate(tpl.id) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Editar ficha")
                                    }
                                    IconButton(onClick = { viewModel.deleteTemplate(tpl.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            if (tpl.description.isNotBlank()) {
                                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val previewNames = tpl.exercises.take(4).mapNotNull { state.exercisesById[it.exerciseId]?.name }
                            if (previewNames.isNotEmpty()) {
                                Text(
                                    text = previewNames.joinToString(" • ") + if (tpl.exercises.size > 4) "…" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { viewModel.startFromTemplate(tpl, onOpenActiveSession) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.activeSession != null) "Ir para treino ativo" else "Iniciar treino")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importar ficha de treino") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Escolher arquivo .abafit-treino.json")
                    }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        label = { Text("Ou cole o JSON da ficha aqui") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importTemplateJson(importText)
                        importText = ""
                        showImportDialog = false
                    },
                    enabled = importText.isNotBlank(),
                ) { Text("Importar") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showStarterPresetsDialog) {
        AlertDialog(
            onDismissRequest = { showStarterPresetsDialog = false },
            title = { Text("Modelos de ficha prontos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StarterWorkoutTemplates.presets.forEach { preset ->
                        FitCard(onClick = {
                            viewModel.installStarterPreset(preset)
                            showStarterPresetsDialog = false
                        }) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                Text(preset.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStarterPresetsDialog = false }) { Text("Fechar") } },
        )
    }

    shareTarget?.let { tpl ->
        AlertDialog(
            onDismissRequest = { shareTarget = null },
            title = { Text("Compartilhar \"${tpl.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val jsonStr = TemplateTransferSerializer.exportToJson(tpl, state.exercisesById)
                            val dir = File(context.cacheDir, "shared_templates").apply { mkdirs() }
                            val file = File(dir, "ficha_${tpl.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.abafit-treino.json")
                            file.writeText(jsonStr, Charsets.UTF_8)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Enviar ficha"))
                            shareTarget = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Enviar arquivo .abafit-treino.json") }

                    OutlinedButton(
                        onClick = {
                            val text = TemplateTransferSerializer.exportToWhatsappText(tpl, state.exercisesById)
                            clipboard.setText(AnnotatedString(text))
                            shareTarget = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copiar resumo para WhatsApp")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { shareTarget = null }) { Text("Fechar") } },
        )
    }
}
