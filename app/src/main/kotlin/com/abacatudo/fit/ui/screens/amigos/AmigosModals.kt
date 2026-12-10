package com.abacatudo.fit.ui.screens.amigos

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.core.social.SocialShareHelper
import com.abacatudo.fit.domain.model.BlockedUserItem
import com.abacatudo.fit.domain.model.EmailInviteOutcome
import com.abacatudo.fit.domain.model.GroupIconOption
import com.abacatudo.fit.domain.model.InviteRelationshipState
import com.abacatudo.fit.domain.model.NotificationPreferences
import com.abacatudo.fit.domain.model.PrivacyConsentSettings
import com.abacatudo.fit.domain.model.SocialNotificationType
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FitSegmentedTabs
import com.abacatudo.fit.ui.components.SocialAvatar
import com.abacatudo.fit.ui.components.groupIconVector
import kotlinx.coroutines.launch

@Composable
fun AddFriendModal(
    state: AmigosUiState,
    onCodeChange: (String) -> Unit,
    onLookupCode: () -> Unit,
    onConfirmCode: () -> Unit,
    onEmailChange: (String) -> Unit,
    onSendEmailInvite: () -> Unit,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var modeTab by remember { mutableIntStateOf(0) } // 0=Por código, 1=Por e-mail

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Adicionar amigo") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FitSegmentedTabs(
                    options = listOf("Por código", "Por e-mail"),
                    selectedIndex = modeTab,
                    onSelect = { modeTab = it },
                )

                if (modeTab == 0) {
                    OutlinedTextField(
                        value = state.friendCodeInput,
                        onValueChange = onCodeChange,
                        label = { Text("Código do amigo (ex: ABAC-123456)") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = onLookupCode,
                        enabled = !state.isLookingUpCode && state.friendCodeInput.trim().length >= 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (state.isLookingUpCode) "Buscando..." else "Buscar usuário") }

                    state.codeLookupError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    state.codePreview?.let { preview ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SocialAvatar(
                                    displayName = preview.displayName,
                                    avatarPath = preview.avatarUrl,
                                    avatarRevision = state.avatarRevision,
                                    loadAvatarBytes = loadAvatarBytes,
                                    size = 40.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preview.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (preview.activityStatus.isNotBlank()) {
                                        Text(preview.activityStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        if (preview.relationshipState == InviteRelationshipState.NONE ||
                            preview.relationshipState == InviteRelationshipState.PENDING_INCOMING
                        ) {
                            Button(
                                onClick = onConfirmCode,
                                enabled = !state.isLookingUpCode,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Confirmar e adicionar") }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = state.friendEmailInput,
                        onValueChange = onEmailChange,
                        label = { Text("E-mail do amigo") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = onSendEmailInvite,
                        enabled = !state.isSendingEmailInvite && state.friendEmailInput.contains("@"),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (state.isSendingEmailInvite) "Enviando..." else "Enviar convite") }

                    state.emailInviteError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    state.emailInviteResult?.let { res ->
                        if (res.outcome == EmailInviteOutcome.INVITE_RECORDED) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${res.maskedEmail} ainda não tem conta Abacatudo. O convite foi salvo e você pode enviar o link agora:",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            SocialShareHelper.openEmailSignupInvite(
                                                context = context,
                                                targetEmail = state.friendEmailInput.trim(),
                                                inviterName = state.myProfile?.displayName.orEmpty(),
                                                personalCode = state.myProfile?.inviteCode.orEmpty(),
                                                inviteToken = res.inviteToken,
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Enviar link por e-mail")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateGroupModal(
    imageCompressor: ImageCompressor,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, iconKey: String, imageBytes: ByteArray?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf(GroupIconOption.FITNESS.key) }
    var imageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var imageErr by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                imageErr = null
                when (val res = imageCompressor.compressAvatarFromUri(context, uri, maxDimensionPx = 640)) {
                    is ImageCompressionResult.Success -> imageBytes = res.jpegBytes
                    is ImageCompressionResult.Error -> imageErr = res.messagePtBr
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Criar grupo privado") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("Nome do grupo") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(160) },
                        label = { Text("Descrição (opcional)") },
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Text("Ícone do grupo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        GroupIconOption.entries.forEach { opt ->
                            FilterChip(
                                selected = iconKey == opt.key,
                                onClick = { iconKey = opt.key },
                                shape = RoundedCornerShape(999.dp),
                                leadingIcon = { Icon(groupIconVector(opt.key), contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(opt.labelPtBr) },
                            )
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (imageBytes == null) "Escolher foto do grupo (opcional)" else "Foto selecionada ✓")
                    }
                    imageErr?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim(), description.trim(), iconKey, imageBytes) },
                enabled = !isBusy && name.trim().length >= 2,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun JoinGroupByCodeModal(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Entrar em grupo por código") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Código do grupo (ex: GRP-123456)") },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code.trim()) },
                enabled = !isBusy && code.trim().length >= 4,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Entrar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun EditProfilePrivacyModal(
    profile: SocialProfile,
    onDismiss: () -> Unit,
    onSave: (displayName: String, activityStatus: String, consent: PrivacyConsentSettings) -> Unit,
) {
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var status by remember(profile.activityStatus) { mutableStateOf(profile.activityStatus) }
    var shareResults by remember(profile.consent) { mutableStateOf(profile.consent.shareResultsEnabled) }
    var shareCalories by remember(profile.consent) { mutableStateOf(profile.consent.shareCalories) }
    var shareMacros by remember(profile.consent) { mutableStateOf(profile.consent.shareMacros) }
    var shareWater by remember(profile.consent) { mutableStateOf(profile.consent.shareWater) }
    var shareBodyMetrics by remember(profile.consent) { mutableStateOf(profile.consent.shareBodyMetrics) }
    var shareMeals by remember(profile.consent) { mutableStateOf(profile.consent.shareMeals) }
    var shareActivityStatus by remember(profile.consent) { mutableStateOf(profile.consent.shareActivityStatus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Perfil e privacidade") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(50) },
                        label = { Text("Nome exibido") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.size(6.dp))
                    OutlinedTextField(
                        value = status,
                        onValueChange = { status = it.take(80) },
                        label = { Text("Recado ou objetivo atual") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    ConsentSwitchRow("Compartilhar progresso com amigos", shareResults) { shareResults = it }
                    ConsentSwitchRow("Calorias e metas", shareCalories, enabled = shareResults) { shareCalories = it }
                    ConsentSwitchRow("Macronutrientes", shareMacros, enabled = shareResults) { shareMacros = it }
                    ConsentSwitchRow("Hidratação (água)", shareWater, enabled = shareResults) { shareWater = it }
                    ConsentSwitchRow("Refeições detalhadas", shareMeals, enabled = shareResults) { shareMeals = it }
                    ConsentSwitchRow("Peso e % de gordura", shareBodyMetrics, enabled = shareResults) { shareBodyMetrics = it }
                    ConsentSwitchRow("Exibir recado de status", shareActivityStatus) { shareActivityStatus = it }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        displayName.trim(),
                        status.trim(),
                        PrivacyConsentSettings(
                            shareResultsEnabled = shareResults,
                            shareCalories = shareCalories,
                            shareMacros = shareMacros,
                            shareWater = shareWater,
                            shareBodyMetrics = shareBodyMetrics,
                            shareActivityStatus = shareActivityStatus,
                            shareMeals = shareMeals,
                        ),
                    )
                },
                enabled = displayName.trim().length >= 2,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun NotificationPrefsModal(
    prefs: NotificationPreferences,
    onDismiss: () -> Unit,
    onSave: (NotificationPreferences) -> Unit,
) {
    var current by remember(prefs) { mutableStateOf(prefs) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Alertas sociais") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    ConsentSwitchRow(SocialNotificationType.WORKOUT_CHECKIN.labelPtBr, current.workoutCheckin) { current = current.copy(workoutCheckin = it) }
                    ConsentSwitchRow(SocialNotificationType.WORKOUT_NUDGE.labelPtBr, current.workoutNudge) { current = current.copy(workoutNudge = it) }
                    ConsentSwitchRow(SocialNotificationType.MEETUP_INVITE.labelPtBr, current.meetupInvite) { current = current.copy(meetupInvite = it) }
                    ConsentSwitchRow(SocialNotificationType.MEETUP_RESPONSE.labelPtBr, current.meetupResponse) { current = current.copy(meetupResponse = it) }
                    ConsentSwitchRow(SocialNotificationType.CHALLENGE_CREATED.labelPtBr, current.challengeCreated) { current = current.copy(challengeCreated = it) }
                    ConsentSwitchRow(SocialNotificationType.FRIEND_REQUEST.labelPtBr, current.friendRequest) { current = current.copy(friendRequest = it) }
                    ConsentSwitchRow(SocialNotificationType.FRIEND_ACCEPTED.labelPtBr, current.friendAccepted) { current = current.copy(friendAccepted = it) }
                    ConsentSwitchRow(SocialNotificationType.GROUP_INVITE.labelPtBr, current.groupInvite) { current = current.copy(groupInvite = it) }
                    ConsentSwitchRow(SocialNotificationType.GROUP_MEMBER_JOINED.labelPtBr, current.groupMemberJoined) { current = current.copy(groupMemberJoined = it) }
                    ConsentSwitchRow(SocialNotificationType.FRIEND_RESULT.labelPtBr, current.friendResult) { current = current.copy(friendResult = it) }
                    ConsentSwitchRow(SocialNotificationType.RANKING_CHANGED.labelPtBr, current.rankingChanged) { current = current.copy(rankingChanged = it) }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(current) }, shape = RoundedCornerShape(12.dp)) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun BlockedUsersModal(
    blocked: List<BlockedUserItem>,
    onUnblock: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Usuários bloqueados") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (blocked.isEmpty()) {
                    Text("Nenhum usuário bloqueado.", style = MaterialTheme.typography.bodySmall)
                } else {
                    blocked.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(item.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                OutlinedButton(
                                    onClick = { onUnblock(item.blockedUserId) },
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Desbloquear")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@Composable
private fun ConsentSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
