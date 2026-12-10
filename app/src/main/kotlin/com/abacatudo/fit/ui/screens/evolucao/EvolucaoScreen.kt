package com.abacatudo.fit.ui.screens.evolucao

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.repository.BodyRepository
import com.abacatudo.fit.data.repository.SocialCheckinRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.BodyMeasurement
import com.abacatudo.fit.domain.model.BodyPoseTag
import com.abacatudo.fit.domain.model.CheckinSyncStatus
import com.abacatudo.fit.domain.model.ExercisePrSummary
import com.abacatudo.fit.domain.model.PendingCheckinUpload
import com.abacatudo.fit.domain.model.ProgressPhoto
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.LocalPhotoImage
import com.abacatudo.fit.ui.components.SimpleLineTrendChart
import com.abacatudo.fit.ui.components.createCameraTempUri
import com.abacatudo.fit.ui.components.formatDecimalPtBr
import com.abacatudo.fit.ui.components.formatEpochDateTimeBr
import com.abacatudo.fit.ui.components.formatIsoDateBr
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class EvolucaoUiState(
    val finishedSessions: List<WorkoutSession> = emptyList(),
    val prs: List<ExercisePrSummary> = emptyList(),
    val measurements: List<BodyMeasurement> = emptyList(),
    val progressPhotos: List<ProgressPhoto> = emptyList(),
    val pendingCheckins: List<PendingCheckinUpload> = emptyList(),
)

