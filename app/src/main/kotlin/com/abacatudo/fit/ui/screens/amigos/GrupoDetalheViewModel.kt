package com.abacatudo.fit.ui.screens.amigos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.remote.RealtimeConnectionState
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.remote.SupabaseRealtimeClient
import com.abacatudo.fit.data.repository.GroupDetailData
import com.abacatudo.fit.data.repository.SocialHubRepository
import com.abacatudo.fit.domain.calc.GroupRankingCalculator
import com.abacatudo.fit.domain.calc.WorkoutStreakCalculator
import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.ChallengeParticipantProgress
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupCollectiveStats
import com.abacatudo.fit.domain.model.GroupMemberItem
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.GroupSummary
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.MeetupRsvpStatus
import com.abacatudo.fit.domain.model.MemberRankingRow
import com.abacatudo.fit.domain.model.NudgeCandidate
import com.abacatudo.fit.domain.model.RankingCriterion
import com.abacatudo.fit.domain.model.RankingPeriod
import com.abacatudo.fit.domain.model.SharedDailyResult
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutMeetup
import com.abacatudo.fit.domain.model.WorkoutMemberRankingRow
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutRankingCriterion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

enum class GroupDetailSubTab(val labelPtBr: String) {
    FEED("Feed"),
    CHALLENGES("Desafios"),
    RANKING("Ranking"),
    MEETUPS("Treinos Juntos"),
}

enum class GroupRankingMode(val labelPtBr: String) {
    WORKOUT("Treino"),
    DIET("Dieta"),
}

data class GrupoDetalheUiState(
    val isLoading: Boolean = true,
    val myUserId: String = "",
    val todayDate: String = LocalDate.now().toString(),
    val group: GroupSummary? = null,
    val selectedSubTab: GroupDetailSubTab = GroupDetailSubTab.FEED,
    val selectedRankingMode: GroupRankingMode = GroupRankingMode.WORKOUT,
    val selectedPeriod: RankingPeriod = RankingPeriod.WEEKLY,
    val selectedCriterion: RankingCriterion = RankingCriterion.BEST_RESULT,
    val selectedWorkoutCriterion: WorkoutRankingCriterion = WorkoutRankingCriterion.TRAINED_DAYS,
    val rankingRows: List<MemberRankingRow> = emptyList(),
    val workoutRankingRows: List<WorkoutMemberRankingRow> = emptyList(),
    val collectiveStats: GroupCollectiveStats? = null,
    val members: List<GroupMemberItem> = emptyList(),
    val allGroupResults: List<SharedDailyResult> = emptyList(),
    val allGroupCheckins: List<WorkoutCheckin> = emptyList(),
    val friendsToInvite: List<SocialProfile> = emptyList(),
    val availableGroupsForCheckin: List<GroupSummary> = emptyList(),
    val feedItems: List<GroupWorkoutFeedItem> = emptyList(),
    val challengesWithProgress: List<Pair<GroupChallenge, List<ChallengeParticipantProgress>>> = emptyList(),
    val meetups: List<WorkoutMeetup> = emptyList(),
    val nudgeCandidatesToday: List<NudgeCandidate> = emptyList(),
    val realtimeState: RealtimeConnectionState = RealtimeConnectionState.DISCONNECTED,
    val isSyncing: Boolean = false,
    val isWorking: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val leftOrDeleted: Boolean = false,
    val avatarRevision: Int = 0,
    val workoutPhotoRevision: Int = 0,
) {
    val myRole: GroupRole
        get() = group?.myRole ?: GroupRole.MEMBER
}

