package com.abacatudo.fit.ui.screens.ativo

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.repository.CheckinSubmitResult
import com.abacatudo.fit.data.repository.SocialCheckinRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.AbacatudoGroup
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitSectionHeader
import com.abacatudo.fit.ui.components.MascotAvatar
import com.abacatudo.fit.ui.components.WorkoutBadgePill
import com.abacatudo.fit.ui.components.createCameraTempUri
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FinishCheckinUiState(
    val session: WorkoutSession? = null,
    val authSession: StoredSupabaseSession? = null,
    val groups: List<AbacatudoGroup> = emptyList(),
    val isSubmitting: Boolean = false,
    val feedbackMessage: String? = null,
)

class FinishCheckinViewModel(
    private val sessionId: String,
    workoutRepository: WorkoutRepository,
    private val socialRepo: SocialCheckinRepository,
    private val cloudBackupCoordinator: CloudBackupCoordinator,
    private val onCheckinPublished: suspend () -> Unit = {},
) : ViewModel() {

    private val isSubmitting = MutableStateFlow(false)
    private val feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FinishCheckinUiState> = combine(
        workoutRepository.sessionsFlow,
        socialRepo.sessionFlow,
        socialRepo.myGroupsFlow,
        isSubmitting,
        feedback,
    ) { sessions, auth, groups, sub, msg ->
        FinishCheckinUiState(
            session = sessions.firstOrNull { it.id == sessionId },
            authSession = auth,
            groups = groups,
            isSubmitting = sub,
            feedbackMessage = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FinishCheckinUiState())

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            isSubmitting.value = true
            when (val res = socialRepo.signIn(email, password)) {
                is RemoteResult.Success -> feedback.value = "Conectado como ${res.data.email}!"
                is RemoteResult.Error -> feedback.value = res.messagePtBr
            }
            isSubmitting.value = false
        }
    }

    fun submitCheckin(
        workoutDate: String,
        category: WorkoutCategory,
        durationMin: Int?,
        caption: String,
        jpegBytes: ByteArray,
        photoSource: WorkoutPhotoSource,
        exifTakenAtIso: String?,
        groupIds: List<String>,
        includeExercises: Boolean,
        includeLoads: Boolean,
        onDone: () -> Unit,
    ) {
        val sess = uiState.value.session ?: return
        val todayStr = LocalDate.now().toString()
        viewModelScope.launch {
            isSubmitting.value = true
            val details = if (includeExercises) {
                WorkoutCalculators.buildWorkoutDetailsSnapshot(sess, includeLoads)
            } else {
                null
            }
            val result = socialRepo.saveAndQueueCheckin(
                sessionId = sess.id,
                workoutDate = workoutDate,
                category = category,
                durationMin = durationMin,
                caption = caption,
                jpegBytes = jpegBytes,
                photoSource = photoSource,
                exifTakenAtIso = exifTakenAtIso,
                isRetroactive = workoutDate < todayStr,
                groupIds = groupIds,
                includeExercises = includeExercises,
                includeLoads = includeLoads,
                details = details,
            )
            cloudBackupCoordinator.triggerAutoBackupAfterWorkout()
            isSubmitting.value = false
            when (result) {
                is CheckinSubmitResult.SavedLocallyOnly -> {
                    feedback.value = "Foto salva localmente na sua evolução!"
                    onDone()
                }
                is CheckinSubmitResult.Published -> {
                    onCheckinPublished()
                    feedback.value = if (result.usedLegacyFallback) {
                        "Check-in publicado (aplique a nova migration para exibir lista de exercícios)."
                    } else {
                        "Check-in e treino publicados nos grupos do Abacatudo!"
                    }
                    onDone()
                }
                is CheckinSubmitResult.QueuedOffline -> {
                    feedback.value = result.messagePtBr
                    onDone()
                }
                is CheckinSubmitResult.Failed -> {
                    feedback.value = result.messagePtBr
                }
            }
        }
    }

    fun clearFeedback() {
        feedback.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FinishCheckinScreen(
    viewModel: FinishCheckinViewModel,
    imageCompressor: ImageCompressor,
    onDone: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val session = state.session
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val extras = LocalAbacatudoFitColors.current

    val todayStr = remember { LocalDate.now().toString() }
    val workoutDateStr = remember(session?.startedAtEpochMs) {
        session?.startedAtEpochMs?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        } ?: todayStr
    }

    var caption by remember(session?.id) {
        mutableStateOf(session?.let { WorkoutCalculators.buildCheckinCaption(it) }.orEmpty())
    }
    var category by remember(session?.id) { mutableStateOf(session?.category ?: WorkoutCategory.STRENGTH) }
    var selectedGroups by remember(state.groups) { mutableStateOf(state.groups.map { it.id }.toSet()) }
    var includeExercises by remember { mutableStateOf(true) }
    var includeLoads by remember { mutableStateOf(true) }

    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoSource by remember { mutableStateOf(WorkoutPhotoSource.CAMERA) }
    var exifTakenAt by remember { mutableStateOf<String?>(null) }
    var isCompressing by remember { mutableStateOf(false) }
    var pendingCamUri by remember { mutableStateOf<Uri?>(null) }

    var emailInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }

    val compressUri: (Uri, WorkoutPhotoSource) -> Unit = { uri, src ->
        isCompressing = true
        scope.launch {
            when (val res = imageCompressor.compressCheckinFromUri(context, uri)) {
                is ImageCompressionResult.Success -> {
                    photoBytes = res.jpegBytes
                    photoSource = src
                    exifTakenAt = res.exifTakenAtIso
                }
                is ImageCompressionResult.Error -> snackbar.showSnackbar(res.messagePtBr)
            }
            isCompressing = false
        }
    }

    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCamUri
        if (ok && uri != null) compressUri(uri, WorkoutPhotoSource.CAMERA)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) compressUri(uri, WorkoutPhotoSource.GALLERY)
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    val previewBmp = remember(photoBytes) {
        photoBytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Treino concluído!") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Fechar")
                    }
                },
                actions = {
                    TextButton(onClick = onDone) { Text("Pular") }
                },
            )
        },
    ) { innerPadding ->
        if (session == null) {
            Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Treino finalizado.")
            }
            return@Scaffold
        }

        val sets = WorkoutCalculators.computeCompletedSetsCount(session)
        val vol = WorkoutCalculators.computeSessionVolumeKg(session)
        val durMin = (session.durationSec / 60).coerceAtLeast(1)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero de celebração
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MascotAvatar(size = 56.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Bom trabalho! Registre seu check-in",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FitMetricTile(value = sets.toString(), label = "Séries", highlighted = true, modifier = Modifier.weight(1f))
                                FitMetricTile(value = "$durMin min", label = "Duração", modifier = Modifier.weight(1f))
                                FitMetricTile(value = WorkoutCalculators.formatWeightKg(vol), label = "Volume", modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Card da foto de check-in
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.CameraAlt,
                            title = "Foto do treino",
                            subtitle = "Sem metadados GPS • salva também no backup",
                        )

                        if (isCompressing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                    Text("Comprimindo foto para ≤ 300 KB...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        } else if (previewBmp != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            ) {
                                Image(
                                    bitmap = previewBmp,
                                    contentDescription = "Foto do treino",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomStart)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                                            ),
                                        )
                                        .padding(10.dp),
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        WorkoutCalculators.resolveWorkoutBadges(photoSource, workoutDateStr, todayStr, exifTakenAt).forEach {
                                            WorkoutBadgePill(it)
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .border(1.dp, extras.cardBorderColor, RoundedCornerShape(16.dp))
                                    .clickable(enabled = !state.isSubmitting) {
                                        val uri = createCameraTempUri(context, "checkin")
                                        pendingCamUri = uri
                                        camLauncher.launch(uri)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                    Text(
                                        text = "Tire uma foto ou escolha da galeria",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val uri = createCameraTempUri(context, "checkin")
                                    pendingCamUri = uri
                                    camLauncher.launch(uri)
                                },
                                enabled = !isCompressing && !state.isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tirar foto")
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !isCompressing && !state.isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Galeria")
                            }
                        }
                    }
                }
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WorkoutCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(cat.labelPtBr) },
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 240) caption = it },
                    label = { Text("Legenda do check-in (${caption.length}/240)") },
                    shape = RoundedCornerShape(14.dp),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.Share,
                            title = "Detalhes compartilhados",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Incluir lista de exercícios e séries", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = includeExercises, onCheckedChange = { includeExercises = it })
                        }
                        if (includeExercises) {
                            HorizontalDivider(color = extras.cardBorderColor)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Mostrar cargas (kg)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = includeLoads, onCheckedChange = { includeLoads = it })
                            }
                        }
                    }
                }
            }

            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.Group,
                            title = "Grupos do Abacatudo Receitas",
                        )
                        if (state.authSession == null) {
                            Text(
                                text = "Entre com sua conta do Abacatudo para postar nos grupos (opcional):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("E-mail") },
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = passInput,
                                onValueChange = { passInput = it },
                                label = { Text("Senha") },
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = { viewModel.signIn(emailInput, passInput) },
                                enabled = emailInput.isNotBlank() && passInput.isNotBlank() && !state.isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Entrar e carregar grupos") }
                        } else if (state.groups.isEmpty()) {
                            Text(
                                text = "Você está logado (${state.authSession?.email}), mas ainda não participa de nenhum grupo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            state.groups.forEach { grp ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Checkbox(
                                        checked = grp.id in selectedGroups,
                                        onCheckedChange = { chk ->
                                            selectedGroups = if (chk) selectedGroups + grp.id else selectedGroups - grp.id
                                        },
                                    )
                                    Text("${grp.name} (${grp.memberCount} membros)", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val bytes = photoBytes ?: return@Button
                        val dur = (session.durationSec / 60).takeIf { it in 1..600 } ?: 1
                        viewModel.submitCheckin(
                            workoutDate = workoutDateStr,
                            category = category,
                            durationMin = dur,
                            caption = caption,
                            jpegBytes = bytes,
                            photoSource = photoSource,
                            exifTakenAtIso = exifTakenAt,
                            groupIds = if (state.authSession != null) selectedGroups.toList() else emptyList(),
                            includeExercises = includeExercises,
                            includeLoads = includeLoads,
                            onDone = onDone,
                        )
                    },
                    enabled = photoBytes != null && !isCompressing && !state.isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text(
                        text = if (state.authSession != null && selectedGroups.isNotEmpty()) {
                            "Postar foto nos grupos"
                        } else {
                            "Salvar foto na minha evolução"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
