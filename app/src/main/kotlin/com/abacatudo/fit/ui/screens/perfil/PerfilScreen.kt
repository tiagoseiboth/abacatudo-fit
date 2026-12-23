package com.abacatudo.fit.ui.screens.perfil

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FitSectionHeader
import com.abacatudo.fit.ui.components.FitSegmentedTabs
import com.abacatudo.fit.ui.components.MascotAvatar
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    private val reseedCatalog: suspend () -> Unit = {},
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
    fun setKeepScreenOnDuringWorkout(enabled: Boolean) = viewModelScope.launch { preferencesStore.setKeepScreenOnDuringWorkout(enabled) }
    fun setQuickWeightStepKg(stepKg: Double) = viewModelScope.launch { preferencesStore.setQuickWeightStepKg(stepKg) }
    fun setWeeklyWorkoutGoal(days: Int) = viewModelScope.launch { preferencesStore.setWeeklyWorkoutGoal(days) }

    fun reauthenticate(password: String) {
        val email = uiState.value.authSession?.email.orEmpty()
        if (email.isBlank() || password.isBlank()) {
            message.value = "Digite sua senha para renovar o acesso."
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            when (val res = socialRepo.signIn(email, password)) {
                is RemoteResult.Success -> {
                    message.value = "Acesso na nuvem renovado!"
                    cloudBackupCoordinator.refreshRemoteSummary()
                    cloudBackupCoordinator.triggerAutoBackupOnAppOpen()
                }
                is RemoteResult.Error -> message.value = res.messagePtBr
            }
            isBusy.value = false
        }
    }

    fun switchAccount(clearLocalData: Boolean) = viewModelScope.launch {
        isBusy.value = true
        socialRepo.switchAccountSignOut(
            clearLocalData = clearLocalData,
            onClearLocalData = { zipBackupManager.clearAllLocalUserData(reseedCatalog) },
        )
        cloudBackupCoordinator.resetUiState()
        isBusy.value = false
    }

    fun refreshGroups() = viewModelScope.launch {
        isBusy.value = true
        when (val res = socialRepo.refreshGroups()) {
            is RemoteResult.Success -> message.value = "${res.data.size} grupo(s) atualizado(s)."
            is RemoteResult.Error -> message.value = res.messagePtBr
        }
        isBusy.value = false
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
    onOpenBackupSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val extras = LocalAbacatudoFitColors.current

    var restSecInput by remember(state.preferences.defaultRestSec) {
        mutableStateOf(state.preferences.defaultRestSec.toString())
    }
    var showSwitchAccountDialog by remember { mutableStateOf(false) }
    var clearLocalOnSwitch by remember { mutableStateOf(false) }
    var showReauthDialog by remember { mutableStateOf(false) }
    var reauthPasswordInput by remember { mutableStateOf("") }

    LaunchedEffect(state.message, state.cloudBackup.errorMessage) {
        val msg = state.message ?: state.cloudBackup.errorMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessage()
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
            // Cartão de identidade com mascote e dados da conta
            item {
                val displayName = state.authSession?.displayName?.ifBlank { "Abacatudo Fit" } ?: "Abacatudo Fit"
                FitCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.surface,
                                    ),
                                ),
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            MascotAvatar(size = 62.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    FitPillBadge(text = "v${updateState.currentVersionName}")
                                }
                                Text(
                                    text = state.authSession?.email.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Conta conectada
            item {
                val needsReauth = state.preferences.sessionNeedsReauth
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.PersonOutline,
                            title = "Conta conectada",
                            subtitle = "Login salvo neste aparelho",
                            trailing = {
                                FitPillBadge(
                                    text = if (needsReauth) "Renovar acesso" else "Sessão ativa",
                                    containerColor = if (needsReauth) {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    contentColor = if (needsReauth) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                )
                            },
                        )

                        if (needsReauth) {
                            FilledTonalButton(
                                onClick = {
                                    reauthPasswordInput = ""
                                    showReauthDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Renovar acesso na nuvem") }
                        }

                        Text(
                            text = if (state.groups.isEmpty()) {
                                "Nenhum grupo sincronizado no momento."
                            } else {
                                "${state.groups.size} grupo(s) disponível(is): ${state.groups.joinToString { it.name }}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = viewModel::refreshGroups,
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Atualizar grupos") }
                            OutlinedButton(
                                onClick = {
                                    clearLocalOnSwitch = false
                                    showSwitchAccountDialog = true
                                },
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Trocar de conta") }
                        }
                    }
                }
            }

            // Cartão único clicável que abre a sub-tela de Backup
            item {
                val prefs = state.preferences
                val lastAt = state.cloudBackup.lastRemoteUpdatedAtIso ?: prefs.lastBackedUpAtIso
                val lastBytes = state.cloudBackup.lastRemoteTotalBytes.takeIf { it > 0L } ?: prefs.lastBackedUpTotalBytes

                FitCard(onClick = onOpenBackupSettings) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.CloudDone,
                            title = "Backup e restauração",
                            subtitle = "Nuvem permanente no Wi-Fi · 2º plano ativo",
                            trailing = {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Abrir configurações de backup",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FitPillBadge(text = "Nuvem permanente")
                            FitPillBadge(
                                text = "Treinos",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FitPillBadge(
                                text = "Check-in",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FitPillBadge(
                                text = "Evolução corporal",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (prefs.localZipBackupEnabled) {
                                FitPillBadge(
                                    text = "Local (.zip)",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (state.cloudBackup.remoteBackupAvailableToRestore) {
                            FitPillBadge(text = "Backup na nuvem encontrado para restaurar")
                        } else if (lastAt != null) {
                            val mb = String.format(Locale.forLanguageTag("pt-BR"), "%.2f MB", lastBytes / (1024.0 * 1024.0))
                            Text(
                                text = "Último envio: ${lastAt.take(10)} • $mb",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Text(
                                text = "Seus dados são salvos automaticamente no Wi-Fi. Toque para restaurar ou gerenciar o backup local (.zip).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Preferências de treino e tema
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.Tune,
                            title = "Preferências e aparência",
                        )
                        FitSegmentedTabs(
                            options = ThemeMode.entries.map { it.labelPtBr },
                            selectedIndex = ThemeMode.entries.indexOf(state.preferences.themeMode).coerceAtLeast(0),
                            onSelect = { idx -> viewModel.setThemeMode(ThemeMode.entries[idx]) },
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = restSecInput,
                                onValueChange = { restSecInput = it },
                                label = { Text("Descanso padrão (s)") },
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                onClick = {
                                    restSecInput.toIntOrNull()?.let { viewModel.setDefaultRestSec(it) }
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) { Text("Aplicar") }
                        }
                        ToggleRow("Iniciar timer ao marcar série", state.preferences.autoStartRestTimer, viewModel::setAutoStartRest)
                        HorizontalDivider(color = extras.cardBorderColor)
                        ToggleRow("Som ao finalizar descanso", state.preferences.restSoundEnabled, viewModel::setRestSound)
                        HorizontalDivider(color = extras.cardBorderColor)
                        ToggleRow("Vibração ao finalizar descanso", state.preferences.restVibrationEnabled, viewModel::setRestVibration)
                        HorizontalDivider(color = extras.cardBorderColor)
                        ToggleRow("Exibir coluna RPE/RIR por padrão", state.preferences.showRpeColumnDefault, viewModel::setShowRpeDefault)
                        HorizontalDivider(color = extras.cardBorderColor)
                        ToggleRow("Manter tela acesa durante o treino", state.preferences.keepScreenOnDuringWorkout, viewModel::setKeepScreenOnDuringWorkout)
                        HorizontalDivider(color = extras.cardBorderColor)
                        Text(
                            text = "Passo rápido de carga",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(1.0 to "1 kg", 2.0 to "2 kg", 2.5 to "2,5 kg", 5.0 to "5 kg").forEach { (step, label) ->
                                FilterChip(
                                    selected = kotlin.math.abs(state.preferences.quickWeightStepKg - step) < 0.05,
                                    onClick = { viewModel.setQuickWeightStepKg(step) },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text(label) },
                                )
                            }
                        }
                        HorizontalDivider(color = extras.cardBorderColor)
                        Text(
                            text = "Meta semanal (dias)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            (1..7).forEach { days ->
                                FilterChip(
                                    selected = state.preferences.weeklyWorkoutGoal == days,
                                    onClick = { viewModel.setWeeklyWorkoutGoal(days) },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text("$days d") },
                                )
                            }
                        }
                    }
                }
            }

            // Atualizações do app
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FitSectionHeader(
                            icon = Icons.Outlined.SystemUpdate,
                            title = "Atualizações do app",
                            subtitle = "Versão v${updateState.currentVersionName} (build ${updateState.currentVersionCode})",
                        )
                        val st = updateState.status
                        if (st is AppUpdateStatus.UpToDate && st.showFeedback) {
                            Text(
                                text = "Você já está na versão mais recente (v${st.latestVersionName}).",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else if (st is AppUpdateStatus.Error && !st.showDialog) {
                            Text(
                                text = st.messagePtBr,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = viewModel::checkUpdates,
                                enabled = st !is AppUpdateStatus.Checking && st !is AppUpdateStatus.Downloading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text(if (st is AppUpdateStatus.Checking) "Verificando..." else "Verificar atualizações") }
                            if (updateState.lastAvailableManifest != null) {
                                Button(
                                    onClick = viewModel::openUpdateDialog,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Atualizar agora")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showSwitchAccountDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchAccountDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Trocar de conta?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sua conta atual permanece conectada automaticamente até que você confirme a troca abaixo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = clearLocalOnSwitch,
                            onCheckedChange = { clearLocalOnSwitch = it },
                        )
                        Text(
                            text = "Limpar treinos, fotos e medidas locais deste aparelho",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSwitchAccountDialog = false
                        viewModel.switchAccount(clearLocalData = clearLocalOnSwitch)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Trocar de conta") }
            },
            dismissButton = { TextButton(onClick = { showSwitchAccountDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showReauthDialog) {
        AlertDialog(
            onDismissRequest = { showReauthDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Renovar sessão na nuvem") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = state.authSession?.email.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = reauthPasswordInput,
                        onValueChange = { reauthPasswordInput = it },
                        label = { Text("Senha") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pw = reauthPasswordInput
                        reauthPasswordInput = ""
                        showReauthDialog = false
                        viewModel.reauthenticate(pw)
                    },
                    enabled = reauthPasswordInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Renovar") }
            },
            dismissButton = { TextButton(onClick = { showReauthDialog = false }) { Text("Cancelar") } },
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