class GrupoDetalheViewModel(
    private val groupId: String,
    private val socialHubRepository: SocialHubRepository,
    private val realtimeClient: SupabaseRealtimeClient? = null,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val selectedSubTabFlow = MutableStateFlow(GroupDetailSubTab.FEED)
    private val selectedRankingModeFlow = MutableStateFlow(GroupRankingMode.WORKOUT)
    private val selectedPeriodFlow = MutableStateFlow(RankingPeriod.WEEKLY)
    private val selectedCriterionFlow = MutableStateFlow(RankingCriterion.BEST_RESULT)
    private val selectedWorkoutCriterionFlow = MutableStateFlow(WorkoutRankingCriterion.TRAINED_DAYS)

    private val _uiState = MutableStateFlow(GrupoDetalheUiState())
    val uiState: StateFlow<GrupoDetalheUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            socialHubRepository.ensureLoadedForCurrentUser()
        }
        observeGroupDetail()
    }

    private fun observeGroupDetail() {
        val realtimeFlow = realtimeClient?.connectionState ?: flowOf(RealtimeConnectionState.DISCONNECTED)
        viewModelScope.launch {
            val selectionFlow = combine(
                selectedSubTabFlow,
                selectedRankingModeFlow,
                selectedPeriodFlow,
                selectedCriterionFlow,
                selectedWorkoutCriterionFlow,
            ) { subTab, rankMode, period, dietCrit, workoutCrit ->
                SelectionState(subTab, rankMode, period, dietCrit, workoutCrit)
            }
            val metaFlow = combine(
                realtimeFlow,
                socialHubRepository.isSyncingFlow,
                socialHubRepository.avatarVersionFlow,
                socialHubRepository.workoutPhotoVersionFlow,
            ) { rtState, syncing, avRev, wPhotoRev ->
                MetaState(rtState, syncing, avRev, wPhotoRev)
            }
            combine(
                socialHubRepository.observeGroupDetailData(groupId),
                selectionFlow,
                metaFlow,
            ) { detail: GroupDetailData?, sel, meta ->
                DetailInputs(detail, sel, meta)
            }.collectLatest { (detail, sel, meta) ->
                val today = todayProvider()
                if (detail == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            todayDate = today.toString(),
                            group = null,
                            selectedSubTab = sel.subTab,
                            selectedRankingMode = sel.rankingMode,
                            selectedPeriod = sel.period,
                            selectedCriterion = sel.dietCriterion,
                            selectedWorkoutCriterion = sel.workoutCriterion,
                            realtimeState = meta.realtimeState,
                            isSyncing = meta.isSyncing,
                            avatarRevision = meta.avatarRevision,
                            workoutPhotoRevision = meta.workoutPhotoRevision,
                        )
                    }
                    return@collectLatest
                }

                val (rows, stats) = GroupRankingCalculator.calculateRanking(
                    members = detail.members,
                    results = detail.sharedResults,
                    period = sel.period,
                    criterion = sel.dietCriterion,
                    today = today,
                )

                val workoutRanking = WorkoutStreakCalculator.computeGroupWorkoutRanking(
                    members = detail.members,
                    groupCheckins = detail.allGroupCheckins,
                    schedulesByUser = detail.schedulesByUser,
                    overridesByUser = detail.overridesByUser,
                    period = sel.period,
                    criterion = sel.workoutCriterion,
                    today = today,
                )

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        myUserId = detail.myUserId,
                        todayDate = today.toString(),
                        group = detail.group,
                        selectedSubTab = sel.subTab,
                        selectedRankingMode = sel.rankingMode,
                        selectedPeriod = sel.period,
                        selectedCriterion = sel.dietCriterion,
                        selectedWorkoutCriterion = sel.workoutCriterion,
                        rankingRows = rows,
                        workoutRankingRows = workoutRanking,
                        collectiveStats = stats,
                        members = detail.members,
                        allGroupResults = detail.sharedResults,
                        allGroupCheckins = detail.allGroupCheckins,
                        friendsToInvite = detail.friendsNotInGroup,
                        availableGroupsForCheckin = detail.availableGroups.ifEmpty { listOf(detail.group) },
                        feedItems = detail.feedItems,
                        challengesWithProgress = detail.challengesWithProgress,
                        meetups = detail.meetups,
                        nudgeCandidatesToday = detail.nudgeCandidatesToday,
                        realtimeState = meta.realtimeState,
                        isSyncing = meta.isSyncing,
                        avatarRevision = meta.avatarRevision,
                        workoutPhotoRevision = meta.workoutPhotoRevision,
                    )
                }
            }
        }
    }

    fun selectSubTab(subTab: GroupDetailSubTab) {
        selectedSubTabFlow.value = subTab
    }

    fun selectRankingMode(mode: GroupRankingMode) {
        selectedRankingModeFlow.value = mode
    }

    fun selectWorkoutCriterion(criterion: WorkoutRankingCriterion) {
        selectedWorkoutCriterionFlow.value = criterion
    }

    fun selectPeriod(period: RankingPeriod) {
        selectedPeriodFlow.value = period
    }

    fun selectCriterion(criterion: RankingCriterion) {
        selectedCriterionFlow.value = criterion
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, feedbackMessage = null) }
            val res = socialHubRepository.refreshAll()
            if (res is RemoteResult.Error) {
                _uiState.update { it.copy(errorMessage = res.messagePtBr) }
            }
        }
    }

    fun inviteFriend(friendUserId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, feedbackMessage = null) }
            when (val res = socialHubRepository.inviteFriendToGroup(groupId, friendUserId)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Convite para o grupo enviado!")
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isWorking = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun updateGroupDetails(name: String, description: String, iconKey: String) {
        val current = _uiState.value.group ?: return
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            _uiState.update { it.copy(errorMessage = "Nome do grupo inválido (mínimo 2 caracteres).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.updateGroup(groupId, cleanName, description.trim(), iconKey, current.imageUrl)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Dados do grupo atualizados.")
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isWorking = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun uploadGroupAvatar(jpegBytes: ByteArray) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.uploadGroupAvatar(groupId, jpegBytes)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Imagem do grupo atualizada!")
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isWorking = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun updateMemberRole(targetUserId: String, role: GroupRole) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.updateGroupMemberRole(groupId, targetUserId, role)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Permissão de participante atualizada.")
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isWorking = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun removeMember(targetUserId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.removeGroupMember(groupId, targetUserId)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Participante removido do grupo.")
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isWorking = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun leaveGroup() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.leaveGroup(groupId)) {
                is RemoteResult.Success -> _uiState.update { it.copy(isWorking = false, leftOrDeleted = true) }
                is RemoteResult.Error -> _uiState.update { it.copy(isWorking = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun createWorkoutCheckin(
        workoutDate: String,
        category: WorkoutCategory,
        durationMin: Int?,
        caption: String,
        jpegBytes: ByteArray,
        photoSource: WorkoutPhotoSource,
        exifTakenAtIso: String?,
        groupIds: List<String>,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, feedbackMessage = null) }
            when (
                val res = socialHubRepository.createQuickCheckin(
                    workoutDate = workoutDate,
                    category = category,
                    durationMin = durationMin,
                    caption = caption,
                    jpegBytes = jpegBytes,
                    photoSource = photoSource,
                    exifTakenAtIso = exifTakenAtIso,
                    groupIds = groupIds.ifEmpty { listOf(groupId) },
                )
            ) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Check-in publicado no grupo!")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun deleteWorkoutCheckin(checkinId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.deleteWorkoutCheckin(checkinId)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Check-in removido.")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun createChallenge(
        title: String,
        targetCount: Int,
        countMode: ChallengeCountMode,
        startDate: String,
        endDate: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.createGroupChallenge(groupId, title, targetCount, countMode, startDate, endDate)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Desafio criado no grupo!")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun deleteChallenge(challengeId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.deleteGroupChallenge(challengeId)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Desafio encerrado/removido.")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun createMeetup(
        title: String,
        scheduledDate: String,
        scheduledTime: String,
        locationNote: String,
        inviteeIds: List<String>,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.createWorkoutMeetup(groupId, title, scheduledDate, scheduledTime, locationNote, inviteeIds)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Convite Chamar GymBro enviado!")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun respondMeetup(meetupId: String, status: MeetupRsvpStatus) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.respondWorkoutMeetup(meetupId, status)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(
                        isWorking = false,
                        feedbackMessage = if (status == MeetupRsvpStatus.GOING) "Presença confirmada!" else "Resposta registrada.",
                    )
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun deleteMeetup(meetupId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.deleteWorkoutMeetup(meetupId)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Treino junto removido.")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun sendNudge(targetUserId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            when (val res = socialHubRepository.sendNudge(groupId, targetUserId)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(isWorking = false, feedbackMessage = "Cutucada enviada! Hora de treinar!")
                }
                is RemoteResult.Error -> _uiState.update {
                    it.copy(isWorking = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun resultsForMember(userId: String): List<SharedDailyResult> =
        _uiState.value.allGroupResults
            .filter { it.userId == userId }
            .sortedByDescending { it.resultDate }

    fun checkinsForMember(userId: String): List<WorkoutCheckin> =
        _uiState.value.allGroupCheckins
            .filter { it.userId == userId }
            .sortedWith(compareByDescending<WorkoutCheckin> { it.workoutDate }.thenByDescending { it.createdAtIso })

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    suspend fun loadAvatarBytes(objectPath: String): ByteArray? =
        socialHubRepository.loadAvatarBytes(objectPath)

    suspend fun ensureCheckinPhotoCached(checkin: WorkoutCheckin): File? =
        socialHubRepository.ensureCheckinPhotoCached(checkin)

    private data class SelectionState(
        val subTab: GroupDetailSubTab,
        val rankingMode: GroupRankingMode,
        val period: RankingPeriod,
        val dietCriterion: RankingCriterion,
        val workoutCriterion: WorkoutRankingCriterion,
    )

    private data class MetaState(
        val realtimeState: RealtimeConnectionState,
        val isSyncing: Boolean,
        val avatarRevision: Int,
        val workoutPhotoRevision: Int,
    )

    private data class DetailInputs(
        val detail: GroupDetailData?,
        val selection: SelectionState,
        val meta: MetaState,
    )
}
