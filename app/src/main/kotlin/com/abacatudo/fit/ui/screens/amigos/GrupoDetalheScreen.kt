package com.abacatudo.fit.ui.screens.amigos

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.core.social.SocialShareHelper
import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.ChallengeParticipantProgress
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupIconOption
import com.abacatudo.fit.domain.model.GroupMemberItem
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.GroupSummary
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.MeetupRsvpStatus
import com.abacatudo.fit.domain.model.MemberRankingRow
import com.abacatudo.fit.domain.model.RankingCriterion
import com.abacatudo.fit.domain.model.RankingPeriod
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutMeetup
import com.abacatudo.fit.domain.model.WorkoutMemberRankingRow
import com.abacatudo.fit.domain.model.WorkoutRankingCriterion
import com.abacatudo.fit.ui.components.CreateWorkoutCheckinDialog
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitEmptyStateCard
import com.abacatudo.fit.ui.components.FitMetricTile
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.FitSegmentedTabs
import com.abacatudo.fit.ui.components.FullScreenCheckinPhotoDialog
import com.abacatudo.fit.ui.components.GroupComparisonBarChart
import com.abacatudo.fit.ui.components.GroupFeedCheckinCard
import com.abacatudo.fit.ui.components.GroupIconBadge
import com.abacatudo.fit.ui.components.MemberHistoryDialog
import com.abacatudo.fit.ui.components.RealtimeStatusChip
import com.abacatudo.fit.ui.components.SocialAvatar
import com.abacatudo.fit.ui.components.WorkoutComparisonBarChart
import com.abacatudo.fit.ui.components.WorkoutDetailsDialog
import com.abacatudo.fit.ui.components.formatDecimalPtBr
import com.abacatudo.fit.ui.components.formatDietCriterionValue
import com.abacatudo.fit.ui.components.formatShortDateBr
import com.abacatudo.fit.ui.components.groupIconVector
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GrupoDetalheScreen(
    viewModel: GrupoDetalheViewModel,
    imageCompressor: ImageCompressor,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var showInviteFriendModal by remember { mutableStateOf(false) }
    var showEditGroupModal by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var manageMemberTarget by remember { mutableStateOf<GroupMemberItem?>(null) }
    var showCreateCheckinModal by remember { mutableStateOf(false) }
    var showCreateChallengeModal by remember { mutableStateOf(false) }
    var showCreateMeetupModal by remember { mutableStateOf(false) }
    var deleteCheckinTarget by remember { mutableStateOf<WorkoutCheckin?>(null) }
    var deleteChallengeTarget by remember { mutableStateOf<GroupChallenge?>(null) }
    var deleteMeetupTarget by remember { mutableStateOf<WorkoutMeetup?>(null) }
    var historyMemberTarget by remember { mutableStateOf<GroupMemberItem?>(null) }
    var openWorkoutDetails by remember { mutableStateOf<SharedWorkoutDetails?>(null) }
    var fullScreenPhotoTarget by remember { mutableStateOf<GroupWorkoutFeedItem?>(null) }

    LaunchedEffect(state.leftOrDeleted) {
        if (state.leftOrDeleted) onBack()
    }

    LaunchedEffect(state.feedbackMessage, state.errorMessage) {
        val msg = state.feedbackMessage ?: state.errorMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessages()
    }

    val grp = state.group
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(grp?.name ?: "Grupo", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (grp != null) {
                        IconButton(
                            onClick = { SocialShareHelper.shareGroupInviteCode(context, grp.name, grp.inviteCode) },
                        ) { Icon(Icons.Outlined.Share, contentDescription = "Compartilhar código") }
                        if (state.myRole.isAdminOrOwner) {
                            IconButton(onClick = { showInviteFriendModal = true }) {
                                Icon(Icons.Outlined.PersonAdd, contentDescription = "Convidar amigo")
                            }
                            IconButton(onClick = { showEditGroupModal = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Editar grupo")
                            }
                        }
                        IconButton(onClick = viewModel::refresh, enabled = !state.isSyncing) {
                            Icon(Icons.Outlined.CloudSync, contentDescription = "Atualizar")
                        }
                        IconButton(onClick = { showLeaveDialog = true }) {
                            Icon(Icons.AutoMirrored.Outlined.ExitToApp, contentDescription = "Sair do grupo")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (grp == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                FitEmptyStateCard(
                    icon = Icons.Outlined.Group,
                    title = "Grupo indisponível",
                    description = "Não encontramos este grupo ou você saiu dele recentemente.",
                    actionLabel = "Voltar",
                    onAction = onBack,
                )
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
            // Cabeçalho do grupo
            item {
                FitCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GroupIconBadge(
                                iconKey = grp.iconKey,
                                imageUrl = grp.imageUrl,
                                name = grp.name,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                size = 54.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(grp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (grp.description.isNotBlank()) {
                                    Text(grp.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "${grp.memberCount} participante(s) • ${grp.myRole.labelPtBr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RealtimeStatusChip(state = state.realtimeState, isSyncing = state.isSyncing)
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    SocialShareHelper.copyToClipboard(context, "Código do grupo", grp.inviteCode)
                                    scope.launch { snackbar.showSnackbar("Código do grupo copiado!") }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Código: ${grp.inviteCode}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar código", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Sub-abas do grupo
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GroupDetailSubTab.entries.forEach { tab ->
                        val countLabel = when (tab) {
                            GroupDetailSubTab.FEED -> if (state.feedItems.isNotEmpty()) "${tab.labelPtBr} (${state.feedItems.size})" else tab.labelPtBr
                            GroupDetailSubTab.CHALLENGES -> if (state.challengesWithProgress.isNotEmpty()) "${tab.labelPtBr} (${state.challengesWithProgress.size})" else tab.labelPtBr
                            GroupDetailSubTab.MEETUPS -> if (state.meetups.isNotEmpty()) "${tab.labelPtBr} (${state.meetups.size})" else tab.labelPtBr
                            GroupDetailSubTab.RANKING -> tab.labelPtBr
                        }
                        FilterChip(
                            selected = state.selectedSubTab == tab,
                            onClick = { viewModel.selectSubTab(tab) },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(countLabel) },
                        )
                    }
                }
            }

            when (state.selectedSubTab) {
                GroupDetailSubTab.FEED -> {
                    item {
                        Button(
                            onClick = { showCreateCheckinModal = true },
                            enabled = !state.isWorking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Confirmar treino com foto neste grupo")
                        }
                    }

                    if (state.nudgeCandidatesToday.isNotEmpty()) {
                        item {
                            FitCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text("Treino previsto hoje sem check-in", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    state.nudgeCandidatesToday.forEach { cand ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            SocialAvatar(
                                                displayName = cand.member.profile.displayName,
                                                avatarPath = cand.member.profile.avatarUrl,
                                                avatarRevision = state.avatarRevision,
                                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                                size = 34.dp,
                                            )
                                            Text(
                                                text = cand.member.profile.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            FilledTonalButton(
                                                onClick = { viewModel.sendNudge(cand.member.profile.userId) },
                                                enabled = !cand.alreadyNudgedToday && !state.isWorking,
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Text(if (cand.alreadyNudgedToday) "Cutucado hoje" else "Cutucar")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.feedItems.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.FitnessCenter,
                                title = "Nenhum check-in neste grupo ainda",
                                description = "Publique uma foto após seu treino para iniciar o feed e os rankings com os amigos.",
                            )
                        }
                    } else {
                        items(state.feedItems, key = { it.checkin.id }) { feedItem ->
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

                GroupDetailSubTab.CHALLENGES -> {
                    item {
                        Button(
                            onClick = { showCreateChallengeModal = true },
                            enabled = !state.isWorking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Criar novo desafio no grupo")
                        }
                    }

                    if (state.challengesWithProgress.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.EmojiEvents,
                                title = "Nenhum desafio ativo",
                                description = "Crie um desafio de frequência (ex: 12 check-ins em 30 dias) para competir com os amigos.",
                            )
                        }
                    } else {
                        items(state.challengesWithProgress, key = { it.first.id }) { (ch, progressList) ->
                            val canDelete = ch.createdBy == state.myUserId || state.myRole.isAdminOrOwner
                            FitCard {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "Meta: ${ch.targetCount} (${ch.countMode.labelPtBr}) • ${formatShortDateBr(ch.startDate)} até ${formatShortDateBr(ch.endDate)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (canDelete) {
                                            IconButton(onClick = { deleteChallengeTarget = ch }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover desafio", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    progressList.forEach { prog ->
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(prog.member.profile.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                                Text(
                                                    text = "${prog.currentCount}/${prog.targetCount}" + if (prog.completed) " ✓" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (prog.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { (prog.percent / 100.0).toFloat().coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(999.dp)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GroupDetailSubTab.RANKING -> {
                    item {
                        FitCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FitSegmentedTabs(
                                    options = GroupRankingMode.entries.map { it.labelPtBr },
                                    selectedIndex = GroupRankingMode.entries.indexOf(state.selectedRankingMode).coerceAtLeast(0),
                                    onSelect = { idx -> viewModel.selectRankingMode(GroupRankingMode.entries[idx]) },
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RankingPeriod.entries.forEach { p ->
                                        FilterChip(
                                            selected = state.selectedPeriod == p,
                                            onClick = { viewModel.selectPeriod(p) },
                                            shape = RoundedCornerShape(999.dp),
                                            label = { Text(p.labelPtBr) },
                                        )
                                    }
                                }
                                if (state.selectedRankingMode == GroupRankingMode.WORKOUT) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        WorkoutRankingCriterion.entries.forEach { crit ->
                                            FilterChip(
                                                selected = state.selectedWorkoutCriterion == crit,
                                                onClick = { viewModel.selectWorkoutCriterion(crit) },
                                                shape = RoundedCornerShape(999.dp),
                                                label = { Text(crit.labelPtBr) },
                                            )
                                        }
                                    }
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        RankingCriterion.entries.forEach { crit ->
                                            FilterChip(
                                                selected = state.selectedCriterion == crit,
                                                onClick = { viewModel.selectCriterion(crit) },
                                                shape = RoundedCornerShape(999.dp),
                                                label = { Text(crit.labelPtBr) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.selectedRankingMode == GroupRankingMode.WORKOUT) {
                        if (state.workoutRankingRows.any { it.hasRealData }) {
                            item {
                                FitCard {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text("Constância de Treinos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        WorkoutComparisonBarChart(state.workoutRankingRows, state.selectedWorkoutCriterion)
                                    }
                                }
                            }
                        }
                        items(state.workoutRankingRows, key = { "w_${it.member.profile.userId}" }) { row ->
                            WorkoutRankingMemberCard(
                                row = row,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                onClick = { historyMemberTarget = row.member },
                            )
                        }
                    } else {
                        state.collectiveStats?.let { stats ->
                            item {
                                FitCard {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text("Dashboard Comparativo do Grupo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            FitMetricTile("${stats.activeMembersCount}/${stats.totalMembersCount}", "Ativos", highlighted = true, modifier = Modifier.weight(1f))
                                            FitMetricTile(stats.totalLoggedDays.toString(), "Dias reg.", modifier = Modifier.weight(1f))
                                            FitMetricTile(stats.averageAdherencePercent?.let { "${it.roundToInt()}%" } ?: "–", "Média", modifier = Modifier.weight(1f))
                                            FitMetricTile("${formatDecimalPtBr(stats.totalWaterMl / 1000.0)} L", "Água", modifier = Modifier.weight(1f))
                                        }
                                        GroupComparisonBarChart(state.rankingRows, state.selectedCriterion)
                                    }
                                }
                            }
                        }
                        items(state.rankingRows, key = { "d_${it.member.profile.userId}" }) { row ->
                            RankingMemberCard(
                                row = row,
                                criterion = state.selectedCriterion,
                                avatarRevision = state.avatarRevision,
                                loadAvatarBytes = viewModel::loadAvatarBytes,
                                onClick = { historyMemberTarget = row.member },
                            )
                        }
                    }
                }

                GroupDetailSubTab.MEETUPS -> {
                    item {
                        Button(
                            onClick = { showCreateMeetupModal = true },
                            enabled = !state.isWorking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Chamar GymBro (agendar treino junto)")
                        }
                    }

                    if (state.meetups.isEmpty()) {
                        item {
                            FitEmptyStateCard(
                                icon = Icons.Outlined.Group,
                                title = "Nenhum treino junto agendado",
                                description = "Chame os membros do grupo para treinar no mesmo horário e confirme presenças.",
                            )
                        }
                    } else {
                        items(state.meetups, key = { it.id }) { meetup ->
                            val canDelete = meetup.creatorId == state.myUserId || state.myRole.isAdminOrOwner
                            val goingCount = meetup.rsvps.count { it.status == MeetupRsvpStatus.GOING }
                            FitCard {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(meetup.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${formatShortDateBr(meetup.scheduledDate)} às ${meetup.scheduledTime} • por ${meetup.creatorName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (meetup.locationNote.isNotBlank()) {
                                                Text(meetup.locationNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (canDelete) {
                                            IconButton(onClick = { deleteMeetupTarget = meetup }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    FitPillBadge(text = "Confirmados: $goingCount participante(s)")

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val isGoing = meetup.myRsvpStatus == MeetupRsvpStatus.GOING
                                        val isDeclined = meetup.myRsvpStatus == MeetupRsvpStatus.DECLINED
                                        if (isGoing) {
                                            Button(
                                                onClick = { viewModel.respondMeetup(meetup.id, MeetupRsvpStatus.GOING) },
                                                enabled = !state.isWorking,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Vou ✓")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { viewModel.respondMeetup(meetup.id, MeetupRsvpStatus.GOING) },
                                                enabled = !state.isWorking,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Vou") }
                                        }

                                        if (isDeclined) {
                                            FilledTonalButton(
                                                onClick = { viewModel.respondMeetup(meetup.id, MeetupRsvpStatus.DECLINED) },
                                                enabled = !state.isWorking,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Não posso ✓") }
                                        } else {
                                            OutlinedButton(
                                                onClick = { viewModel.respondMeetup(meetup.id, MeetupRsvpStatus.DECLINED) },
                                                enabled = !state.isWorking,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Não posso") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Seção persistente de participantes e permissões
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Participantes e Permissões (${state.members.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(state.members, key = { "mem_${it.profile.userId}" }) { member ->
                val isSelf = member.profile.userId == state.myUserId
                val canManage = !isSelf && (
                    state.myRole == GroupRole.OWNER ||
                        (state.myRole == GroupRole.ADMIN && member.role == GroupRole.MEMBER)
                    )
                FitCard(onClick = { historyMemberTarget = member }) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SocialAvatar(member.profile.displayName, member.profile.avatarUrl, state.avatarRevision, viewModel::loadAvatarBytes, 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSelf) "${member.profile.displayName} (Você)" else member.profile.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(member.role.labelPtBr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (canManage) {
                            IconButton(onClick = { manageMemberTarget = member }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Outlined.Shield, contentDescription = "Gerenciar participante", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showCreateCheckinModal && grp != null) {
        CreateWorkoutCheckinDialog(
            availableGroups = state.availableGroupsForCheckin,
            defaultGroupId = grp.id,
            imageCompressor = imageCompressor,
            onDismiss = { showCreateCheckinModal = false },
            onSubmit = { date, cat, dur, cap, bytes, src, exif, groups ->
                showCreateCheckinModal = false
                viewModel.createWorkoutCheckin(date, cat, dur, cap, bytes, src, exif, groups)
            },
        )
    }

    if (showCreateChallengeModal) {
        CreateChallengeModal(
            onDismiss = { showCreateChallengeModal = false },
            onCreate = { title, target, mode, start, end ->
                showCreateChallengeModal = false
                viewModel.createChallenge(title, target, mode, start, end)
            },
        )
    }

    if (showCreateMeetupModal) {
        CreateMeetupModal(
            members = state.members.filter { it.profile.userId != state.myUserId },
            onDismiss = { showCreateMeetupModal = false },
            onCreate = { title, date, time, loc, invitees ->
                showCreateMeetupModal = false
                viewModel.createMeetup(title, date, time, loc, invitees)
            },
        )
    }

    if (showInviteFriendModal) {
        InviteFriendToGroupModal(
            friendsToInvite = state.friendsToInvite,
            avatarRevision = state.avatarRevision,
            loadAvatarBytes = viewModel::loadAvatarBytes,
            onInvite = { friendId ->
                showInviteFriendModal = false
                viewModel.inviteFriend(friendId)
            },
            onDismiss = { showInviteFriendModal = false },
        )
    }

    if (showEditGroupModal && grp != null) {
        EditGroupModal(
            group = grp,
            imageCompressor = imageCompressor,
            onSave = { name, desc, iconKey ->
                showEditGroupModal = false
                viewModel.updateGroupDetails(name, desc, iconKey)
            },
            onUploadCover = { bytes -> viewModel.uploadGroupAvatar(bytes) },
            onDismiss = { showEditGroupModal = false },
        )
    }

    manageMemberTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { manageMemberTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Gerenciar ${target.profile.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.myRole == GroupRole.OWNER && target.role != GroupRole.ADMIN) {
                        OutlinedButton(
                            onClick = {
                                viewModel.updateMemberRole(target.profile.userId, GroupRole.ADMIN)
                                manageMemberTarget = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Promover a Admin") }
                    }
                    if (state.myRole == GroupRole.OWNER && target.role == GroupRole.ADMIN) {
                        OutlinedButton(
                            onClick = {
                                viewModel.updateMemberRole(target.profile.userId, GroupRole.MEMBER)
                                manageMemberTarget = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Rebaixar para Membro") }
                    }
                    if (state.myRole == GroupRole.OWNER) {
                        OutlinedButton(
                            onClick = {
                                viewModel.updateMemberRole(target.profile.userId, GroupRole.OWNER)
                                manageMemberTarget = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Transferir posse de Dono") }
                    }
                    Button(
                        onClick = {
                            viewModel.removeMember(target.profile.userId)
                            manageMemberTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Remover do grupo") }
                }
            },
            confirmButton = { TextButton(onClick = { manageMemberTarget = null }) { Text("Fechar") } },
        )
    }

    if (showLeaveDialog && grp != null) {
        val ownerWarn = if (state.myRole == GroupRole.OWNER) {
            " Como Dono, a posse será transferida automaticamente ao membro mais antigo (ou o grupo será encerrado se você for o último)."
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Sair de \"${grp.name}\"?") },
            text = { Text("Você deixará de ver os check-ins e rankings deste grupo.$ownerWarn") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        viewModel.leaveGroup()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Sair") }
            },
            dismissButton = { TextButton(onClick = { showLeaveDialog = false }) { Text("Cancelar") } },
        )
    }

    deleteCheckinTarget?.let { chk ->
        AlertDialog(
            onDismissRequest = { deleteCheckinTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remover check-in?") },
            text = { Text("Este check-in será removido do grupo.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteWorkoutCheckin(chk.id)
                        deleteCheckinTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { deleteCheckinTarget = null }) { Text("Cancelar") } },
        )
    }

    deleteChallengeTarget?.let { ch ->
        AlertDialog(
            onDismissRequest = { deleteChallengeTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remover desafio \"${ch.title}\"?") },
            text = { Text("O desafio será encerrado e removido deste grupo.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteChallenge(ch.id)
                        deleteChallengeTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { deleteChallengeTarget = null }) { Text("Cancelar") } },
        )
    }

    deleteMeetupTarget?.let { m ->
        AlertDialog(
            onDismissRequest = { deleteMeetupTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remover \"${m.title}\"?") },
            text = { Text("O agendamento será cancelado para os participantes.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMeetup(m.id)
                        deleteMeetupTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { deleteMeetupTarget = null }) { Text("Cancelar") } },
        )
    }

    historyMemberTarget?.let { member ->
        MemberHistoryDialog(
            profile = member.profile,
            isMe = member.profile.userId == state.myUserId,
            dietResults = viewModel.resultsForMember(member.profile.userId),
            workoutCheckins = viewModel.checkinsForMember(member.profile.userId),
            workoutPhotoRevision = state.workoutPhotoRevision,
            onEnsureCheckinPhoto = viewModel::ensureCheckinPhotoCached,
            onOpenWorkoutDetails = { openWorkoutDetails = it },
            onOpenFullPhoto = { fullScreenPhotoTarget = it },
            onDismiss = { historyMemberTarget = null },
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

@Composable
private fun WorkoutRankingMemberCard(
    row: WorkoutMemberRankingRow,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onClick: () -> Unit,
) {
    val isFirst = row.rank == 1
    FitCard(
        containerColor = if (isFirst) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FitPillBadge(text = row.rank?.let { "#$it" } ?: "–")
            SocialAvatar(row.member.profile.displayName, row.member.profile.avatarUrl, avatarRevision, loadAvatarBytes, 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(row.member.profile.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val adh = row.scheduleAdherencePercent?.let { " • ${it.roundToInt()}% agenda" }.orEmpty()
                Text(
                    text = "${row.trainedDays} dia(s) • ${row.totalCheckins} check-in(s) • ${row.longestStreak} seq.$adh",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RankingMemberCard(
    row: MemberRankingRow,
    criterion: RankingCriterion,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onClick: () -> Unit,
) {
    val isFirst = row.rank == 1
    FitCard(
        containerColor = if (isFirst) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FitPillBadge(text = row.rank?.let { "#$it" } ?: "–")
            SocialAvatar(row.member.profile.displayName, row.member.profile.avatarUrl, avatarRevision, loadAvatarBytes, 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(row.member.profile.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${row.loggedDaysCount} dia(s) • ${row.totalGoalsMet} metas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatDietCriterionValue(row, criterion),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateChallengeModal(
    onDismiss: () -> Unit,
    onCreate: (title: String, targetCount: Int, mode: ChallengeCountMode, startDate: String, endDate: String) -> Unit,
) {
    val today = remember { LocalDate.now() }
    var title by remember { mutableStateOf("") }
    var targetInput by remember { mutableStateOf("12") }
    var countMode by remember { mutableStateOf(ChallengeCountMode.UNIQUE_DAYS) }
    var daysDuration by remember { mutableStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Novo desafio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Título (ex: Projeto Verão 12/30)") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    label = { Text("Meta de treinos (1 a 365)") },
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChallengeCountMode.entries.forEach { m ->
                        FilterChip(
                            selected = countMode == m,
                            onClick = { countMode = m },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(m.labelPtBr) },
                        )
                    }
                }
                Text("Duração", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 14, 30, 60).forEach { d ->
                        FilterChip(
                            selected = daysDuration == d,
                            onClick = { daysDuration = d },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text("$d dias") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            val parsedTarget = targetInput.toIntOrNull()?.coerceIn(1, 365) ?: 0
            Button(
                onClick = {
                    val start = today.toString()
                    val end = today.plusDays((daysDuration - 1).toLong()).toString()
                    onCreate(title.trim(), parsedTarget, countMode, start, end)
                },
                enabled = title.trim().length >= 2 && parsedTarget in 1..365,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateMeetupModal(
    members: List<GroupMemberItem>,
    onDismiss: () -> Unit,
    onCreate: (title: String, date: String, time: String, locationNote: String, inviteeIds: List<String>) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val dateOptions = remember(today) {
        listOf(
            today.toString() to "Hoje",
            today.plusDays(1).toString() to "Amanhã",
            today.plusDays(2).toString() to "+2d",
            today.plusDays(3).toString() to "+3d",
        )
    }
    var title by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(today.toString()) }
    var timeInput by remember { mutableStateOf("18:30") }
    var location by remember { mutableStateOf("") }
    var inviteeIds by remember { mutableStateOf(members.map { it.profile.userId }.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Chamar GymBro") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 450.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Treino (ex: Costas e Bíceps)") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        dateOptions.forEach { (iso, label) ->
                            FilterChip(
                                selected = selectedDate == iso,
                                onClick = { selectedDate = iso },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = timeInput,
                        onValueChange = { timeInput = it.take(5) },
                        label = { Text("Horário (HH:mm)") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(120) },
                        label = { Text("Local / Academia (opcional)") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (members.isNotEmpty()) {
                    item {
                        Text("Convidar participantes", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        members.forEach { m ->
                            val uid = m.profile.userId
                            val checked = uid in inviteeIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        inviteeIds = if (checked) inviteeIds - uid else inviteeIds + uid
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { on -> inviteeIds = if (on) inviteeIds + uid else inviteeIds - uid },
                                )
                                Text(m.profile.displayName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val validTime = Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(timeInput.trim())
            Button(
                onClick = { onCreate(title.trim(), selectedDate, timeInput.trim(), location.trim(), inviteeIds.toList()) },
                enabled = title.trim().length >= 2 && validTime,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Enviar convite") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun InviteFriendToGroupModal(
    friendsToInvite: List<SocialProfile>,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onInvite: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Convidar amigo ao grupo") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (friendsToInvite.isEmpty()) {
                    Text("Todos os seus amigos já estão neste grupo ou não há amigos adicionados.", style = MaterialTheme.typography.bodySmall)
                } else {
                    friendsToInvite.forEach { friend ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SocialAvatar(friend.displayName, friend.avatarUrl, avatarRevision, loadAvatarBytes, 38.dp)
                                Text(friend.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                FilledTonalButton(onClick = { onInvite(friend.userId) }, shape = RoundedCornerShape(10.dp)) {
                                    Text("Convidar")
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
private fun EditGroupModal(
    group: GroupSummary,
    imageCompressor: ImageCompressor,
    onSave: (name: String, description: String, iconKey: String) -> Unit,
    onUploadCover: (ByteArray) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(group.name) { mutableStateOf(group.name) }
    var description by remember(group.description) { mutableStateOf(group.description) }
    var iconKey by remember(group.iconKey) { mutableStateOf(group.iconKey) }
    var coverErr by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                coverErr = null
                when (val res = imageCompressor.compressAvatarFromUri(context, uri, maxDimensionPx = 640)) {
                    is ImageCompressionResult.Success -> onUploadCover(res.jpegBytes)
                    is ImageCompressionResult.Error -> coverErr = res.messagePtBr
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Editar grupo") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("Nome") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(160) },
                        label = { Text("Descrição") },
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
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
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Alterar foto do grupo")
                    }
                    coverErr?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), description.trim(), iconKey) },
                enabled = name.trim().length >= 2,
                shape = RoundedCornerShape(12.dp),
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
