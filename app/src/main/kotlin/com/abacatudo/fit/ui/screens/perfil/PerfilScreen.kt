package com.abacatudo.fit.ui.screens.perfil

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.core.update.AppUpdateManager
import com.abacatudo.fit.core.update.AppUpdateStatus
import com.abacatudo.fit.core.update.AppUpdateUiState
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.repository.SocialCheckinRepository
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.data.transfer.CloudBackupUiState
import com.abacatudo.fit.data.transfer.ZipBackupManager
import com.abacatudo.fit.domain.model.AbacatudoGroup
import com.abacatudo.fit.domain.model.ThemeMode
import com.abacatudo.fit.ui.components.FitCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class PerfilUiState(
    val preferences: FitPreferences = FitPreferences(),
    val authSession: StoredSupabaseSession? = null,
    val groups: List<AbacatudoGroup> = emptyList(),
    val cloudBackup: CloudBackupUiState = CloudBackupUiState(),
    val isBusy: Boolean = false,
    val message: String? = null,
)

class PerfilViewModel(
    private val preferencesStore: FitPreferencesStore,
    private val socialRepo: SocialCheckinRepository,
    private val zipBackupManager: ZipBackupManager,
    private val cloudBackupCoordinator: CloudBackupCoordinator,
    private val appUpdateManager: AppUpdateManager,
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val updateState: StateFlow<AppUpdateUiState> = appUpdateManager.uiState

    val uiState: StateFlow<PerfilUiState> = combine(
        preferencesStore.preferencesFlow,
        socialRepo.sessionFlow,
        socialRepo.myGroupsFlow,
        cloudBackupCoordinator.uiState,
        isBusy,
        message,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        PerfilUiState(
            preferences = values[0] as FitPreferences,
            authSession = values[1] as StoredSupabaseSession?,
            groups = values[2] as List<AbacatudoGroup>,
            cloudBackup = values[3] as CloudBackupUiState,
            isBusy = values[4] as Boolean,
            message = values[5] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PerfilUiState())

    init {
        viewModelScope.launch { cloudBackupCoordinator.refreshRemoteSummary() }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    fun setDefaultRestSec(sec: Int) = viewModelScope.launch { preferencesStore.setDefaultRestSec(sec) }
    fun setAutoStartRest(enabled: Boolean) = viewModelScope.launch { preferencesStore.setAutoStartRestTimer(enabled) }
    fun setRestSound(enabled: Boolean) = viewModelScope.launch { preferencesStore.setRestSoundEnabled(enabled) }
    fun setRestVibration(enabled: Boolean) = viewModelScope.launch { preferencesStore.setRestVibrationEnabled(enabled) }
    fun setShowRpeDefault(show: Boolean) = viewModelScope.launch { preferencesStore.setShowRpeColumnDefault(show) }
    fun setIncludeVideosBackup(inc: Boolean) = viewModelScope.launch { preferencesStore.setIncludeVideosInCloudBackup(inc) }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            isBusy.value = true
            when (val res = socialRepo.signIn(email, password)) {
                is RemoteResult.Success -> {
                    message.value = "Conectado como ${res.data.email}!"
                    cloudBackupCoordinator.refreshRemoteSummary()
                    cloudBackupCoordinator.triggerAutoBackupOnAppOpen()
                }
                is RemoteResult.Error -> message.value = res.messagePtBr
            }
            isBusy.value = false
        }
    }

    fun signOut() = viewModelScope.launch {
        socialRepo.signOut()
        message.value = "Conta desconectada."
    }

    fun refreshGroups() = viewModelScope.launch {
        isBusy.value = true
        when (val res = socialRepo.refreshGroups()) {
            is RemoteResult.Success -> message.value = "${res.data.size} grupo(s) atualizado(s)."
            is RemoteResult.Error -> message.value = res.messagePtBr
        }
        isBusy.value = false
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

    fun checkUpdates() = appUpdateManager.checkManually()
    fun openUpdateDialog() = appUpdateManager.openUpdateDialog()
    fun clearMessage() {
        message.value = null
        cloudBackupCoordinator.clearMessages()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerfilScreen(
    viewModel: PerfilViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var restSecInput by remember(state.preferences.defaultRestSec) {
        mutableStateOf(state.preferences.defaultRestSec.toString())
    }
    var pendingRestoreZipUri by remember { mutableStateOf<Uri?>(null) }
    var confirmCloudRestore by remember { mutableStateOf(false) }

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

    LaunchedEffect(state.message, state.cloudBackup.errorMessage) {
        val msg = state.message ?: state.cloudBackup.errorMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Perfil e Configurações",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Conta opcional do Abacatudo
            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Conta Abacatudo (opcional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (state.authSession == null) {
                            Text(
                                "Use a mesma conta do Abacatudo Receitas para publicar treinos nos grupos e salvar backup na nuvem.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("E-mail") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Senha") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { viewModel.signIn(emailInput, passwordInput) },
                                enabled = emailInput.isNotBlank() && passwordInput.isNotBlank() && !state.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Entrar") }
                        } else {
                            Text("Conectado: ${state.authSession?.email}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("${state.groups.size} grupo(s) disponível(is): ${state.groups.joinToString { it.name }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = viewModel::refreshGroups, modifier = Modifier.weight(1f)) { Text("Atualizar grupos") }
                                OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.weight(1f)) { Text("Sair") }
                            }
                        }
                    }
                }
            }

            // Backup na nuvem (Supabase)
            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Backup na nuvem (Supabase)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Inclui treinos, fichas, medidas, fotos de progresso, mídias e fotos de check-in. Dispara automaticamente no Wi-Fi ao abrir o app ou finalizar um treino.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.cloudBackup.isRunning) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            state.cloudBackup.statusMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                        }
                        val lastAt = state.cloudBackup.lastRemoteUpdatedAtIso ?: state.preferences.lastBackedUpAtIso
                        val lastBytes = state.cloudBackup.lastRemoteTotalBytes.takeIf { it > 0L } ?: state.preferences.lastBackedUpTotalBytes
                        if (lastAt != null) {
                            val mb = String.format(Locale.forLanguageTag("pt-BR"), "%.2f MB", lastBytes / (1024.0 * 1024.0))
                            Text("Último envio: ${lastAt.take(10)} • $mb", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Incluir vídeos anexados no backup na nuvem (≤ 25 MB)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Switch(checked = state.preferences.includeVideosInCloudBackup, onCheckedChange = viewModel::setIncludeVideosBackup)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = viewModel::runManualCloudBackup,
                                enabled = state.authSession != null && !state.cloudBackup.isRunning,
                                modifier = Modifier.weight(1f),
                            ) { Text("Fazer backup agora") }
                            OutlinedButton(
                                onClick = { confirmCloudRestore = true },
                                enabled = state.authSession != null && !state.cloudBackup.isRunning,
                                modifier = Modifier.weight(1f),
                            ) { Text("Restaurar nuvem") }
                        }
                    }
                }
            }

            // Backup completo local (.zip)
            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Backup completo local (.zip)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Exporta ou restaura treinos, fichas, medidas, fotos de progresso, mídias e fotos de check-in em um arquivo único.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportZipLauncher.launch("abacatudo-fit-backup-${LocalDate.now()}.zip") },
                                enabled = !state.isBusy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Exportar .zip") }
                            OutlinedButton(
                                onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                enabled = !state.isBusy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Restaurar .zip") }
                        }
                    }
                }
            }

            // Preferências de treino e tema
            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Preferências de treino e aparência", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.preferences.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text("Tema: ${mode.labelPtBr}") },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = restSecInput,
                                onValueChange = { restSecInput = it },
                                label = { Text("Descanso padrão (s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = {
                                restSecInput.toIntOrNull()?.let { viewModel.setDefaultRestSec(it) }
                            }) { Text("Aplicar") }
                        }
                        ToggleRow("Iniciar timer ao marcar série", state.preferences.autoStartRestTimer, viewModel::setAutoStartRest)
                        ToggleRow("Som ao finalizar descanso", state.preferences.restSoundEnabled, viewModel::setRestSound)
                        ToggleRow("Vibração ao finalizar descanso", state.preferences.restVibrationEnabled, viewModel::setRestVibration)
                        ToggleRow("Exibir coluna RPE/RIR por padrão", state.preferences.showRpeColumnDefault, viewModel::setShowRpeDefault)
                    }
                }
            }

            // Atualizações do app
            item {
                FitCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Atualizações do app", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Versão instalada: v${updateState.currentVersionName} (build ${updateState.currentVersionCode})",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        val st = updateState.status
                        if (st is AppUpdateStatus.UpToDate && st.showFeedback) {
                            Text("Você já está na versão mais recente (v${st.latestVersionName}).", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        } else if (st is AppUpdateStatus.Error && !st.showDialog) {
                            Text(st.messagePtBr, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = viewModel::checkUpdates,
                                enabled = st !is AppUpdateStatus.Checking && st !is AppUpdateStatus.Downloading,
                                modifier = Modifier.weight(1f),
                            ) { Text(if (st is AppUpdateStatus.Checking) "Verificando..." else "Verificar atualizações") }
                            if (updateState.lastAvailableManifest != null) {
                                Button(onClick = viewModel::openUpdateDialog, modifier = Modifier.weight(1f)) {
                                    Text("Atualizar agora")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRestoreZipUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreZipUri = null },
            title = { Text("Restaurar backup .zip?") },
            text = { Text("Os dados e fotos locais atuais serão substituídos pelo conteúdo deste backup.") },
            confirmButton = {
                Button(onClick = {
                    val target = uri
                    pendingRestoreZipUri = null
                    viewModel.restoreZip { context.contentResolver.openInputStream(target) }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreZipUri = null }) { Text("Cancelar") } },
        )
    }

    if (confirmCloudRestore) {
        AlertDialog(
            onDismissRequest = { confirmCloudRestore = false },
            title = { Text("Restaurar backup da nuvem?") },
            text = { Text("Seus treinos, fichas e fotos locais atuais serão substituídos pela versão salva na sua conta Supabase.") },
            confirmButton = {
                Button(onClick = {
                    confirmCloudRestore = false
                    viewModel.restoreFromCloud()
                }) { Text("Restaurar da nuvem") }
            },
            dismissButton = { TextButton(onClick = { confirmCloudRestore = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
