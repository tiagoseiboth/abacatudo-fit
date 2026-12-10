package com.abacatudo.fit.ui.screens.exercicios

import android.content.Intent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abacatudo.fit.data.local.ImportedExerciseMediaResult
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.ExerciseMediaType
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.LocalPhotoImage
import com.abacatudo.fit.ui.components.SimpleLineTrendChart
import com.abacatudo.fit.ui.components.formatEpochDateBr
import com.abacatudo.fit.ui.illustration.ExerciseDualViewIllustration
import com.abacatudo.fit.ui.illustration.MuscleMapDiagram
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    exerciseRepository: ExerciseRepository,
    workoutRepository: WorkoutRepository,
    mediaStore: LocalMediaStore,
    onBack: () -> Unit,
) {
    val exercises by exerciseRepository.exercisesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val allMedia by exerciseRepository.mediaFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by workoutRepository.sessionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val exercise = exercises.firstOrNull { it.id == exerciseId }
    val mediaList = remember(allMedia, exerciseId) { allMedia.filter { it.exerciseId == exerciseId } }
    val pr = remember(sessions, exerciseId) { WorkoutCalculators.computeExercisePrs(sessions)[exerciseId] }
    val progressPoints = remember(sessions, exerciseId) { WorkoutCalculators.computeExerciseProgressSeries(sessions, exerciseId) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var notesInput by remember(exercise?.id) { mutableStateOf(exercise?.notes.orEmpty()) }
    var videoUrlInput by remember(exercise?.id) { mutableStateOf(exercise?.externalVideoUrl.orEmpty()) }
    var restInput by remember(exercise?.id) { mutableStateOf((exercise?.defaultRestSec ?: 90).toString()) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null && exercise != null) {
            scope.launch {
                when (val imported = mediaStore.importExerciseMediaFromUri(context, uri)) {
                    is ImportedExerciseMediaResult.Success -> {
                        exerciseRepository.addMedia(
                            exerciseId = exercise.id,
                            mediaType = imported.mediaType,
                            relativePath = imported.relativePath,
                            fileSizeBytes = imported.fileSizeBytes,
                        )
                        snackbar.showSnackbar("Mídia anexada com sucesso.")
                    }
                    is ImportedExerciseMediaResult.Error -> {
                        snackbar.showSnackbar(imported.messagePtBr)
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(exercise?.name ?: "Exercício") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (exercise?.isCustom == true) {
                        IconButton(onClick = {
                            scope.launch {
                                exerciseRepository.deleteOrArchiveExercise(exercise.id)
                                onBack()
                            }
                        }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (exercise == null) {
            Column(modifier = Modifier.padding(innerPadding).padding(16.dp)) {
                Text("Exercício não encontrado.")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "${exercise.primaryMuscle.labelPtBr} • ${exercise.equipment} • ${exercise.trackingType.labelPtBr}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                ExerciseDualViewIllustration(illustrationKey = exercise.illustrationKey)
            }

            item {
                MuscleMapDiagram(
                    primaryMuscle = exercise.primaryMuscle,
                    secondaryMuscles = exercise.secondaryMuscles,
                )
            }

            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Como executar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(exercise.instructionsText, style = MaterialTheme.typography.bodyMedium)
                        if (exercise.commonMistakesText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Erros comuns a evitar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                            Text(exercise.commonMistakesText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (pr != null || progressPoints.isNotEmpty()) {
                item {
                    FitCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Evolução e Recordes (PR)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            pr?.let {
                                val parts = buildList {
                                    it.maxWeightKg?.let { w -> add("Maior carga: ${WorkoutCalculators.formatWeightKg(w)}") }
                                    it.bestEstimated1RmKg?.let { rm -> add("1RM est.: ${WorkoutCalculators.formatWeightKg(rm)}") }
                                    it.maxReps?.let { r -> add("Máx reps: $r") }
                                    add("Sessões: ${it.totalSessionsCount}")
                                }
                                Text(parts.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (progressPoints.isNotEmpty()) {
                                SimpleLineTrendChart(
                                    values = progressPoints.map { if (it.maxWeightKg > 0) it.maxWeightKg else it.totalVolumeKg },
                                    labels = progressPoints.map { formatEpochDateBr(it.dateEpochMs) },
                                    unitSuffix = " kg",
                                )
                            }
                        }
                    }
                }
            }

            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Anotações, descanso e vídeo externo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Anotação rápida (ex.: altura do banco, pegada)") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = restInput,
                            onValueChange = { restInput = it },
                            label = { Text("Descanso padrão (segundos)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = videoUrlInput,
                            onValueChange = { videoUrlInput = it },
                            label = { Text("Link de vídeo (YouTube/Instagram)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        exerciseRepository.updateNotesAndVideo(
                                            exerciseId = exercise.id,
                                            notes = notesInput,
                                            externalVideoUrl = videoUrlInput,
                                            restSec = restInput.toIntOrNull() ?: exercise.defaultRestSec,
                                        )
                                        snackbar.showSnackbar("Alterações salvas.")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("Salvar anotações") }

                            if (videoUrlInput.startsWith("http")) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(videoUrlInput.trim())))
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Abrir")
                                }
                            }
                        }
                    }
                }
            }

            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Mídias locais (${mediaList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { mediaPicker.launch(arrayOf("image/*", "video/*")) }) {
                                Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Anexar")
                            }
                        }
                        if (mediaList.isEmpty()) {
                            Text("Anexe fotos, GIFs ou vídeos curtos do seu celular para consultar offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            mediaList.forEach { m ->
                                val file = mediaStore.resolveSafeRelativeFile(m.relativePath)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (m.mediaType == ExerciseMediaType.VIDEO) {
                                        IconButton(onClick = {
                                            if (file != null && file.exists()) {
                                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                                val i = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, "video/*")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                runCatching { context.startActivity(i) }
                                            }
                                        }) {
                                            Icon(Icons.Outlined.PlayCircleOutline, contentDescription = "Abrir vídeo")
                                        }
                                    } else {
                                        LocalPhotoImage(
                                            file = file,
                                            contentDescription = m.mediaType.labelPtBr,
                                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.mediaType.labelPtBr, style = MaterialTheme.typography.bodyMedium)
                                        Text("${m.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { scope.launch { exerciseRepository.removeMedia(m) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover mídia", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
