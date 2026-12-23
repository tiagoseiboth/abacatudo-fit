package com.abacatudo.fit.ui.screens.treinar

import android.net.Uri
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.FitPreferencesStore
import java.time.YearMonth
import kotlinx.coroutines.flow.flowOf
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.remote.AiWorkoutClient
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.data.transfer.TemplateTransferSerializer
import com.abacatudo.fit.domain.calc.GeneratedWorkoutPlan
import com.abacatudo.fit.domain.calc.OfflineWorkoutGenerator
import com.abacatudo.fit.domain.calc.QolCalculators
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.calc.WorkoutGeneratorRequest
import com.abacatudo.fit.domain.catalog.StarterWorkoutTemplates
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.domain.model.WorkoutTemplate
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitEmptyStateCard
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.MascotAvatar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID

data class TreinarUiState(
    val templates: List<WorkoutTemplate> = emptyList(),
    val exercisesById: Map<String, Exercise> = emptyMap(),
    val activeSession: WorkoutSession? = null,
    val feedbackMessage: String? = null,
    val workoutsThisWeek: Int = 0,
    val weeklyGoal: Int = 4,
    val setsThisWeek: Int = 0,
    val streakWeeks: Int = 0,
    val bestStreakWeeks: Int = 0,
    val weekDaysDone: List<Boolean> = List(7) { false },
    val nextSuggestedTemplate: WorkoutTemplate? = null,
    val isGeneratingPlan: Boolean = false,
    val generatedPlan: GeneratedWorkoutPlan? = null,
)