class EvolucaoViewModel(
    private val workoutRepository: WorkoutRepository,
    private val bodyRepository: BodyRepository,
    private val socialRepo: SocialCheckinRepository,
) : ViewModel() {

    val uiState: StateFlow<EvolucaoUiState> = combine(
        workoutRepository.sessionsFlow,
        bodyRepository.measurementsFlow,
        bodyRepository.progressPhotosFlow,
        socialRepo.pendingCheckinsFlow,
    ) { sessions, measurements, photos, pending ->
        val finished = sessions.filter { it.finishedAtEpochMs != null }
        val prs = WorkoutCalculators.computeExercisePrs(finished).values
            .sortedByDescending { it.maxWeightKg ?: it.bestSetVolumeKg ?: it.maxReps?.toDouble() ?: 0.0 }
        EvolucaoUiState(
            finishedSessions = finished,
            prs = prs,
            measurements = measurements,
            progressPhotos = photos,
            pendingCheckins = pending.filter { it.syncStatus != CheckinSyncStatus.SYNCED },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EvolucaoUiState())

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
        }
    }

    fun deleteMeasurement(id: String) {
        viewModelScope.launch { bodyRepository.deleteMeasurement(id) }
    }

    fun addProgressPhoto(pose: BodyPoseTag, jpegBytes: ByteArray, notes: String) {
        viewModelScope.launch {
            bodyRepository.addProgressPhoto(LocalDate.now().toString(), pose, jpegBytes, notes)
        }
    }

    fun deleteProgressPhoto(photo: ProgressPhoto) {
        viewModelScope.launch { bodyRepository.deleteProgressPhoto(photo) }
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Text(
                text = "Evolução",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp),
            )

            TabRow(selectedTabIndex = subTab) {
                Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Treinos") })
                Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Recordes") })
                Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("Corpo") })
            }

            when (subTab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.pendingCheckins.isNotEmpty()) {
                        item {
                            FitCard {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${state.pendingCheckins.size} check-in(s) pendente(s) de envio",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(onClick = viewModel::retryPendingCheckins) {
                                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reenviar")
                                    }
                                }
                            }
                        }
                    }

                    if (state.finishedSessions.isEmpty()) {
                        item {
                            Text("Nenhum treino concluído ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(state.finishedSessions, key = { it.id }) { sess ->
                            val setsCount = WorkoutCalculators.computeCompletedSetsCount(sess)
                            val vol = WorkoutCalculators.computeSessionVolumeKg(sess)
                            FitCard(onClick = { onOpenSessionDetail(sess.id) }) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sess.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "${formatEpochDateTimeBr(sess.startedAtEpochMs)} • ${sess.category.labelPtBr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteSession(sess.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Text(
                                        text = "$setsCount série(s) • ${sess.durationSec / 60} min • ${WorkoutCalculators.formatWeightKg(vol)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (sess.linkedCheckinId == null) {
                                        TextButton(onClick = { onPostSessionCheckin(sess.id) }) {
                                            Text("Postar foto nos grupos do Abacatudo")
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
                            Text("Conclua séries para acompanhar seus recordes pessoais.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(state.prs, key = { it.exerciseId }) { pr ->
                            FitCard(onClick = { onOpenExerciseDetail(pr.exerciseId) }) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(pr.exerciseName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val stats = buildList {
                                        pr.maxWeightKg?.let { add("Carga máx: ${WorkoutCalculators.formatWeightKg(it)}") }
                                        pr.bestEstimated1RmKg?.let { add("1RM est.: ${WorkoutCalculators.formatWeightKg(it)}") }
                                        pr.maxReps?.let { add("Máx reps: $it") }
                                        pr.maxDurationSec?.let { add("Máx tempo: ${WorkoutCalculators.formatDurationMmSs(it)}") }
                                    }
                                    Text(stats.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text("${pr.totalSessionsCount} sessão(ões) registrada(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { showMeasureDialog = true }, modifier = Modifier.weight(1f)) {
                                Text("+ Peso / Medidas")
                            }
                            OutlinedButton(onClick = { showPhotoDialog = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+ Foto progresso")
                            }
                        }
                    }

                    val weightPoints = state.measurements.filter { it.weightKg != null }.reversed()
                    if (weightPoints.isNotEmpty()) {
                        item {
                            FitCard {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Evolução do peso corporal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    SimpleLineTrendChart(
                                        values = weightPoints.mapNotNull { it.weightKg },
                                        labels = weightPoints.map { formatIsoDateBr(it.measuredDate) },
                                        unitSuffix = " kg",
                                    )
                                }
                            }
                        }
                    }

                    if (state.progressPhotos.size >= 2) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Fotos de progresso (${state.progressPhotos.size})", style = MaterialTheme.typography.titleSmall)
                                OutlinedButton(
                                    onClick = { showCompareDialog = true },
                                    enabled = compareSelection.size == 2,
                                ) {
                                    Icon(Icons.Outlined.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Comparar (${compareSelection.size}/2)")
                                }
                            }
                        }
                    }

                    items(state.progressPhotos, key = { it.id }) { photo ->
                        val selected = photo in compareSelection
                        FitCard {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LocalPhotoImage(
                                    file = mediaStore.resolveSafeRelativeFile(photo.relativePath),
                                    contentDescription = photo.poseTag.labelPtBr,
                                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${photo.poseTag.labelPtBr} • ${formatIsoDateBr(photo.takenDate)}", style = MaterialTheme.typography.titleSmall)
                                    if (photo.notes.isNotBlank()) Text(photo.notes, style = MaterialTheme.typography.bodySmall)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            compareSelection = when {
                                                selected -> compareSelection - photo
                                                compareSelection.size >= 2 -> listOf(compareSelection.last(), photo)
                                                else -> compareSelection + photo
                                            }
                                        },
                                        label = { Text(if (selected) "Selecionada" else "Comparar") },
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteProgressPhoto(photo) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    items(state.measurements, key = { it.id }) { m ->
                        FitCard {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(formatIsoDateBr(m.measuredDate), style = MaterialTheme.typography.titleSmall)
                                    val details = buildList {
                                        m.weightKg?.let { add("Peso: ${formatDecimalPtBr(it)} kg") }
                                        m.bodyFatPercent?.let { add("Gordura: ${formatDecimalPtBr(it)}%") }
                                        m.waistCm?.let { add("Cintura: ${formatDecimalPtBr(it)} cm") }
                                        m.armCm?.let { add("Braço: ${formatDecimalPtBr(it)} cm") }
                                        m.chestCm?.let { add("Peito: ${formatDecimalPtBr(it)} cm") }
                                        m.thighCm?.let { add("Coxa: ${formatDecimalPtBr(it)} cm") }
                                    }
                                    Text(details.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                                    if (m.notes.isNotBlank()) Text(m.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            title = { Text("Comparação de progresso") },
            text = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sorted.forEach { p ->
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            LocalPhotoImage(
                                file = mediaStore.resolveSafeRelativeFile(p.relativePath),
                                contentDescription = p.poseTag.labelPtBr,
                                modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(formatIsoDateBr(p.takenDate), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(p.poseTag.labelPtBr, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCompareDialog = false }) { Text("Fechar") } },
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
        title = { Text("Registrar peso e medidas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Peso (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bf, onValueChange = { bf = it }, label = { Text("% Gordura") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = waist, onValueChange = { waist = it }, label = { Text("Cintura (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = arm, onValueChange = { arm = it }, label = { Text("Braço (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = chest, onValueChange = { chest = it }, label = { Text("Peito (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = thigh, onValueChange = { thigh = it }, label = { Text("Coxa (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(d(weight), d(bf), d(waist), d(arm), d(chest), d(thigh), notes) }) { Text("Salvar") }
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
        title = { Text("Nova foto de progresso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BodyPoseTag.entries.forEach { p ->
                        FilterChip(selected = pose == p, onClick = { pose = p }, label = { Text(p.labelPtBr) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val uri = createCameraTempUri(context, "progress")
                            pendingUri = uri
                            cam.launch(uri)
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Câmera") }
                    OutlinedButton(
                        onClick = { gal.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Galeria") }
                }
                if (photoBytes != null) {
                    Text("Foto pronta (${(photoBytes?.size ?: 0) / 1024} KB)", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notas (ex.: em jejum)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { photoBytes?.let { onSave(pose, it, notes) } },
                enabled = photoBytes != null,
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
        topBar = {
            TopAppBar(
                title = { Text(session?.title ?: "Detalhes da sessão") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (session == null) {
            Column(Modifier.padding(innerPadding).padding(16.dp)) { Text("Sessão não encontrada.") }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(formatEpochDateTimeBr(session.startedAtEpochMs), style = MaterialTheme.typography.labelMedium)
                        val sets = WorkoutCalculators.computeCompletedSetsCount(session)
                        val vol = WorkoutCalculators.computeSessionVolumeKg(session)
                        Text("$sets série(s) • ${session.durationSec / 60} min • ${WorkoutCalculators.formatWeightKg(vol)}", color = MaterialTheme.colorScheme.primary)
                        if (session.linkedCheckinId == null) {
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = { onPostCheckin(session.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Confirmar com foto e postar nos grupos")
                            }
                        }
                    }
                }
            }
            items(session.exercises, key = { it.id }) { ex ->
                FitCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(ex.exerciseNameSnapshot, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        ex.sets.filter { it.isCompleted }.forEach { set ->
                            Text(
                                text = "• ${WorkoutCalculators.formatSetShortSummary(set, ex.trackingTypeSnapshot)}" +
                                    (if (set.effortType != null && set.effortValue != null) " (${set.effortType.labelPtBr} ${set.effortValue})" else ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
