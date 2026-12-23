package com.abacatudo.fit.ui.screens.evolucao

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.repository.BodyRepository
import com.abacatudo.fit.data.repository.SocialCheckinRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.domain.calc.ConsistencySummary
import com.abacatudo.fit.domain.calc.MuscleWeeklyVolume
import com.abacatudo.fit.domain.calc.QolCalculators
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.BodyMeasurement
import com.abacatudo.fit.domain.model.BodyPoseTag
import com.abacatudo.fit.domain.model.CheckinSyncStatus
import com.abacatudo.fit.domain.model.ExercisePrSummary
import com.abacatudo.fit.domain.model.PendingCheckinUpload
import com.abacatudo.fit.domain.model.ProgressPhoto
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitEmptyStateCard
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FitSectionHeader
import com.abacatudo.fit.ui.components.FitSegmentedTabs
import com.abacatudo.fit.ui.components.LocalPhotoImage
import com.abacatudo.fit.ui.components.SimpleLineTrendChart
import com.abacatudo.fit.ui.components.createCameraTempUri
import com.abacatudo.fit.ui.components.formatDecimalPtBr
import com.abacatudo.fit.ui.components.formatEpochDateBr
import com.abacatudo.fit.ui.components.formatEpochDateTimeBr
import com.abacatudo.fit.ui.components.formatIsoDateBr
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class EvolucaoUiState(
    val finishedSessions: List<WorkoutSession> = emptyList(),
    val prs: List<ExercisePrSummary> = emptyList(),
    val weeklyMuscleVolume: List<MuscleWeeklyVolume> = emptyList(),
    val measurements: List<BodyMeasurement> = emptyList(),
    val progressPhotos: List<ProgressPhoto> = emptyList(),
    val pendingCheckins: List<PendingCheckinUpload> = emptyList(),
    val weeklyGoal: Int = 4,
)

