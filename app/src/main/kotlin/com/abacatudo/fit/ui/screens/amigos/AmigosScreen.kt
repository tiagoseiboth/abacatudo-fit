package com.abacatudo.fit.ui.screens.amigos

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.core.social.SocialShareHelper
import com.abacatudo.fit.domain.model.FriendDailyMealsItem
import com.abacatudo.fit.domain.model.FriendSummary
import com.abacatudo.fit.domain.model.GroupSummary
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.MealType
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.ui.components.DailyMealsBreakdownSection
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitEmptyStateCard
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FullScreenCheckinPhotoDialog
import com.abacatudo.fit.ui.components.GroupFeedCheckinCard
import com.abacatudo.fit.ui.components.GroupIconBadge
import com.abacatudo.fit.ui.components.MemberHistoryDialog
import com.abacatudo.fit.ui.components.RealtimeStatusChip
import com.abacatudo.fit.ui.components.SocialAvatar
import com.abacatudo.fit.ui.components.UserSharedMealsDialog
import com.abacatudo.fit.ui.components.WorkoutDetailsDialog
import com.abacatudo.fit.ui.components.formatDecimalPtBr
import com.abacatudo.fit.ui.components.formatIsoDateBr
import com.abacatudo.fit.ui.components.formatRelativeEpochPtBr
import com.abacatudo.fit.ui.components.formatSharedDailyTotalsLine
import com.abacatudo.fit.ui.components.formatShortDateBr
import com.abacatudo.fit.ui.components.workoutCategoryIcon
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmigosScreen(
    viewModel: AmigosViewModel,
    imageCompressor: ImageCompressor,
    onOpenGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var showAddFriendModal by remember { mutableStateOf(false) }
    var showCreateGroupModal by remember { mutableStateOf(false) }
    var showJoinGroupModal by remember { mutableStateOf(false) }
    var showPrivacyModal by remember { mutableStateOf(false) }
    var showNotifPrefsModal by remember { mutableStateOf(false) }
    var showBlockedModal by remember { mutableStateOf(false) }
    var removeFriendTarget by remember { mutableStateOf<FriendSummary?>(null) }
    var blockFriendTarget by remember { mutableStateOf<FriendSummary?>(null) }
    var deleteCheckinTarget by remember { mutableStateOf<WorkoutCheckin?>(null) }
    var mealsDialogTarget by remember { mutableStateOf<FriendDailyMealsItem?>(null) }
    var mealsDialogFriend by remember { mutableStateOf<FriendSummary?>(null) }
    var historyTargetFriend by remember { mutableStateOf<FriendSummary?>(null) }
    var openWorkoutDetails by remember { mutableStateOf<SharedWorkoutDetails?>(null) }
    var fullScreenPhotoTarget by remember { mutableStateOf<GroupWorkoutFeedItem?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                when (val res = imageCompressor.compressAvatarFromUri(context, uri, maxDimensionPx = 512)) {
                    is ImageCompressionResult.Success -> viewModel.uploadMyAvatar(res.jpegBytes)
                    is ImageCompressionResult.Error -> snackbar.showSnackbar(res.messagePtBr)
                }
            }
        }
    }

    LaunchedEffect(state.feedbackMessage, state.errorMessage) {
        val msg = state.feedbackMessage ?: state.errorMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessages()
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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Amigos",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        RealtimeStatusChip(state = state.realtimeState, isSyncing = state.isSyncing)
                    }
                    IconButton(onClick = viewModel::syncNow, enabled = !state.isSyncing) {
                        Icon(Icons.Outlined.CloudSync, contentDescription = "Sincronizar")
                    }
                }
            }

            // Card do perfil social compartilhado
            item {
                val prof = state.myProfile
                val displayName = prof?.displayName?.ifBlank { "Atleta Abacatudo" } ?: "Atleta Abacatudo"
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SocialAvatar(
                                displayName = displayName,
                                avatarPath = prof?.avatarUrl,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                size = 54.dp,
                                modifier = Modifier.clickable {
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = prof?.activityStatus?.takeIf { it.isNotBlank() }
                                        ?: state.userEmail.ifBlank { "Toque na foto para atualizar" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        val inviteCode = prof?.inviteCode.orEmpty()
                        if (inviteCode.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Seu código Abacatudo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(inviteCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(
                                        onClick = {
                                            SocialShareHelper.copyToClipboard(context, "Código Abacatudo", inviteCode)
                                            scope.launch { snackbar.showSnackbar("Código copiado!") }
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar código", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { SocialShareHelper.shareFriendInviteCode(context, displayName, inviteCode) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Compartilhar código", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showPrivacyModal = true },
                                enabled = prof != null,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Privacidade")
                            }
                            OutlinedButton(
                                onClick = { showNotifPrefsModal = true },
                                enabled = prof != null,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Alertas")
                            }
                        }
                    }
                }
            }

            // Sub-abas de navegação do hub Amigos
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AmigosSubTab.entries.forEach { tab ->
                        val badgeCount = when (tab) {
                            AmigosSubTab.FRIENDS -> state.friends.size
                            AmigosSubTab.WORKOUTS -> state.workoutFeedItems.size
                            AmigosSubTab.MEALS -> state.mealFeedEntries.count { it.result.resultDate == state.todayIso }
                            AmigosSubTab.GROUPS -> state.groups.size
                            AmigosSubTab.INVITES -> state.pendingInvitesCount
                            AmigosSubTab.ALERTS -> state.unreadAlertsCount
                        }
                        val label = if (badgeCount > 0) "${tab.labelPtBr} ($badgeCount)" else tab.labelPtBr
                        FilterChip(
                            selected = state.selectedSubTab == tab,
                            onClick = { viewModel.selectSubTab(tab) },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(label) },
                        )
                    }
                }
            }

            when (state.selectedSubTab) {
                AmigosSubTab.FRIENDS -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAddFriendModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Adicionar amigo")
                            }
                            if (state.blockedUsers.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showBlockedModal = true },
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text("Bloqueados (${state.blockedUsers.size})") }
                            }
                        }
                    }

                    if (state.friends.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.Groups,
                                title = "Nenhum amigo conectado ainda",
                                description = "Adicione amigos pelo código ABAC ou e-mail para acompanhar treinos, check-ins e calorias compartilhadas.",
                            )
                        }
                    } else {
                        items(state.friends, key = { it.friendshipId }) { friend ->
                            FriendProgressCard(
                                friend = friend,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                onOpenHistory = { historyTargetFriend = friend },
                                onOpenMeals = { mealsDialogFriend = friend },
                                onRemoveClick = { removeFriendTarget = friend },
                                onBlockClick = { blockFriendTarget = friend },
                            )
                        }
                    }
                }

                AmigosSubTab.WORKOUTS -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = state.selectedWorkoutCategoryFilter == null,
                                    onClick = { viewModel.selectWorkoutCategoryFilter(null) },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text("Todos") },
                                )
                            }
                            items(WorkoutCategory.entries) { cat ->
                                FilterChip(
                                    selected = state.selectedWorkoutCategoryFilter == cat,
                                    onClick = {
                                        viewModel.selectWorkoutCategoryFilter(
                                            if (state.selectedWorkoutCategoryFilter == cat) null else cat,
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text(cat.labelPtBr) },
                                )
                            }
                        }
                    }

                    val feed = state.filteredWorkoutFeedItems
                    if (feed.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.FitnessCenter,
                                title = "Nenhum check-in de treino visível",
                                description = "Quando você ou seus amigos publicarem check-ins com foto nos grupos em comum, eles aparecerão aqui com modalidade, cardio, duração e séries.",
                                actionLabel = if (state.groups.isNotEmpty()) "Ver grupos" else null,
                                onAction = if (state.groups.isNotEmpty()) { { viewModel.selectSubTab(AmigosSubTab.GROUPS) } } else null,
                            )
                        }
                    } else {
                        items(feed, key = { it.checkin.id }) { feedItem ->
                            GroupFeedCheckinCard(
                                item = feedItem,
                                isMine = feedItem.checkin.userId == state.myUserId,
                                avatarRevision = state.avatarRevision,
                                workoutPhotoRevision = state.workoutPhotoRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                onEnsureCheckinPhoto = viewModel::ensureCheckinPhotoCached,
                                onOpenWorkoutDetails = { openWorkoutDetails = it },
                                onOpenFullPhoto = { fullScreenPhotoTarget = it },
                                onDeleteClick = if (feedItem.checkin.userId == state.myUserId) {
                                    { deleteCheckinTarget = feedItem.checkin }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }

                AmigosSubTab.MEALS -> {
                    val myConsent = state.myProfile?.consent
                    if (myConsent != null && (!myConsent.shareResultsEnabled || !myConsent.shareMeals)) {
                        item {
                            FitCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Suas refeições não estão sendo compartilhadas com amigos.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { showPrivacyModal = true }) { Text("Privacidade") }
                                }
                            }
                        }
                    }

                    item {
                        FitCard {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    IconButton(onClick = { viewModel.shiftMealsDate(-1L) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Dia anterior")
                                    }
                                    val dateTitle = if (state.selectedMealsDate == state.todayIso) {
                                        "Hoje • ${formatShortDateBr(state.selectedMealsDate)}"
                                    } else {
                                        formatShortDateBr(state.selectedMealsDate)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(dateTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${state.mealsForSelectedDate.size} participante(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.shiftMealsDate(1L) },
                                        enabled = state.selectedMealsDate < state.todayIso,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Próximo dia")
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = state.selectedMealTypeFilter == null,
                                            onClick = { viewModel.selectMealTypeFilter(null) },
                                            shape = RoundedCornerShape(999.dp),
                                            label = { Text("Todas") },
                                        )
                                    }
                                    items(MealType.entries) { mealType ->
                                        FilterChip(
                                            selected = state.selectedMealTypeFilter == mealType,
                                            onClick = {
                                                viewModel.selectMealTypeFilter(
                                                    if (state.selectedMealTypeFilter == mealType) null else mealType,
                                                )
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            label = { Text(mealType.labelPtBr) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val entries = state.mealsForSelectedDate
                    if (entries.isEmpty()) {
                        val latestDate = state.latestMealFeedDate
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.Restaurant,
                                title = if (state.selectedMealTypeFilter != null) {
                                    "Sem refeições desse tipo nesta data"
                                } else {
                                    "Sem refeições registradas nesta data"
                                },
                                description = "As calorias, macros, água e refeições registradas por amigos no Abacatudo Receitas aparecerão aqui.",
                                actionLabel = if (latestDate != null && latestDate != state.selectedMealsDate) {
                                    "Ver último dia (${formatShortDateBr(latestDate)})"
                                } else {
                                    null
                                },
                                onAction = if (latestDate != null && latestDate != state.selectedMealsDate) {
                                    { viewModel.selectMealsDate(latestDate) }
                                } else {
                                    null
                                },
                            )
                        }
                    } else {
                        items(entries, key = { "${it.profile.userId}_${it.result.resultDate}" }) { entry ->
                            FriendDailyMealsCard(
                                item = entry,
                                filterMealType = state.selectedMealTypeFilter,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                onOpenHistory = { mealsDialogTarget = entry },
                            )
                        }
                    }
                }

                AmigosSubTab.GROUPS -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showCreateGroupModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Criar grupo")
                            }
                            OutlinedButton(
                                onClick = { showJoinGroupModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Entrar por código") }
                        }
                    }

                    if (state.groups.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.Groups,
                                title = "Você ainda não participa de grupos",
                                description = "Crie um grupo ou entre com o código GRP-... para compartilhar treinos, desafios e rankings com o mesmo grupo do Abacatudo Receitas.",
                            )
                        }
                    } else {
                        items(state.groups, key = { it.id }) { grp ->
                            GroupSummaryCard(
                                group = grp,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                onClick = { onOpenGroup(grp.id) },
                            )
                        }
                    }
                }

                AmigosSubTab.INVITES -> {
                    val hasAny = state.incomingGroupInvites.isNotEmpty() ||
                        state.incomingFriendRequests.isNotEmpty() ||
                        state.outgoingFriendRequests.isNotEmpty() ||
                        state.pendingEmailInvites.isNotEmpty()

                    if (!hasAny) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.Email,
                                title = "Nenhum convite pendente",
                                description = "Convites para grupos privados e solicitações de amizade aparecerão aqui.",
                            )
                        }
                    } else {
                        if (state.incomingGroupInvites.isNotEmpty()) {
                            item {
                                Text("Convites para grupos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(state.incomingGroupInvites, key = { it.id }) { inv ->
                                FitCard {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(inv.groupName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Convidado por ${inv.inviterName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.respondGroupInvite(inv.id, accept = true) },
                                                enabled = !state.isBusyAction,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Aceitar")
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.respondGroupInvite(inv.id, accept = false) },
                                                enabled = !state.isBusyAction,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Recusar")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.incomingFriendRequests.isNotEmpty()) {
                            item {
                                Text("Solicitações recebidas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(state.incomingFriendRequests, key = { it.id }) { req ->
                                FitCard {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        SocialAvatar(req.otherUserName, req.otherUserAvatarUrl, state.avatarRevision, viewModel::loadAvatarBytes, 42.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.otherUserName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = if (req.source == "email") "Convite por e-mail" else "Convite por código",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.respondFriendRequest(req.id, true) }, enabled = !state.isBusyAction) {
                                            Icon(Icons.Outlined.Check, contentDescription = "Aceitar", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { viewModel.respondFriendRequest(req.id, false) }, enabled = !state.isBusyAction) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Recusar", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }

                        if (state.outgoingFriendRequests.isNotEmpty()) {
                            item {
                                Text("Solicitações enviadas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(state.outgoingFriendRequests, key = { it.id }) { req ->
                                FitCard {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        SocialAvatar(req.otherUserName, req.otherUserAvatarUrl, state.avatarRevision, viewModel::loadAvatarBytes, 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.otherUserName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("Aguardando resposta", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { viewModel.respondFriendRequest(req.id, false) }, enabled = !state.isBusyAction) {
                                            Text("Cancelar")
                                        }
                                    }
                                }
                            }
                        }

                        if (state.pendingEmailInvites.isNotEmpty()) {
                            item {
                                Text("Convites pendentes por e-mail", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(state.pendingEmailInvites, key = { it.id }) { inv ->
                                FitCard {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Outlined.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(inv.invitedEmailMasked, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Ref.: ${inv.inviteToken}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { viewModel.cancelUserInvite(inv.id) }, enabled = !state.isBusyAction) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Cancelar convite", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AmigosSubTab.ALERTS -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showNotifPrefsModal = true },
                                enabled = state.myProfile != null,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Configurar tipos") }
                            if (state.unreadAlertsCount > 0) {
                                FilledTonalButton(
                                    onClick = viewModel::markAllNotificationsRead,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Marcar lidas") }
                            }
                        }
                    }

                    if (state.notifications.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.Notifications,
                                title = "Sem notificações recentes",
                                description = "Check-ins nos grupos, cutucadas, convites GymBro e mudanças no ranking aparecerão aqui.",
                            )
                        }
                    } else {
                        items(state.notifications, key = { it.id }) { item ->
                            FitCard(
                                containerColor = if (item.isRead) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                },
                                onClick = {
                                    if (!item.isRead) viewModel.markNotificationRead(item.id)
                                    item.groupId?.let(onOpenGroup)
                                },
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        val rel = formatRelativeEpochPtBr(item.createdAtEpochMs)
                                        if (rel.isNotBlank()) {
                                            Text(rel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddFriendModal) {
        AddFriendModal(
            state = state,
            onCodeChange = viewModel::onFriendCodeChange,
            onLookupCode = viewModel::lookupFriendByCode,
            onConfirmCode = {
                viewModel.confirmAddFriendByCode {
                    showAddFriendModal = false
                    viewModel.clearCodeModal()
                }
            },
            onEmailChange = viewModel::onFriendEmailChange,
            onSendEmailInvite = viewModel::sendFriendInviteByEmail,
            loadAvatarBytes = viewModel::loadAvatarBytes,
            onDismiss = {
                showAddFriendModal = false
                viewModel.clearCodeModal()
                viewModel.clearEmailModal()
            },
        )
    }

    if (showCreateGroupModal) {
        CreateGroupModal(
            imageCompressor = imageCompressor,
            isBusy = state.isBusyAction,
            onDismiss = { showCreateGroupModal = false },
            onCreate = { name, desc, iconKey, bytes ->
                viewModel.createGroup(name, desc, iconKey, bytes) { groupId ->
                    showCreateGroupModal = false
                    onOpenGroup(groupId)
                }
            },
        )
    }

    if (showJoinGroupModal) {
        JoinGroupByCodeModal(
            isBusy = state.isBusyAction,
            onDismiss = { showJoinGroupModal = false },
            onJoin = { code ->
                viewModel.joinGroupByCode(code) { groupId ->
                    showJoinGroupModal = false
                    onOpenGroup(groupId)
                }
            },
        )
    }

    if (showPrivacyModal && state.myProfile != null) {
        EditProfilePrivacyModal(
            profile = state.myProfile!!,
            onDismiss = { showPrivacyModal = false },
            onSave = { name, status, consent ->
                viewModel.saveProfileAndPrivacy(name, status, consent)
                showPrivacyModal = false
            },
        )
    }

    if (showNotifPrefsModal && state.myProfile != null) {
        NotificationPrefsModal(
            prefs = state.myProfile!!.notificationPreferences,
            onDismiss = { showNotifPrefsModal = false },
            onSave = { prefs ->
                viewModel.saveNotificationPreferences(prefs)
                showNotifPrefsModal = false
            },
        )
    }

    if (showBlockedModal) {
        BlockedUsersModal(
            blocked = state.blockedUsers,
            onUnblock = viewModel::unblockUser,
            onDismiss = { showBlockedModal = false },
        )
    }

    removeFriendTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeFriendTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remover amigo?") },
            text = { Text("${target.profile.displayName} deixará de aparecer na sua lista de amigos.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeFriend(target.profile.userId)
                        removeFriendTarget = null
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { removeFriendTarget = null }) { Text("Cancelar") } },
        )
    }

    blockFriendTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { blockFriendTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Bloquear usuário?") },
            text = { Text("Você não verá mais dados ou check-ins de ${target.profile.displayName}.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.blockUser(target.profile.userId)
                        blockFriendTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Bloquear") }
            },
            dismissButton = { TextButton(onClick = { blockFriendTarget = null }) { Text("Cancelar") } },
        )
    }

    deleteCheckinTarget?.let { chk ->
        AlertDialog(
            onDismissRequest = { deleteCheckinTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remover check-in?") },
            text = { Text("O check-in de ${chk.category.labelPtBr} (${formatIsoDateBr(chk.workoutDate)}) será removido dos grupos.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMyCheckin(chk.id)
                        deleteCheckinTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { deleteCheckinTarget = null }) { Text("Cancelar") } },
        )
    }

    mealsDialogTarget?.let { item ->
        val allForUser = if (item.isMe) {
            state.mealFeedEntries.filter { it.isMe }.map { it.result }
        } else {
            state.friends.firstOrNull { it.profile.userId == item.profile.userId }?.recentResults
                ?: listOf(item.result)
        }
        UserSharedMealsDialog(
            profile = item.profile,
            isMe = item.isMe,
            results = allForUser,
            initialDate = item.result.resultDate,
            onDismiss = { mealsDialogTarget = null },
        )
    }

    mealsDialogFriend?.let { friend ->
        UserSharedMealsDialog(
            profile = friend.profile,
            isMe = false,
            results = friend.recentResults,
            onDismiss = { mealsDialogFriend = null },
        )
    }

    historyTargetFriend?.let { friend ->
        MemberHistoryDialog(
            profile = friend.profile,
            isMe = false,
            dietResults = friend.recentResults,
            workoutCheckins = friend.recentWorkoutCheckins,
            workoutPhotoRevision = state.workoutPhotoRevision,
            onEnsureCheckinPhoto = viewModel::ensureCheckinPhotoCached,
            onOpenWorkoutDetails = { openWorkoutDetails = it },
            onOpenFullPhoto = { fullScreenPhotoTarget = it },
            onDismiss = { historyTargetFriend = null },
        )
    }

    openWorkoutDetails?.let { details ->
        WorkoutDetailsDialog(details = details, onDismiss = { openWorkoutDetails = null })
    }

    fullScreenPhotoTarget?.let { item ->
        FullScreenCheckinPhotoDialog(
            checkin = item.checkin,
            authorName = item.author.displayName,
            photoRevision = state.workoutPhotoRevision,
            onEnsureCached = viewModel::ensureCheckinPhotoCached,
            onDismiss = { fullScreenPhotoTarget = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FriendProgressCard(
    friend: FriendSummary,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onOpenHistory: () -> Unit,
    onOpenMeals: () -> Unit,
    onRemoveClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
    val latestNutrition = friend.latestResult
    val latestWorkout = friend.latestWorkoutCheckin
    val mealsCount = latestNutrition?.meals?.size ?: 0

    FitCard(onClick = onOpenHistory) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SocialAvatar(
                    displayName = friend.profile.displayName,
                    avatarPath = friend.profile.avatarUrl,
                    avatarRevision = avatarRevision,
                    loadAvatarBytes = loadAvatarBytes,
                    size = 46.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = friend.profile.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = friend.profile.activityStatus.takeIf { it.isNotBlank() }
                        ?: latestWorkout?.let { "Último treino: ${formatShortDateBr(it.workoutDate)}" }
                        ?: latestNutrition?.let { "Dieta em ${formatShortDateBr(it.resultDate)}" }
                        ?: "Sem registros recentes"
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRemoveClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.PersonRemove, contentDescription = "Remover amigo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onBlockClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Block, contentDescription = "Bloquear", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }

            // Resumo de treinos compartilhados em grupos mútuos
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (latestWorkout != null) {
                        val title = latestWorkout.workoutDetails?.title?.takeIf { it.isNotBlank() }
                            ?: latestWorkout.category.labelPtBr
                        val dur = latestWorkout.durationMin?.let { " • $it min" }.orEmpty()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = workoutCategoryIcon(latestWorkout.category),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "$title (${latestWorkout.category.labelPtBr})$dur",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatShortDateBr(latestWorkout.workoutDate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FitPillBadge(text = "${friend.workoutsLast7Days} treino(s) (7d)")
                            if (friend.didCardioLast7Days) {
                                FitPillBadge(
                                    text = "Cardio ✓",
                                    containerColor = LocalAbacatudoFitColors.current.warmupColor.copy(alpha = 0.16f),
                                    contentColor = LocalAbacatudoFitColors.current.warmupColor,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Sem check-ins de treino visíveis em grupos mútuos.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Resumo nutricional vindo do Abacatudo Receitas (quando disponível)
            if (latestNutrition != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FitMetricTile(
                        value = latestNutrition.adherencePercent?.let { "${it.roundToInt()}%" } ?: "–",
                        label = "Aderência",
                        highlighted = true,
                        modifier = Modifier.weight(1f),
                    )
                    FitMetricTile(
                        value = "${friend.activeStreakDays}d",
                        label = "Sequência",
                        modifier = Modifier.weight(1f),
                    )
                    FitMetricTile(
                        value = "${friend.loggedDaysLast7}d",
                        label = "7 dias",
                        modifier = Modifier.weight(1f),
                    )
                }

                val nutriLine = buildString {
                    append(formatSharedDailyTotalsLine(latestNutrition))
                    latestNutrition.weightDeltaKg?.let { d ->
                        if (isNotEmpty()) append(" • ")
                        val sign = if (d > 0) "+" else ""
                        append("${sign}${formatDecimalPtBr(d)} kg")
                    }
                }
                if (nutriLine.isNotBlank()) {
                    Text(
                        text = nutriLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onOpenHistory) {
                    Text("Ver progresso")
                }
                if (friend.profile.consent.shareResultsEnabled && friend.profile.consent.shareMeals && mealsCount > 0) {
                    OutlinedButton(onClick = onOpenMeals, shape = RoundedCornerShape(10.dp)) {
                        Text("Refeições ($mealsCount)")
                    }
                } else if (latestNutrition != null && (!friend.profile.consent.shareResultsEnabled || !friend.profile.consent.shareMeals)) {
                    Text(
                        text = "Refeições ocultas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendDailyMealsCard(
    item: FriendDailyMealsItem,
    filterMealType: MealType?,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onOpenHistory: () -> Unit,
) {
    FitCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenHistory),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SocialAvatar(
                    displayName = item.profile.displayName,
                    avatarPath = item.profile.avatarUrl,
                    avatarRevision = avatarRevision,
                    loadAvatarBytes = loadAvatarBytes,
                    size = 42.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (item.isMe) "${item.profile.displayName} (Você)" else item.profile.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    val totals = formatSharedDailyTotalsLine(item.result)
                    if (totals.isNotBlank()) {
                        Text(
                            text = totals,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "Histórico",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            DailyMealsBreakdownSection(meals = item.result.meals, filterMealType = filterMealType)
        }
    }
}

@Composable
private fun GroupSummaryCard(
    group: GroupSummary,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onClick: () -> Unit,
) {
    FitCard(onClick = onClick) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GroupIconBadge(
                iconKey = group.iconKey,
                imageUrl = group.imageUrl,
                name = group.name,
                avatarRevision = avatarRevision,
                loadAvatarBytes = loadAvatarBytes,
                size = 50.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    FitPillBadge(
                        text = group.myRole.labelPtBr,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (group.description.isNotBlank()) {
                    Text(
                        text = group.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${group.memberCount} participante(s) • Cód. ${group.inviteCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Abrir grupo",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