class TreinarViewModel(
    private val workoutRepository: WorkoutRepository,
    private val exerciseRepository: ExerciseRepository,
    private val preferencesStore: FitPreferencesStore? = null,
    private val aiWorkoutClient: AiWorkoutClient? = null,
) : ViewModel() {

    private val feedback = MutableStateFlow<String?>(null)
    private val isGenerating = MutableStateFlow(false)
    private val generatedPlan = MutableStateFlow<GeneratedWorkoutPlan?>(null)

    private val wizardFlow = combine(isGenerating, generatedPlan) { busy, plan -> busy to plan }

    val uiState: StateFlow<TreinarUiState> = combine(
        workoutRepository.templatesFlow,
        exerciseRepository.exercisesFlow,
        workoutRepository.sessionsFlow,
        combine(feedback, wizardFlow) { msg, wiz -> msg to wiz },
        preferencesStore?.preferencesFlow ?: flowOf(FitPreferences()),
    ) { templates, exercises, sessions, msgAndWiz, prefs ->
        val (msg, wiz) = msgAndWiz
        val (busyGen, genPlan) = wiz
        val zone = ZoneId.systemDefault()
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekStartMs = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val weekFinished = sessions.filter { s ->
            val finishedAt = s.finishedAtEpochMs
            finishedAt != null && finishedAt >= weekStartMs
        }
        val trainedDates = sessions.mapNotNull { s ->
            s.finishedAtEpochMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        }.toSet()
        val weekDaysDone = (0..6).map { offset -> monday.plusDays(offset.toLong()) in trainedDates }
        val consistency = WorkoutCalculators.computeConsistencySummary(
            sessions = sessions,
            month = YearMonth.now(),
            weeklyGoal = prefs.weeklyWorkoutGoal,
        )
        TreinarUiState(
            templates = templates,
            exercisesById = exercises.associateBy { it.id },
            activeSession = sessions.firstOrNull { it.finishedAtEpochMs == null },
            feedbackMessage = msg,
            workoutsThisWeek = consistency.workoutsThisWeek,
            weeklyGoal = consistency.weeklyGoal,
            setsThisWeek = weekFinished.sumOf { WorkoutCalculators.computeCompletedSetsCount(it) },
            streakWeeks = consistency.currentWeekStreak,
            bestStreakWeeks = consistency.bestWeekStreak,
            weekDaysDone = weekDaysDone,
            nextSuggestedTemplate = QolCalculators.computeNextSuggestedTemplate(templates, sessions),
            isGeneratingPlan = busyGen,
            generatedPlan = genPlan,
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

    fun duplicateTemplate(template: WorkoutTemplate) {
        viewModelScope.launch {
            val nextSort = (uiState.value.templates.maxOfOrNull { it.sortOrder } ?: 0) + 1
            workoutRepository.duplicateTemplate(template, nextSort)
            feedback.value = "Ficha duplicada."
        }
    }

    fun generateAiPlan(request: WorkoutGeneratorRequest) {
        if (isGenerating.value) return
        viewModelScope.launch {
            isGenerating.value = true
            try {
                val catalog = exerciseRepository.getAllActiveOnce()
                val token = preferencesStore?.getSession()?.accessToken
                val plan = aiWorkoutClient?.generatePlan(request, catalog, token)
                    ?: OfflineWorkoutGenerator.generate(request, catalog)
                generatedPlan.value = plan
            } finally {
                isGenerating.value = false
            }
        }
    }

    fun saveGeneratedPlan(plan: GeneratedWorkoutPlan) {
        viewModelScope.launch {
            val catalogBySlug = exerciseRepository.getAllActiveOnce().associateBy { it.slug }
            val baseOrder = (uiState.value.templates.maxOfOrNull { it.sortOrder } ?: 0) + 1
            var savedCount = 0
            plan.days.forEachIndexed { dayIdx, day ->
                val tplId = "tpl_${UUID.randomUUID()}"
                val items = day.exercises.mapIndexedNotNull { exIdx, genEx ->
                    val ex = catalogBySlug[genEx.slug] ?: return@mapIndexedNotNull null
                    TemplateExerciseItem(
                        id = "${tplId}_item_$exIdx",
                        templateId = tplId,
                        exerciseId = ex.id,
                        orderIndex = exIdx,
                        targetSetsCount = genEx.targetSetsCount.coerceIn(1, 20),
                        targetRepsLabel = genEx.targetRepsLabel.ifBlank { "8-12" },
                        targetDurationSec = genEx.targetDurationSec,
                        restSec = genEx.restSec.coerceIn(15, 600),
                        notes = genEx.notes,
                    )
                }
                if (items.isNotEmpty()) {
                    workoutRepository.saveTemplate(
                        WorkoutTemplate(
                            id = tplId,
                            name = day.name,
                            description = day.description,
                            defaultCategory = WorkoutCategory.fromRaw(day.category),
                            sortOrder = baseOrder + dayIdx,
                            updatedAtEpochMs = System.currentTimeMillis(),
                            exercises = items,
                        ),
                    )
                    savedCount += 1
                }
            }
            generatedPlan.value = null
            feedback.value = "$savedCount ficha(s) criada(s) (${plan.splitLabel})."
        }
    }

    fun clearGeneratedPlan() {
        generatedPlan.value = null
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

@OptIn(ExperimentalLayoutApi::class)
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
    var showAiWizardDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var shareTarget by remember { mutableStateOf<WorkoutTemplate?>(null) }
    var deleteTarget by remember { mutableStateOf<WorkoutTemplate?>(null) }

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
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero card com mascote e resumo semanal
            item {
                FitCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.surface,
                                    ),
                                ),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                MascotAvatar(size = 60.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Abacatudo Fit",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Pronto para evoluir hoje?",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FitMetricTile(
                                    value = "${state.workoutsThisWeek}/${state.weeklyGoal}",
                                    label = "Na semana",
                                    highlighted = state.workoutsThisWeek > 0,
                                    modifier = Modifier.weight(1f),
                                )
                                FitMetricTile(
                                    value = state.setsThisWeek.toString(),
                                    label = "Séries sem.",
                                    modifier = Modifier.weight(1f),
                                )
                                FitMetricTile(
                                    value = state.templates.size.toString(),
                                    label = "Fichas",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val dayLabels = listOf("S", "T", "Q", "Q", "S", "S", "D")
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    dayLabels.forEachIndexed { idx, label ->
                                        val done = state.weekDaysDone.getOrNull(idx) == true
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (done) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surfaceVariant,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (done) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (state.streakWeeks > 0) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = if (state.streakWeeks > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "${state.streakWeeks} sem.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (state.streakWeeks > 0) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.activeSession == null) {
                state.nextSuggestedTemplate?.let { suggested ->
                    item {
                        FitCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Próximo sugerido",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = suggested.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Button(
                                    onClick = { viewModel.startFromTemplate(suggested, onOpenActiveSession) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Iniciar agora")
                                }
                            }
                        }
                    }
                }
            }

            // Banner de sessão em andamento
            state.activeSession?.let { active ->
                item {
                    val doneSets = WorkoutCalculators.computeCompletedSetsCount(active)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FitPillBadge(
                                    text = "Em andamento",
                                    containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                                Text(
                                    text = active.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$doneSets série(s) concluída(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                )
                            }
                            Button(
                                onClick = { onOpenActiveSession(active.id) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                ),
                            ) {
                                Text("Retomar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Ações rápidas
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { viewModel.startFreeWorkout(onOpenActiveSession) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Treino livre", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onCreateTemplate,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nova ficha", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Importar ficha", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showStarterPresetsDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Modelos A/B/C", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    FilledTonalButton(
                        onClick = { showAiWizardDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gerar ficha inteligente")
                    }
                }
            }

            // Cabeçalho de fichas
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Minhas fichas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    FitPillBadge(text = state.templates.size.toString())
                }
            }

            if (state.templates.isEmpty()) {
                item {
                    FitEmptyStateCard(
                        showMascot = true,
                        title = "Nenhuma ficha criada ainda",
                        description = "Monte sua ficha personalizada, importe o arquivo de um amigo ou comece com um modelo pronto A/B/C ou Mobilidade.",
                        actionLabel = "Carregar modelo A/B/C",
                        onAction = { showStarterPresetsDialog = true },
                    )
                }
            } else {
                items(state.templates, key = { it.id }) { tpl ->
                    val totalTargetSets = tpl.exercises.sumOf { it.targetSetsCount }
                    FitCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(tpl.defaultCategory),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${tpl.defaultCategory.labelPtBr} • ${tpl.exercises.size} exerc. • $totalTargetSets séries",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { viewModel.duplicateTemplate(tpl) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicar ficha", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { shareTarget = tpl },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Compartilhar ficha", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onEditTemplate(tpl.id) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Editar ficha", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = tpl },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Excluir",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            if (tpl.description.isNotBlank()) {
                                Text(
                                    text = tpl.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            val previewNames = tpl.exercises.take(4).mapNotNull { state.exercisesById[it.exerciseId]?.name }
                            if (previewNames.isNotEmpty()) {
                                val extraCount = (tpl.exercises.size - previewNames.size).coerceAtLeast(0)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    previewNames.forEach { exName ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        ) {
                                            Text(
                                                text = exName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    if (extraCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        ) {
                                            Text(
                                                text = "+$extraCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.startFromTemplate(tpl, onOpenActiveSession) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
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
            shape = RoundedCornerShape(24.dp),
            title = { Text("Importar ficha de treino") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(14.dp),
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
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Importar") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showAiWizardDialog) {
        AiWorkoutWizardDialog(
            isGenerating = state.isGeneratingPlan,
            generatedPlan = state.generatedPlan,
            onDismiss = {
                viewModel.clearGeneratedPlan()
                showAiWizardDialog = false
            },
            onGenerate = viewModel::generateAiPlan,
            onSavePlan = { plan ->
                viewModel.saveGeneratedPlan(plan)
                showAiWizardDialog = false
            },
            onResetPlan = viewModel::clearGeneratedPlan,
        )
    }

    if (showStarterPresetsDialog) {
        AlertDialog(
            onDismissRequest = { showStarterPresetsDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Modelos de ficha prontos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StarterWorkoutTemplates.presets.forEach { preset ->
                        FitCard(onClick = {
                            viewModel.installStarterPreset(preset)
                            showStarterPresetsDialog = false
                        }) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    preset.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
            shape = RoundedCornerShape(24.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Enviar arquivo .abafit-treino.json") }

                    OutlinedButton(
                        onClick = {
                            val text = TemplateTransferSerializer.exportToWhatsappText(tpl, state.exercisesById)
                            clipboard.setText(AnnotatedString(text))
                            shareTarget = null
                            scope.launch {
                                snackbar.showSnackbar("Resumo copiado para a área de transferência.")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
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

    deleteTarget?.let { tpl ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Excluir ficha?") },
            text = {
                Text("A ficha \"${tpl.name}\" será removida. Treinos já concluídos no seu histórico serão mantidos.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTemplate(tpl.id)
                        deleteTarget = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } },
        )
    }
}

private fun categoryIcon(category: WorkoutCategory): ImageVector = when (category) {
    WorkoutCategory.STRENGTH -> Icons.Outlined.FitnessCenter
    WorkoutCategory.CARDIO -> Icons.Outlined.FavoriteBorder
    WorkoutCategory.RUNNING -> Icons.Outlined.DirectionsRun
    WorkoutCategory.SPORT -> Icons.Outlined.SportsScore
    WorkoutCategory.MOBILITY -> Icons.Outlined.SelfImprovement
    WorkoutCategory.OTHER -> Icons.Outlined.AutoAwesome
}
