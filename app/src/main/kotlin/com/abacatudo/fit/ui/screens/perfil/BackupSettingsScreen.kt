package com.abacatudo.fit.ui.screens.perfil

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.data.transfer.CloudBackupUiState
import com.abacatudo.fit.data.transfer.ZipBackupManager
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FitSectionHeader
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class BackupSettingsUiState(
    val preferences: FitPreferences = FitPreferences(),
    val authSession: StoredSupabaseSession? = null,
    val cloudBackup: CloudBackupUiState = CloudBackupUiState(),
    val isBusy: Boolean = false,
    val message: String? = null,
)

class BackupSettingsViewModel(
    private val preferencesStore: FitPreferencesStore,
    private val zipBackupManager: ZipBackupManager,
    private val cloudBackupCoordinator: CloudBackupCoordinator,
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BackupSettingsUiState> = combine(
        preferencesStore.preferencesFlow,
        preferencesStore.sessionFlow,
        cloudBackupCoordinator.uiState,
        isBusy,
        message,
    ) { prefs, session, cloud, busy, msg ->
        BackupSettingsUiState(
            preferences = prefs,
            authSession = session,
            cloudBackup = cloud,
            isBusy = busy,
            message = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupSettingsUiState())

    init {
        viewModelScope.launch { cloudBackupCoordinator.refreshRemoteSummary() }
    }

    fun setAutoBackupWifi(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setAutoBackupWifiEnabled(enabled)
        if (enabled) cloudBackupCoordinator.triggerAutoBackupOnAppOpen()
    }

    fun setBackupWorkouts(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setBackupWorkoutsEnabled(enabled)
    }

    fun setBackupCheckins(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setBackupCheckinsEnabled(enabled)
    }

    fun setBackupBodyEvolution(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setBackupBodyEvolutionEnabled(enabled)
    }

    fun setIncludeVideos(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setIncludeVideosInCloudBackup(enabled)
    }

    fun dismissRemoteRestorePrompt() = cloudBackupCoordinator.dismissRemoteRestorePrompt()

    fun runManualCloudBackup() {
        viewModelScope.launch {
            val res = cloudBackupCoordinator.runManualBackup()
            res.onSuccess {
                message.value = "Backup na nuvem concluído (${it.sessionsCount} treino(s), ${it.mediaFilesCount} arquivo(s))."
            }.onFailure {
                message.value = it.message ?: "Falha no backup na nuvem."
            }
        }
    }

    fun restoreFromCloud() {
        viewModelScope.launch {
            val res = cloudBackupCoordinator.restoreFromCloud()
            res.onSuccess {
                message.value = "Dados e fotos restaurados da nuvem (${it.sessionsCount} treino(s), ${it.mediaFilesCount} arquivo(s))."
            }.onFailure {
                message.value = it.message ?: "Falha ao restaurar da nuvem."
            }
        }
    }

    fun exportZip(openOutputStream: () -> java.io.OutputStream?) {
        viewModelScope.launch {
            isBusy.value = true
            val out = openOutputStream()
            if (out == null) {
                message.value = "Não foi possível abrir o destino do backup."
            } else {
                val res = out.use { zipBackupManager.exportZipToStream(it) }
                res.onSuccess {
                    message.value = "Backup .zip exportado (${it.sessionsCount} treino(s), ${it.mediaFilesCount} mídia(s))."
                }.onFailure {
                    message.value = it.message ?: "Erro ao gerar backup."
                }
            }
            isBusy.value = false
        }
    }

    fun restoreZip(openInputStream: () -> java.io.InputStream?) {
        viewModelScope.launch {
            isBusy.value = true
            val input = openInputStream()
            if (input == null) {
                message.value = "Não foi possível abrir o arquivo selecionado."
            } else {
                val res = input.use { zipBackupManager.restoreZipFromStream(it) }
                res.onSuccess {
                    message.value = "Backup restaurado (${it.sessionsCount} treino(s), ${it.mediaFilesCount} mídia(s))."
                }.onFailure {
                    message.value = it.message ?: "Erro ao restaurar backup .zip."
                }
            }
            isBusy.value = false
        }
    }

    fun clearMessage() {
        message.value = null
        cloudBackupCoordinator.clearMessages()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSettingsScreen(
    viewModel: BackupSettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val cloud = state.cloudBackup
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val extras = LocalAbacatudoFitColors.current

    var pendingRestoreZipUri by remember { mutableStateOf<Uri?>(null) }
    var confirmCloudRestore by remember { mutableStateOf(false) }

    val anyCategoryEnabled = prefs.backupWorkoutsEnabled ||
        prefs.backupCheckinsEnabled ||
        prefs.backupBodyEvolutionEnabled

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportZip { context.contentResolver.openOutputStream(uri) }
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            pendingRestoreZipUri = uri
        }
    }

    LaunchedEffect(state.message, cloud.errorMessage) {
        val msg = state.message ?: cloud.errorMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Backup e restauração") },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero de status do backup
            item {
                val lastAt = cloud.lastRemoteUpdatedAtIso ?: prefs.lastBackedUpAtIso
                val lastBytes = cloud.lastRemoteTotalBytes.takeIf { it > 0L } ?: prefs.lastBackedUpTotalBytes
                val mbText = if (lastBytes > 0L) {
                    String.format(Locale.forLanguageTag("pt-BR"), "%.2f MB", lastBytes / (1024.0 * 1024.0))
                } else {
                    "–"
                }
                val isActive = prefs.autoBackupWifiEnabled && anyCategoryEnabled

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
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isActive) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isActive) "Automático no Wi-Fi ativo" else "Backup automático pausado",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = state.authSession?.email ?: "Conta conectada",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FitPillBadge(
                                    text = if (lastAt != null) lastAt.take(10) else "Aguardando 1º envio",
                                )
                            }

                            if (cloud.isRunning) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                cloud.statusMessage?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            if (prefs.sessionNeedsReauth) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
                                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Sincronização pausada: volte ao Perfil e toque em Renovar acesso na nuvem.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FitMetricTile(
                                    value = if (lastAt != null) cloud.lastRemoteSessionsCount.toString() else "–",
                                    label = "Treinos",
                                    highlighted = lastAt != null,
                                    modifier = Modifier.weight(1f),
                                )
                                FitMetricTile(
                                    value = if (lastAt != null) cloud.lastRemoteMediaCount.toString() else "–",
                                    label = "Mídias",
                                    modifier = Modifier.weight(1f),
                                )
                                FitMetricTile(
                                    value = mbText,
                                    label = "Tamanho",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            if (cloud.remoteBackupAvailableToRestore) {
                item {
                    FitCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FitSectionHeader(
                                icon = Icons.Outlined.CloudDone,
                                title = "Backup na nuvem encontrado",
                                subtitle = "Evitamos sobrescrever seus dados existentes automaticamente",
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { confirmCloudRestore = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Restaurar agora") }
                                TextButton(
                                    onClick = viewModel::dismissRemoteRestorePrompt,
                                ) { Text("Dispensar") }
                            }
                        }
                    }
                }
            }

            // Interruptor Wi-Fi automático
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.Wifi,
                            title = "Backup automático por Wi-Fi",
                            subtitle = "Envia alterações ao abrir, treinar e registrar evolução",
                            trailing = {
                                Switch(
                                    checked = prefs.autoBackupWifiEnabled,
                                    onCheckedChange = viewModel::setAutoBackupWifi,
                                )
                            },
                        )
                    }
                }
            }

            // Categorias do backup
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.Checklist,
                            title = "O que incluir no backup",
                            subtitle = "Tudo ativado por padrão",
                        )

                        CategoryToggleRow(
                            title = "Treinos e fichas",
                            subtitle = "Sessões, séries, cargas, fichas, exercícios personalizados e mídias.",
                            checked = prefs.backupWorkoutsEnabled,
                            onCheckedChange = viewModel::setBackupWorkouts,
                        )
                        HorizontalDivider(color = extras.cardBorderColor)
                        CategoryToggleRow(
                            title = "Check-ins e fotos",
                            subtitle = "Registros de check-in e fotos capturadas ao finalizar treinos.",
                            checked = prefs.backupCheckinsEnabled,
                            onCheckedChange = viewModel::setBackupCheckins,
                        )
                        HorizontalDivider(color = extras.cardBorderColor)
                        CategoryToggleRow(
                            title = "Evolução corporal",
                            subtitle = "Peso, medidas corporais e fotos de progresso.",
                            checked = prefs.backupBodyEvolutionEnabled,
                            onCheckedChange = viewModel::setBackupBodyEvolution,
                        )
                        HorizontalDivider(color = extras.cardBorderColor)
                        CategoryToggleRow(
                            title = "Vídeos anexados (≤ 25 MB)",
                            subtitle = "Inclui vídeos curtos dos exercícios no envio para a nuvem.",
                            checked = prefs.includeVideosInCloudBackup,
                            enabled = prefs.backupWorkoutsEnabled,
                            onCheckedChange = viewModel::setIncludeVideos,
                        )
                    }
                }
            }

            // Ações na nuvem (Supabase)
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.CloudUpload,
                            title = "Nuvem (Supabase)",
                        )
                        Text(
                            text = "O backup manual também funciona pelos dados móveis e envia apenas as categorias ativadas acima.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = viewModel::runManualCloudBackup,
                                enabled = state.authSession != null && !cloud.isRunning && anyCategoryEnabled,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Fazer backup agora") }
                            OutlinedButton(
                                onClick = { confirmCloudRestore = true },
                                enabled = state.authSession != null && !cloud.isRunning,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Restaurar nuvem") }
                        }
                    }
                }
            }

            // Backup completo local (.zip)
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.FolderZip,
                            title = "Backup completo local (.zip)",
                        )
                        Text(
                            text = "Exporta um arquivo único com todos os treinos, fichas, fotos de check-in e evolução corporal para guardar offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { exportZipLauncher.launch("abacatudo-fit-backup-${LocalDate.now()}.zip") },
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Exportar .zip") }
                            OutlinedButton(
                                onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Restaurar .zip") }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    pendingRestoreZipUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreZipUri = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Restaurar backup .zip?") },
            text = { Text("Os dados locais correspondentes ao conteúdo deste arquivo serão atualizados pelo backup escolhido.") },
            confirmButton = {
                Button(
                    onClick = {
                        val target = uri
                        pendingRestoreZipUri = null
                        viewModel.restoreZip { context.contentResolver.openInputStream(target) }
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreZipUri = null }) { Text("Cancelar") } },
        )
    }

    if (confirmCloudRestore) {
        AlertDialog(
            onDismissRequest = { confirmCloudRestore = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Restaurar backup da nuvem?") },
            text = { Text("As categorias salvas na sua conta Supabase substituirão os respectivos dados locais deste aparelho.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCloudRestore = false
                        viewModel.restoreFromCloud()
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Restaurar da nuvem") }
            },
            dismissButton = { TextButton(onClick = { confirmCloudRestore = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun CategoryToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
