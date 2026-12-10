package com.abacatudo.fit.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.repository.SocialCheckinRepository
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitSegmentedTabs
import com.abacatudo.fit.ui.components.MascotAvatar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val confirmationEmail: String? = null,
    val showResendConfirmation: Boolean = false,
)

class AuthViewModel(
    private val socialRepo: SocialCheckinRepository,
    private val cloudBackupCoordinator: CloudBackupCoordinator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun signUp(
        name: String,
        email: String,
        password: String,
        confirmPassword: String,
    ) {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val validationError = when {
            cleanName.length < 2 -> "Informe seu nome (mínimo 2 caracteres)."
            !cleanEmail.contains('@') || !cleanEmail.contains('.') -> "Informe um endereço de e-mail válido."
            password.length < 6 -> "A senha precisa ter pelo menos 6 caracteres."
            password != confirmPassword -> "As senhas digitadas não conferem."
            else -> null
        }
        if (validationError != null) {
            _uiState.update {
                it.copy(
                    errorMessage = validationError,
                    infoMessage = null,
                    confirmationEmail = null,
                    showResendConfirmation = false,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    infoMessage = null,
                    confirmationEmail = null,
                    showResendConfirmation = false,
                )
            }
            when (val res = socialRepo.signUp(cleanEmail, password, cleanName)) {
                is RemoteResult.Success -> {
                    if (res.data.requiresEmailConfirmation) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                confirmationEmail = res.data.session.email.ifBlank { cleanEmail },
                            )
                        }
                    } else {
                        cloudBackupCoordinator.onAccountAuthenticated(res.data.session.userId)
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
                is RemoteResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.messagePtBr) }
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        val cleanEmail = email.trim()
        val validationError = when {
            !cleanEmail.contains('@') || !cleanEmail.contains('.') -> "Informe um endereço de e-mail válido."
            password.isBlank() -> "Digite sua senha para entrar."
            else -> null
        }
        if (validationError != null) {
            _uiState.update {
                it.copy(
                    errorMessage = validationError,
                    infoMessage = null,
                    confirmationEmail = null,
                    showResendConfirmation = false,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    infoMessage = null,
                    confirmationEmail = null,
                    showResendConfirmation = false,
                )
            }
            when (val res = socialRepo.signIn(cleanEmail, password)) {
                is RemoteResult.Success -> {
                    cloudBackupCoordinator.onAccountAuthenticated(res.data.userId)
                    _uiState.update { it.copy(isLoading = false) }
                }
                is RemoteResult.Error -> {
                    val needsConfirm = res.messagePtBr.contains("Confirme seu e-mail", ignoreCase = true)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = res.messagePtBr,
                            showResendConfirmation = needsConfirm,
                        )
                    }
                }
            }
        }
    }

    fun sendPasswordRecovery(email: String) {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains('@') || !cleanEmail.contains('.')) {
            _uiState.update { it.copy(errorMessage = "Informe um e-mail válido para recuperar a senha.", infoMessage = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = socialRepo.sendPasswordRecovery(cleanEmail)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Enviamos um link de redefinição de senha para $cleanEmail.",
                    )
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun resendConfirmation(email: String) {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains('@') || !cleanEmail.contains('.')) {
            _uiState.update { it.copy(errorMessage = "Informe um e-mail válido para reenviar a confirmação.", infoMessage = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = socialRepo.resendSignupConfirmation(cleanEmail)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "E-mail de confirmação reenviado para $cleanEmail.",
                        showResendConfirmation = false,
                    )
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                infoMessage = null,
                confirmationEmail = null,
                showResendConfirmation = false,
            )
        }
    }
}

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Criar conta, 1=Entrar
    var nameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var recoveryEmailInput by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MascotAvatar(size = 88.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Abacatudo Fit",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Crie sua conta ou entre para salvar seus treinos, check-ins e evolução corporal com segurança.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            FitCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FitSegmentedTabs(
                        options = listOf("Criar conta", "Entrar"),
                        selectedIndex = selectedTab,
                        onSelect = { idx ->
                            selectedTab = idx
                            viewModel.clearFeedback()
                        },
                    )

                    if (selectedTab == 1) {
                        Text(
                            text = "Já usa o Abacatudo Receitas? Use o mesmo e-mail e senha.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (selectedTab == 0) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Nome") },
                            leadingIcon = { Icon(Icons.Outlined.PersonOutline, contentDescription = null) },
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            enabled = !state.isLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("E-mail") },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Senha") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Ocultar senha" else "Mostrar senha",
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (selectedTab == 0) {
                        OutlinedTextField(
                            value = confirmPasswordInput,
                            onValueChange = { confirmPasswordInput = it },
                            label = { Text("Confirmar senha") },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            enabled = !state.isLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (selectedTab == 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = {
                                    recoveryEmailInput = emailInput
                                    showRecoveryDialog = true
                                },
                                enabled = !state.isLoading,
                            ) { Text("Esqueci minha senha") }
                        }
                    }

                    state.errorMessage?.let { err ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                            )
                            if (state.showResendConfirmation && emailInput.contains('@')) {
                                OutlinedButton(
                                    onClick = { viewModel.resendConfirmation(emailInput) },
                                    enabled = !state.isLoading,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Reenviar e-mail de confirmação") }
                            }
                        }
                    }

                    state.infoMessage?.let { info ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = info,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    state.confirmationEmail?.let { pendingEmail ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.MarkEmailRead,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Confirme seu e-mail ($pendingEmail) pelo link enviado e depois toque em Entrar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        emailInput = pendingEmail
                                        selectedTab = 1
                                        viewModel.clearFeedback()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Ir para Entrar") }
                                OutlinedButton(
                                    onClick = { viewModel.resendConfirmation(pendingEmail) },
                                    enabled = !state.isLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Reenviar e-mail") }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (selectedTab == 0) {
                                viewModel.signUp(nameInput, emailInput, passwordInput, confirmPasswordInput)
                            } else {
                                viewModel.signIn(emailInput, passwordInput)
                            }
                        },
                        enabled = !state.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(
                                text = if (selectedTab == 0) "Criar conta e começar" else "Entrar no app",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Você só precisa fazer login uma vez. Sua conta permanece conectada até você optar por trocar de conta.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Recuperar senha") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Informe seu e-mail cadastrado para receber o link de redefinição de senha.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = recoveryEmailInput,
                        onValueChange = { recoveryEmailInput = it },
                        label = { Text("E-mail") },
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = recoveryEmailInput.trim()
                        showRecoveryDialog = false
                        viewModel.sendPasswordRecovery(target)
                    },
                    enabled = recoveryEmailInput.contains('@') && recoveryEmailInput.contains('.'),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Enviar link") }
            },
            dismissButton = { TextButton(onClick = { showRecoveryDialog = false }) { Text("Cancelar") } },
        )
    }
}