class EvolucaoViewModel(
    private val workoutRepository: WorkoutRepository,
    private val bodyRepository: BodyRepository,
    private val socialRepo: SocialCheckinRepository,
    private val onBodyDataChanged: suspend () -> Unit = {},
    private val preferencesStore: FitPreferencesStore? = null,
) : ViewModel() {

    val uiState: StateFlow<EvolucaoUiState> = combine(
        workoutRepository.sessionsFlow,
        bodyRepository.measurementsFlow,
        bodyRepository.progressPhotosFlow,
        socialRepo.pendingCheckinsFlow,
        preferencesStore?.preferencesFlow ?: flowOf(FitPreferences()),
    ) { sessions, measurements, photos, pending, prefs ->
        val finished = sessions.filter { it.finishedAtEpochMs != null }
        val prs = WorkoutCalculators.computeExercisePrs(finished).values
            .sortedByDescending { it.maxWeightKg ?: it.bestSetVolumeKg ?: it.maxReps?.toDouble() ?: 0.0 }
        EvolucaoUiState(
            finishedSessions = finished,
            prs = prs,
            weeklyMuscleVolume = QolCalculators.computeWeeklyMuscleVolume(finished),
            measurements = measurements,
            progressPhotos = photos,
            pendingCheckins = pending.filter { it.syncStatus != CheckinSyncStatus.SYNCED },
            weeklyGoal = prefs.weeklyWorkoutGoal,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EvolucaoUiState())

    fun setWeeklyWorkoutGoal(days: Int) {
        viewModelScope.launch {
            preferencesStore?.setWeeklyWorkoutGoal(days)
        }
    }

    fun saveMeasurement(
        weightKg: Double?,
        bodyFat: Double?,
        waistCm: Double?,
        armCm: Double?,
        chestCm: Double?,
        thighCm: Double?,
        notes: String,
    ) {
        viewModelScope.launch {
            bodyRepository.saveMeasurement(
                BodyMeasurement(
                    id = "bm_${UUID.randomUUID()}",
                    measuredDate = LocalDate.now().toString(),
                    weightKg = weightKg,
                    bodyFatPercent = bodyFat,
                    waistCm = waistCm,
                    armCm = armCm,
                    chestCm = chestCm,
                    thighCm = thighCm,
                    notes = notes.trim(),
                ),
            )
            onBodyDataChanged()
        }
    }

    fun deleteMeasurement(id: String) {
        viewModelScope.launch {
            bodyRepository.deleteMeasurement(id)
            onBodyDataChanged()
        }
    }

    fun addProgressPhoto(pose: BodyPoseTag, jpegBytes: ByteArray, notes: String) {
        viewModelScope.launch {
            bodyRepository.addProgressPhoto(LocalDate.now().toString(), pose, jpegBytes, notes)
            onBodyDataChanged()
        }
    }

    fun deleteProgressPhoto(photo: ProgressPhoto) {
        viewModelScope.launch {
            bodyRepository.deleteProgressPhoto(photo)
            onBodyDataChanged()
        }
    }

    fun retryPendingCheckins() {
        viewModelScope.launch { socialRepo.flushPendingCheckins() }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch { workoutRepository.discardSession(sessionId) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EvolucaoScreen(
    viewModel: EvolucaoViewModel,
    mediaStore: LocalMediaStore,
    imageCompressor: ImageCompressor,
    onOpenSessionDetail: (String) -> Unit,
    onOpenExerciseDetail: (String) -> Unit,
    onPostSessionCheckin: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var subTab by remember { mutableIntStateOf(0) } // 0=Treinos, 1=Recordes, 2=Corpo
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showMeasureDialog by remember { mutableStateOf(false) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var compareSelection by remember { mutableStateOf<List<ProgressPhoto>>(emptyList()) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var fullScreenPhotoId by remember { mutableStateOf<String?>(null) }
    var deleteSessionTarget by remember { mutableStateOf<WorkoutSession?>(null) }
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var selectedPrForChart by remember { mutableStateOf<ExercisePrSummary?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Evolução",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                FitPillBadge(text = "${state.finishedSessions.size} treino(s)")
            }

            FitSegmentedTabs(
                options = listOf("Treinos", "Recordes", "Corpo"),
                selectedIndex = subTab,
                onSelect = { subTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            when (subTab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "consistency_calendar") {
                        val consistencySummary = remember(state.finishedSessions, calendarMonth, state.weeklyGoal) {
                            WorkoutCalculators.computeConsistencySummary(
                                sessions = state.finishedSessions,
                                month = calendarMonth,
                                weeklyGoal = state.weeklyGoal,
                            )
                        }
                        MonthlyConsistencyCard(
                            month = calendarMonth,
                            summary = consistencySummary,
                            onPrevMonth = { calendarMonth = calendarMonth.minusMonths(1) },
                            onNextMonth = {
                                if (calendarMonth < YearMonth.now()) {
                                    calendarMonth = calendarMonth.plusMonths(1)
                                }
                            },
                            canGoNext = calendarMonth < YearMonth.now(),
                            onEditWeeklyGoal = { showGoalDialog = true },
                        )
                    }

                    if (state.pendingCheckins.isNotEmpty()) {
                        item {
                            FitCard(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Outlined.CloudUpload,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = "${state.pendingCheckins.size} check-in(s) aguardando envio",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = viewModel::retryPendingCheckins,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text("Reenviar")
                                    }
                                }
                            }
                        }
                    }

                    if (state.finishedSessions.isNotEmpty()) {
                        item {
                            val totalSets = state.finishedSessions.sumOf { WorkoutCalculators.computeCompletedSetsCount(it) }
                            val latestVol = WorkoutCalculators.computeSessionVolumeKg(state.finishedSessions.first())
                            FitCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FitMetricTile(
                                        value = state.finishedSessions.size.toString(),
                                        label = "Treinos",
                                        highlighted = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FitMetricTile(
                                        value = totalSets.toString(),
                                        label = "Séries totais",
                                        modifier = Modifier.weight(1f),
                                    )
                                    FitMetricTile(
                                        value = WorkoutCalculators.formatWeightKg(latestVol),
                                        label = "Último volume",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    if (state.weeklyMuscleVolume.isNotEmpty()) {
                        item(key = "weekly_muscle_volume") {
                            val maxSets = state.weeklyMuscleVolume.maxOf { it.completedWorkingSets }.coerceAtLeast(1)
                            FitCard {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FitSectionHeader(
                                        icon = Icons.AutoMirrored.Outlined.ShowChart,
                                        title = "Músculos na semana",
                                    )
                                    state.weeklyMuscleVolume.forEach { entry ->
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = entry.muscle.labelPtBr,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = "${entry.completedWorkingSets} série(s)",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { (entry.completedWorkingSets.toFloat() / maxSets.toFloat()).coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(999.dp)),
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.finishedSessions.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                showMascot = true,
                                title = "Nenhum treino concluído ainda",
                                description = "Quando você finalizar um treino, ele aparecerá aqui com estatísticas, séries e opção de check-in.",
                            )
                        }
                    } else {
                        items(state.finishedSessions, key = { it.id }) { sess ->
                            val setsCount = WorkoutCalculators.computeCompletedSetsCount(sess)
                            val vol = WorkoutCalculators.computeSessionVolumeKg(sess)
                            val durMin = (sess.durationSec / 60).coerceAtLeast(1)
                            FitCard(onClick = { onOpenSessionDetail(sess.id) }) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = sess.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = formatEpochDateTimeBr(sess.startedAtEpochMs),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                FitPillBadge(
                                                    text = sess.category.labelPtBr,
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { deleteSessionTarget = sess },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Excluir",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FitPillBadge(text = "$setsCount série(s)")
                                        FitPillBadge(
                                            text = "${durMin} min",
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        FitPillBadge(
                                            text = WorkoutCalculators.formatWeightKg(vol),
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (sess.linkedCheckinId == null) {
                                        FilledTonalButton(
                                            onClick = { onPostSessionCheckin(sess.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Postar check-in nos grupos")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.prs.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.EmojiEvents,
                                title = "Sem recordes registrados",
                                description = "Conclua séries nos seus treinos para acompanhar seus recordes pessoais (carga máx, 1RM e reps).",
                            )
                        }
                    } else {
                        items(state.prs, key = { it.exerciseId }) { pr ->
                            FitCard(onClick = { selectedPrForChart = pr }) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.EmojiEvents,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = pr.exerciseName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            pr.maxWeightKg?.let { FitPillBadge(text = "Máx ${WorkoutCalculators.formatWeightKg(it)}") }
                                            pr.bestEstimated1RmKg?.let {
                                                FitPillBadge(
                                                    text = "1RM ${WorkoutCalculators.formatWeightKg(it)}",
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            pr.maxReps?.let {
                                                FitPillBadge(
                                                    text = "$it reps",
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            pr.maxDurationSec?.let {
                                                FitPillBadge(
                                                    text = WorkoutCalculators.formatDurationMmSs(it),
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${pr.totalSessionsCount} sessão(ões) registrada(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { showMeasureDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                            ) {
                                Text("Peso / Medidas")
                            }
                            FilledTonalButton(
                                onClick = { showPhotoDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                            ) {
                                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Foto progresso")
                            }
                        }
                    }

                    val weightPoints = state.measurements.filter { it.weightKg != null }.reversed()
                    if (weightPoints.isNotEmpty()) {
                        item {
                            FitCard {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FitSectionHeader(
                                        icon = Icons.AutoMirrored.Outlined.ShowChart,
                                        title = "Evolução do peso corporal",
                                    )
                                    SimpleLineTrendChart(
                                        values = weightPoints.mapNotNull { it.weightKg },
                                        labels = weightPoints.map { formatIsoDateBr(it.measuredDate) },
                                        unitSuffix = " kg",
                                    )
                                }
                            }
                        }
                    }

                    if (state.progressPhotos.isEmpty() && state.measurements.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.MonitorWeight,
                                title = "Comece a acompanhar seu corpo",
                                description = "Registre peso, circunferências e fotos de progresso para comparar sua evolução ao longo do tempo.",
                            )
                        }
                    }

                    if (state.progressPhotos.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Fotos de progresso (${state.progressPhotos.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (state.progressPhotos.size >= 2) {
                                    OutlinedButton(
                                        onClick = { showCompareDialog = true },
                                        enabled = compareSelection.size == 2,
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Outlined.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Comparar (${compareSelection.size}/2)")
                                    }
                                }
                            }
                        }
                    }

                    items(state.progressPhotos, key = { it.id }) { photo ->
                        val selected = photo in compareSelection
                        FitCard(
                            onClick = { fullScreenPhotoId = photo.id },
                            borderColor = if (selected) MaterialTheme.colorScheme.primary else com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors.current.cardBorderColor,
                            borderWidth = if (selected) 2.dp else 1.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(82.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .then(
                                            if (selected) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { fullScreenPhotoId = photo.id },
                                ) {
                                    LocalPhotoImage(
                                        file = mediaStore.resolveSafeRelativeFile(photo.relativePath),
                                        contentDescription = photo.poseTag.labelPtBr,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.58f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Fullscreen,
                                            contentDescription = "Ver em tela cheia",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FitPillBadge(text = photo.poseTag.labelPtBr)
                                        Text(
                                            text = formatIsoDateBr(photo.takenDate),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    if (photo.notes.isNotBlank()) {
                                        Text(
                                            text = photo.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        AssistChip(
                                            onClick = { fullScreenPhotoId = photo.id },
                                            shape = RoundedCornerShape(999.dp),
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Fullscreen,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            label = { Text("Tela cheia") },
                                        )
                                        if (state.progressPhotos.size >= 2) {
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    compareSelection = when {
                                                        selected -> compareSelection - photo
                                                        compareSelection.size >= 2 -> listOf(compareSelection.last(), photo)
                                                        else -> compareSelection + photo
                                                    }
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                label = { Text(if (selected) "Selecionada" else "Comparar") },
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        compareSelection = compareSelection.filterNot { it.id == photo.id }
                                        if (fullScreenPhotoId == photo.id) {
                                            fullScreenPhotoId = null
                                        }
                                        viewModel.deleteProgressPhoto(photo)
                                    },
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    items(state.measurements, key = { it.id }) { m ->
                        FitCard {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = formatIsoDateBr(m.measuredDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val details = buildList {
                                        m.weightKg?.let { add("Peso ${formatDecimalPtBr(it)} kg") }
                                        m.bodyFatPercent?.let { add("Gordura ${formatDecimalPtBr(it)}%") }
                                        m.waistCm?.let { add("Cintura ${formatDecimalPtBr(it)} cm") }
                                        m.armCm?.let { add("Braço ${formatDecimalPtBr(it)} cm") }
                                        m.chestCm?.let { add("Peito ${formatDecimalPtBr(it)} cm") }
                                        m.thighCm?.let { add("Coxa ${formatDecimalPtBr(it)} cm") }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        details.forEachIndexed { i, d ->
                                            FitPillBadge(
                                                text = d,
                                                containerColor = if (i == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (i == 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (m.notes.isNotBlank()) {
                                        Text(m.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteMeasurement(m.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMeasureDialog) {
        AddMeasurementDialog(
            onDismiss = { showMeasureDialog = false },
            onSave = { w, bf, waist, arm, chest, thigh, notes ->
                viewModel.saveMeasurement(w, bf, waist, arm, chest, thigh, notes)
                showMeasureDialog = false
            },
        )
    }

    if (showPhotoDialog) {
        AddProgressPhotoDialog(
            imageCompressor = imageCompressor,
            onDismiss = { showPhotoDialog = false },
            onSave = { pose, bytes, notes ->
                viewModel.addProgressPhoto(pose, bytes, notes)
                showPhotoDialog = false
            },
            onError = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
        )
    }

    if (showCompareDialog && compareSelection.size == 2) {
        val sorted = compareSelection.sortedBy { it.takenDate }
        AlertDialog(
            onDismissRequest = { showCompareDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Comparação de progresso") },
            text = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sorted.forEach { p ->
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            LocalPhotoImage(
                                file = mediaStore.resolveSafeRelativeFile(p.relativePath),
                                contentDescription = p.poseTag.labelPtBr,
                                onClick = { fullScreenPhotoId = p.id },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(formatIsoDateBr(p.takenDate), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(p.poseTag.labelPtBr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCompareDialog = false }) { Text("Fechar") } },
        )
    }

    fullScreenPhotoId?.let { targetId ->
        FullScreenProgressPhotoDialog(
            photos = state.progressPhotos,
            initialPhotoId = targetId,
            mediaStore = mediaStore,
            onDismiss = { fullScreenPhotoId = null },
        )
    }

    deleteSessionTarget?.let { sess ->
        AlertDialog(
            onDismissRequest = { deleteSessionTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Excluir treino do histórico?") },
            text = { Text("O treino \"${sess.title}\" será removido permanentemente deste aparelho.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSession(sess.id)
                        deleteSessionTarget = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { deleteSessionTarget = null }) { Text("Cancelar") } },
        )
    }

    selectedPrForChart?.let { pr ->
        val points = remember(state.finishedSessions, pr.exerciseId) {
            WorkoutCalculators.computeExerciseProgressSeries(state.finishedSessions, pr.exerciseId)
        }
        AlertDialog(
            onDismissRequest = { selectedPrForChart = null },
            shape = RoundedCornerShape(24.dp),
            icon = { Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(pr.exerciseName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (points.isEmpty()) {
                        Text(
                            "Ainda não há séries suficientes para exibir o gráfico.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val labels = points.map { formatEpochDateBr(it.dateEpochMs) }
                        val oneRmValues = points.map { it.estimated1RmKg }.filter { it > 0.0 }
                        if (oneRmValues.isNotEmpty()) {
                            Text("1RM estimado (Epley)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            SimpleLineTrendChart(
                                values = oneRmValues,
                                labels = labels,
                                unitSuffix = " kg",
                            )
                        }
                        val weightValues = points.map { it.maxWeightKg }.filter { it > 0.0 }
                        if (weightValues.isNotEmpty()) {
                            Text("Carga máxima", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            SimpleLineTrendChart(
                                values = weightValues,
                                labels = labels,
                                unitSuffix = " kg",
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = pr.exerciseId
                        selectedPrForChart = null
                        onOpenExerciseDetail(id)
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Ver exercício") }
            },
            dismissButton = {
                TextButton(onClick = { selectedPrForChart = null }) { Text("Fechar") }
            },
        )
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            shape = RoundedCornerShape(24.dp),
            icon = { Icon(Icons.Outlined.EditCalendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Meta semanal de treinos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Quantos dias por semana você quer treinar? Usamos isso para calcular sua ofensiva semanal e a barra de progresso.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        (1..7).forEach { days ->
                            FilterChip(
                                selected = state.weeklyGoal == days,
                                onClick = {
                                    viewModel.setWeeklyWorkoutGoal(days)
                                    showGoalDialog = false
                                },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text("$days d") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Fechar") }
            },
        )
    }
}

@Composable
private fun AddMeasurementDialog(
    onDismiss: () -> Unit,
    onSave: (Double?, Double?, Double?, Double?, Double?, Double?, String) -> Unit,
) {
    var weight by remember { mutableStateOf("") }
    var bf by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var arm by remember { mutableStateOf("") }
    var chest by remember { mutableStateOf("") }
    var thigh by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    fun d(s: String) = s.replace(',', '.').toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Registrar peso e medidas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Peso (kg)") }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bf, onValueChange = { bf = it }, label = { Text("% Gordura") }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = waist, onValueChange = { waist = it }, label = { Text("Cintura (cm)") }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = arm, onValueChange = { arm = it }, label = { Text("Braço (cm)") }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = chest, onValueChange = { chest = it }, label = { Text("Peito (cm)") }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = thigh, onValueChange = { thigh = it }, label = { Text("Coxa (cm)") }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notas") }, shape = RoundedCornerShape(12.dp), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(d(weight), d(bf), d(waist), d(arm), d(chest), d(thigh), notes) },
                shape = RoundedCornerShape(12.dp),
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddProgressPhotoDialog(
    imageCompressor: ImageCompressor,
    onDismiss: () -> Unit,
    onSave: (BodyPoseTag, ByteArray, String) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pose by remember { mutableStateOf(BodyPoseTag.FRONT) }
    var notes by remember { mutableStateOf("") }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    val handleUri: (Uri) -> Unit = { uri ->
        scope.launch {
            when (val res = imageCompressor.compressProgressPhotoFromUri(context, uri)) {
                is ImageCompressionResult.Success -> photoBytes = res.jpegBytes
                is ImageCompressionResult.Error -> onError(res.messagePtBr)
            }
        }
    }

    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingUri
        if (ok && u != null) handleUri(u)
    }
    val gal = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) handleUri(u)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Nova foto de progresso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BodyPoseTag.entries.forEach { p ->
                        FilterChip(
                            selected = pose == p,
                            onClick = { pose = p },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(p.labelPtBr) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val uri = createCameraTempUri(context, "progress")
                            pendingUri = uri
                            cam.launch(uri)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Câmera") }
                    OutlinedButton(
                        onClick = { gal.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Galeria") }
                }
                if (photoBytes != null) {
                    Text(
                        text = "Foto pronta (${(photoBytes?.size ?: 0) / 1024} KB)",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas (ex.: em jejum)") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { photoBytes?.let { onSave(pose, it, notes) } },
                enabled = photoBytes != null,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Salvar foto") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    sessionId: String,
    workoutRepository: WorkoutRepository,
    onBack: () -> Unit,
    onPostCheckin: (String) -> Unit,
) {
    val sessions by workoutRepository.sessionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val session = sessions.firstOrNull { it.id == sessionId }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(session?.title ?: "Detalhes da sessão") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val sets = WorkoutCalculators.computeCompletedSetsCount(session)
                val vol = WorkoutCalculators.computeSessionVolumeKg(session)
                val durMin = (session.durationSec / 60).coerceAtLeast(1)
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(formatEpochDateTimeBr(session.startedAtEpochMs), style = MaterialTheme.typography.labelMedium)
                            FitPillBadge(text = session.category.labelPtBr)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FitMetricTile(value = sets.toString(), label = "Séries", highlighted = true, modifier = Modifier.weight(1f))
                            FitMetricTile(value = "${durMin} min", label = "Duração", modifier = Modifier.weight(1f))
                            FitMetricTile(value = WorkoutCalculators.formatWeightKg(vol), label = "Volume", modifier = Modifier.weight(1f))
                        }
                        if (session.linkedCheckinId == null) {
                            Button(
                                onClick = { onPostCheckin(session.id) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Confirmar com foto e postar nos grupos")
                            }
                        }
                    }
                }
            }

            items(session.exercises, key = { it.id }) { ex ->
                val doneSets = ex.sets.filter { it.isCompleted }
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(ex.exerciseNameSnapshot, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        doneSets.forEachIndexed { idx, set ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FitPillBadge(text = "${idx + 1}")
                                Text(
                                    text = WorkoutCalculators.formatSetShortSummary(set, ex.trackingTypeSnapshot),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (set.effortType != null && set.effortValue != null) {
                                    FitPillBadge(
                                        text = "${set.effortType.labelPtBr} ${set.effortValue}",
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyConsistencyCard(
    month: YearMonth,
    summary: ConsistencySummary,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    canGoNext: Boolean,
    onEditWeeklyGoal: () -> Unit,
) {
    val extras = LocalAbacatudoFitColors.current
    val today = remember { LocalDate.now() }
    val localePtBr = remember { Locale.forLanguageTag("pt-BR") }
    val monthTitle = remember(month) {
        month.atDay(1)
            .format(DateTimeFormatter.ofPattern("MMMM yyyy", localePtBr))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(localePtBr) else it.toString() }
    }

    FitCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Consistência",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onEditWeeklyGoal),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.EditCalendar,
                            contentDescription = "Alterar meta semanal",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            "Meta ${summary.weeklyGoal}/sem",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onPrevMonth, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Mês anterior",
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    monthTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNext,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Próximo mês",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            val progress = (summary.workoutsThisWeek.toFloat() / summary.weeklyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FitMetricTile(
                    value = "${summary.workoutsThisWeek}/${summary.weeklyGoal}",
                    label = "Semana",
                    highlighted = summary.workoutsThisWeek >= summary.weeklyGoal,
                    modifier = Modifier.weight(1f),
                )
                FitMetricTile(
                    value = "${summary.currentWeekStreak} sem",
                    label = "Ofensiva",
                    highlighted = summary.currentWeekStreak > 0,
                    modifier = Modifier.weight(1f),
                )
                FitMetricTile(
                    value = "${summary.bestWeekStreak} sem",
                    label = "Recorde",
                    modifier = Modifier.weight(1f),
                )
            }

            val dayHeaders = listOf("S", "T", "Q", "Q", "S", "S", "D")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                dayHeaders.forEach { h ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val firstDay = month.atDay(1)
            val leadingBlanks = firstDay.dayOfWeek.value - 1
            val daysInMonth = month.lengthOfMonth()
            val totalSlots = ((leadingBlanks + daysInMonth + 6) / 7) * 7
            val slots = (0 until totalSlots).map { idx ->
                val dayNumber = idx - leadingBlanks + 1
                if (dayNumber in 1..daysInMonth) month.atDay(dayNumber) else null
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                slots.chunked(7).forEach { weekRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekRow.forEach { date ->
                            if (date == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp),
                                )
                            } else {
                                val trainedCount = summary.trainedDaysInMonth[date] ?: 0
                                val isTrained = trainedCount > 0
                                val isToday = date == today
                                val hasSyncedCheckin = date in summary.syncedCheckinDaysInMonth
                                val bgColor = if (isTrained) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                }
                                val fgColor = if (isTrained) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else if (date.isAfter(today)) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bgColor)
                                        .then(
                                            if (isToday) {
                                                Modifier.border(
                                                    BorderStroke(
                                                        1.5.dp,
                                                        if (isTrained) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                                    ),
                                                    RoundedCornerShape(8.dp),
                                                )
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isTrained || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = fgColor,
                                    )
                                    if (hasSyncedCheckin) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 3.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(if (isTrained) extras.dropsetColor else MaterialTheme.colorScheme.secondary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Text("Treino", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)),
                    )
                    Text("Hoje", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(extras.dropsetColor),
                    )
                    Text("Check-in enviado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
