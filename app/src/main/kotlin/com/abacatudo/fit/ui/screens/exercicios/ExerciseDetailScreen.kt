package com.abacatudo.fit.ui.screens.exercicios

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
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
import androidx.compose.material3.TopAppBarDefaults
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
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FitSectionHeader
import com.abacatudo.fit.ui.components.LocalPhotoImage
import com.abacatudo.fit.ui.components.SimpleLineTrendChart
import com.abacatudo.fit.ui.components.formatEpochDateBr
import com.abacatudo.fit.ui.illustration.Exercise3DViewerCard
import com.abacatudo.fit.ui.illustration.FullScreenExercise3DDialog
import com.abacatudo.fit.ui.illustration.MuscleMapDiagram
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var showFullscreen3D by remember(exercise?.id) { mutableStateOf(false) }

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
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(exercise?.name ?: "Exercício") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (exercise != null) {
                        IconButton(onClick = {
                            scope.launch {
                                exerciseRepository.setExerciseFavorite(exercise.id, !exercise.isFavorite)
                            }
                        }) {
                            Icon(
                                imageVector = if (exercise.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (exercise.isFavorite) "Remover dos favoritos" else "Favoritar",
                                tint = if (exercise.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(16.dp),
            ) {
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FitPillBadge(text = exercise.primaryMuscle.labelPtBr)
                    FitPillBadge(
                        text = exercise.equipment,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FitPillBadge(
                        text = exercise.trackingType.labelPtBr,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FitPillBadge(
                        text = "Descanso ${exercise.defaultRestSec}s",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Exercise3DViewerCard(
                    exercise = exercise,
                    onOpenFullscreen = { showFullscreen3D = true },
                )
            }

            item {
                MuscleMapDiagram(
                    primaryMuscle = exercise.primaryMuscle,
                    secondaryMuscles = exercise.secondaryMuscles,
                )
            }

            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.Info,
                            title = "Como executar",
                        )
                        Text(exercise.instructionsText, style = MaterialTheme.typography.bodyMedium)
                        if (exercise.commonMistakesText.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
                                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Erros comuns a evitar",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = exercise.commonMistakesText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            if (pr != null || progressPoints.isNotEmpty()) {
                item {
                    FitCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FitSectionHeader(
                                icon = Icons.Outlined.EmojiEvents,
                                title = "Evolução e Recordes (PR)",
                            )
                            pr?.let {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    it.maxWeightKg?.let { w ->
                                        FitMetricTile(
                                            value = WorkoutCalculators.formatWeightKg(w),
                                            label = "Maior carga",
                                            highlighted = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    val secondary = it.bestEstimated1RmKg?.let { rm ->
                                        WorkoutCalculators.formatWeightKg(rm) to "1RM est."
                                    } ?: it.maxReps?.let { r ->
                                        r.toString() to "Máx reps"
                                    }
                                    if (secondary != null) {
                                        FitMetricTile(
                                            value = secondary.first,
                                            label = secondary.second,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    FitMetricTile(
                                        value = it.totalSessionsCount.toString(),
                                        label = "Sessões",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.EditNote,
                            title = "Anotações, descanso e vídeo externo",
                        )
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Anotação rápida (ex.: altura do banco, pegada)") },
                            shape = RoundedCornerShape(14.dp),
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = restInput,
                            onValueChange = { restInput = it },
                            label = { Text("Descanso padrão (segundos)") },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = videoUrlInput,
                            onValueChange = { videoUrlInput = it },
                            label = { Text("Link de vídeo (YouTube/Instagram)") },
                            shape = RoundedCornerShape(14.dp),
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Salvar anotações") }

                            if (videoUrlInput.startsWith("http")) {
                                OutlinedButton(
                                    shape = RoundedCornerShape(12.dp),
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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.PermMedia,
                            title = "Mídias locais",
                            subtitle = "${mediaList.size} arquivo(s)",
                            trailing = {
                                OutlinedButton(
                                    onClick = { mediaPicker.launch(arrayOf("image/*", "video/*")) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Anexar")
                                }
                            },
                        )
                        if (mediaList.isEmpty()) {
                            Text(
                                text = "Anexe fotos, GIFs ou vídeos curtos do seu celular para consultar offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            mediaList.forEach { m ->
                                val file = mediaStore.resolveSafeRelativeFile(m.relativePath)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (m.mediaType == ExerciseMediaType.VIDEO) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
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
                                                Icon(
                                                    Icons.Outlined.PlayCircleOutline,
                                                    contentDescription = "Abrir vídeo",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                        }
                                    } else {
                                        LocalPhotoImage(
                                            file = file,
                                            contentDescription = m.mediaType.labelPtBr,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp)),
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

        if (showFullscreen3D) {
            FullScreenExercise3DDialog(
                exercise = exercise,
                onDismiss = { showFullscreen3D = false },
            )
        }
    }
}
