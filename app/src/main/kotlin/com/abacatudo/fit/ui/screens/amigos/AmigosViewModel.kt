package com.abacatudo.fit.ui.screens.amigos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.data.remote.RealtimeConnectionState
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.remote.SupabaseRealtimeClient
import com.abacatudo.fit.data.repository.SocialDashboardData
import com.abacatudo.fit.data.repository.SocialHubRepository
import com.abacatudo.fit.domain.model.BlockedUserItem
import com.abacatudo.fit.domain.model.EmailInviteOutcome
import com.abacatudo.fit.domain.model.EmailInviteResult
import com.abacatudo.fit.domain.model.FriendDailyMealsItem
import com.abacatudo.fit.domain.model.FriendSummary
import com.abacatudo.fit.domain.model.FriendshipRequestItem
import com.abacatudo.fit.domain.model.GroupInviteItem
import com.abacatudo.fit.domain.model.GroupSummary
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.InviteCodePreview
import com.abacatudo.fit.domain.model.InviteRelationshipState
import com.abacatudo.fit.domain.model.MealType
import com.abacatudo.fit.domain.model.NotificationPreferences
import com.abacatudo.fit.domain.model.PrivacyConsentSettings
import com.abacatudo.fit.domain.model.SocialNotificationItem
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.UserInviteItem
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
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

enum class AmigosSubTab(val labelPtBr: String) {
    FRIENDS("Amigos"),
    WORKOUTS("Treinos"),
    MEALS("Refeições"),
    GROUPS("Grupos"),
    INVITES("Convites"),
    ALERTS("Alertas"),
}

data class AmigosUiState(
    val isLoading: Boolean = true,
    val myUserId: String = "",
    val userEmail: String = "",
    val myProfile: SocialProfile? = null,
    val selectedSubTab: AmigosSubTab = AmigosSubTab.FRIENDS,
    val selectedWorkoutCategoryFilter: WorkoutCategory? = null,
    val workoutFeedItems: List<GroupWorkoutFeedItem> = emptyList(),
    val friends: List<FriendSummary> = emptyList(),
    val mealFeedEntries: List<FriendDailyMealsItem> = emptyList(),
    val todayIso: String = LocalDate.now().toString(),
    val selectedMealsDate: String = LocalDate.now().toString(),
    val selectedMealTypeFilter: MealType? = null,
    val incomingFriendRequests: List<FriendshipRequestItem> = emptyList(),
    val outgoingFriendRequests: List<FriendshipRequestItem> = emptyList(),
    val pendingEmailInvites: List<UserInviteItem> = emptyList(),
    val blockedUsers: List<BlockedUserItem> = emptyList(),
    val groups: List<GroupSummary> = emptyList(),
    val incomingGroupInvites: List<GroupInviteItem> = emptyList(),
    val notifications: List<SocialNotificationItem> = emptyList(),
    val realtimeState: RealtimeConnectionState = RealtimeConnectionState.DISCONNECTED,
    val isSyncing: Boolean = false,
    val isBusyAction: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val avatarRevision: Int = 0,
    val workoutPhotoRevision: Int = 0,
    val friendCodeInput: String = "",
    val isLookingUpCode: Boolean = false,
    val codePreview: InviteCodePreview? = null,
    val codeLookupError: String? = null,
    val friendEmailInput: String = "",
    val isSendingEmailInvite: Boolean = false,
    val emailInviteResult: EmailInviteResult? = null,
    val emailInviteError: String? = null,
) {
    val pendingInvitesCount: Int
        get() = incomingFriendRequests.size + incomingGroupInvites.size

    val unreadAlertsCount: Int
        get() = notifications.count { !it.isRead }

    val filteredWorkoutFeedItems: List<GroupWorkoutFeedItem>
        get() = selectedWorkoutCategoryFilter?.let { cat ->
            workoutFeedItems.filter { it.checkin.category == cat }
        } ?: workoutFeedItems

    val mealsForSelectedDate: List<FriendDailyMealsItem>
        get() = mealFeedEntries.filter { item ->
            item.result.resultDate == selectedMealsDate &&
                (selectedMealTypeFilter == null || item.result.meals.any { it.mealType == selectedMealTypeFilter })
        }

    val latestMealFeedDate: String?
        get() = mealFeedEntries.maxOfOrNull { it.result.resultDate }
}

class AmigosViewModel(
    private val socialHubRepository: SocialHubRepository,
    private val realtimeClient: SupabaseRealtimeClient? = null,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val initialToday = todayProvider().toString()
    private val _uiState = MutableStateFlow(
        AmigosUiState(
            todayIso = initialToday,
            selectedMealsDate = initialToday,
        ),
    )
    val uiState: StateFlow<AmigosUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            socialHubRepository.ensureLoadedForCurrentUser()
            socialHubRepository.refreshAll()
        }
        observeDashboard()
    }

    private fun observeDashboard() {
        val realtimeFlow = realtimeClient?.connectionState ?: flowOf(RealtimeConnectionState.DISCONNECTED)
        viewModelScope.launch {
            combine(
                socialHubRepository.observeDashboardData(),
                realtimeFlow,
                socialHubRepository.isSyncingFlow,
                socialHubRepository.avatarVersionFlow,
                socialHubRepository.workoutPhotoVersionFlow,
            ) { data: SocialDashboardData, rtState, syncing, avRev, wPhotoRev ->
                AmigosBundle(data, rtState, syncing, avRev, wPhotoRev)
            }.collectLatest { (data, rtState, syncing, avRev, wPhotoRev) ->
                val currentToday = todayProvider().toString()
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        myUserId = data.myUserId,
                        userEmail = data.userEmail,
                        myProfile = data.myProfile,
                        workoutFeedItems = data.workoutFeedItems,
                        friends = data.friends,
                        mealFeedEntries = data.mealFeedEntries,
                        todayIso = currentToday,
                        incomingFriendRequests = data.incomingFriendRequests,
                        outgoingFriendRequests = data.outgoingFriendRequests,
                        pendingEmailInvites = data.pendingEmailInvites,
                        blockedUsers = data.blockedUsers,
                        groups = data.groups,
                        incomingGroupInvites = data.incomingGroupInvites,
                        notifications = data.notifications,
                        realtimeState = rtState,
                        isSyncing = syncing,
                        avatarRevision = avRev,
                        workoutPhotoRevision = wPhotoRev,
                    )
                }
            }
        }
    }

    fun selectSubTab(tab: AmigosSubTab) {
        _uiState.update { it.copy(selectedSubTab = tab, feedbackMessage = null, errorMessage = null) }
    }

    fun selectWorkoutCategoryFilter(category: WorkoutCategory?) {
        _uiState.update { it.copy(selectedWorkoutCategoryFilter = category) }
    }

    fun selectMealsDate(isoDate: String) {
        val parsed = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return
        val maxDate = todayProvider()
        val clamped = if (parsed.isAfter(maxDate)) maxDate else parsed
        _uiState.update { it.copy(selectedMealsDate = clamped.toString()) }
    }

    fun shiftMealsDate(deltaDays: Long) {
        val current = runCatching { LocalDate.parse(_uiState.value.selectedMealsDate) }.getOrNull() ?: todayProvider()
        val maxDate = todayProvider()
        val target = current.plusDays(deltaDays)
        val clamped = if (target.isAfter(maxDate)) maxDate else target
        _uiState.update { it.copy(selectedMealsDate = clamped.toString()) }
    }

    fun selectMealTypeFilter(mealType: MealType?) {
        _uiState.update { it.copy(selectedMealTypeFilter = mealType) }
    }

    fun syncNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, feedbackMessage = null) }
            when (val res = socialHubRepository.refreshAll()) {
                is RemoteResult.Success -> _uiState.update { it.copy(feedbackMessage = "Amigos e grupos atualizados!") }
                is RemoteResult.Error -> _uiState.update { it.copy(errorMessage = res.messagePtBr) }
            }
        }
    }

    fun saveProfileAndPrivacy(
        displayName: String,
        activityStatus: String,
        consent: PrivacyConsentSettings,
    ) {
        val profile = _uiState.value.myProfile ?: return
        val cleanName = displayName.trim()
        if (cleanName.length < 2) {
            _uiState.update { it.copy(errorMessage = "O nome deve ter pelo menos 2 caracteres.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null, feedbackMessage = null) }
            val res = socialHubRepository.updateProfileAndPrivacy(
                displayName = cleanName,
                activityStatus = activityStatus.trim(),
                avatarUrl = profile.avatarUrl,
                consent = consent,
                notificationPreferences = profile.notificationPreferences,
            )
            _uiState.update {
                when (res) {
                    is RemoteResult.Success -> it.copy(isBusyAction = false, feedbackMessage = "Perfil e privacidade atualizados.")
                    is RemoteResult.Error -> it.copy(isBusyAction = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun saveNotificationPreferences(prefs: NotificationPreferences) {
        val profile = _uiState.value.myProfile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null, feedbackMessage = null) }
            val res = socialHubRepository.updateProfileAndPrivacy(
                displayName = profile.displayName,
                activityStatus = profile.activityStatus,
                avatarUrl = profile.avatarUrl,
                consent = profile.consent,
                notificationPreferences = prefs,
            )
            _uiState.update {
                when (res) {
                    is RemoteResult.Success -> it.copy(isBusyAction = false, feedbackMessage = "Preferências de notificação salvas.")
                    is RemoteResult.Error -> it.copy(isBusyAction = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun uploadMyAvatar(jpegBytes: ByteArray) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            val res = socialHubRepository.uploadMyAvatar(jpegBytes)
            _uiState.update {
                when (res) {
                    is RemoteResult.Success -> it.copy(isBusyAction = false, feedbackMessage = "Foto de perfil atualizada!")
                    is RemoteResult.Error -> it.copy(isBusyAction = false, errorMessage = res.messagePtBr)
                }
            }
        }
    }

    fun onFriendCodeChange(value: String) {
        _uiState.update { it.copy(friendCodeInput = value, codePreview = null, codeLookupError = null) }
    }

    fun lookupFriendByCode() {
        val code = _uiState.value.friendCodeInput.trim()
        if (code.length < 4) {
            _uiState.update { it.copy(codeLookupError = "Digite o código completo (ex: ABAC-123456).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLookingUpCode = true, codeLookupError = null, codePreview = null) }
            when (val res = socialHubRepository.previewInviteCode(code)) {
                is RemoteResult.Success -> {
                    val preview = res.data
                    val blockMsg = when (preview.relationshipState) {
                        InviteRelationshipState.SELF -> "Este é o seu próprio código de convite."
                        InviteRelationshipState.ALREADY_FRIENDS -> "${preview.displayName} já está na sua lista de amigos."
                        InviteRelationshipState.PENDING_OUTGOING -> "Você já enviou uma solicitação para ${preview.displayName}."
                        else -> null
                    }
                    _uiState.update {
                        it.copy(isLookingUpCode = false, codePreview = preview, codeLookupError = blockMsg)
                    }
                }
                is RemoteResult.Error -> {
                    _uiState.update { it.copy(isLookingUpCode = false, codeLookupError = res.messagePtBr) }
                }
            }
        }
    }

    fun confirmAddFriendByCode(onDone: () -> Unit = {}) {
        val code = _uiState.value.friendCodeInput.trim()
        if (code.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLookingUpCode = true, codeLookupError = null) }
            when (val res = socialHubRepository.requestFriendByCode(code)) {
                is RemoteResult.Success -> {
                    val msg = if (res.data == "accepted") {
                        "Vocês enviaram convites mútuos e já são amigos!"
                    } else {
                        "Solicitação de amizade enviada!"
                    }
                    _uiState.update {
                        it.copy(
                            isLookingUpCode = false,
                            friendCodeInput = "",
                            codePreview = null,
                            feedbackMessage = msg,
                        )
                    }
                    onDone()
                }
                is RemoteResult.Error -> {
                    _uiState.update { it.copy(isLookingUpCode = false, codeLookupError = res.messagePtBr) }
                }
            }
        }
    }

    fun clearCodeModal() {
        _uiState.update {
            it.copy(friendCodeInput = "", isLookingUpCode = false, codePreview = null, codeLookupError = null)
        }
    }

    fun onFriendEmailChange(value: String) {
        _uiState.update { it.copy(friendEmailInput = value, emailInviteError = null, emailInviteResult = null) }
    }

    fun sendFriendInviteByEmail() {
        val email = _uiState.value.friendEmailInput.trim().lowercase()
        if (!email.contains("@") || !email.contains(".")) {
            _uiState.update { it.copy(emailInviteError = "Informe um endereço de e-mail válido.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingEmailInvite = true, emailInviteError = null, emailInviteResult = null) }
            when (val res = socialHubRepository.requestOrInviteByEmail(email)) {
                is RemoteResult.Success -> {
                    val outcomeMsg = when (res.data.outcome) {
                        EmailInviteOutcome.REQUEST_SENT -> "Solicitação de amizade enviada para ${res.data.maskedEmail}."
                        EmailInviteOutcome.ALREADY_CONNECTED -> "${res.data.maskedEmail} já está na sua lista de amigos."
                        EmailInviteOutcome.PENDING_EXISTS -> "Já existe um convite pendente para ${res.data.maskedEmail}."
                        EmailInviteOutcome.INVITE_RECORDED -> null
                    }
                    _uiState.update {
                        it.copy(
                            isSendingEmailInvite = false,
                            emailInviteResult = res.data,
                            feedbackMessage = outcomeMsg ?: it.feedbackMessage,
                        )
                    }
                }
                is RemoteResult.Error -> {
                    _uiState.update { it.copy(isSendingEmailInvite = false, emailInviteError = res.messagePtBr) }
                }
            }
        }
    }

    fun clearEmailModal() {
        _uiState.update {
            it.copy(friendEmailInput = "", isSendingEmailInvite = false, emailInviteResult = null, emailInviteError = null)
        }
    }

    fun cancelUserInvite(inviteId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.cancelUserInvite(inviteId)) {
                is RemoteResult.Success -> _uiState.update { it.copy(isBusyAction = false, feedbackMessage = "Convite cancelado.") }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun respondFriendRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null, feedbackMessage = null) }
            when (val res = socialHubRepository.respondFriendRequest(requestId, accept)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(
                        isBusyAction = false,
                        feedbackMessage = if (accept) "Solicitação aceita!" else "Solicitação recusada/cancelada.",
                    )
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun removeFriend(friendUserId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.removeFriend(friendUserId)) {
                is RemoteResult.Success -> _uiState.update { it.copy(isBusyAction = false, feedbackMessage = "Amizade removida.") }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun blockUser(targetUserId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.blockUser(targetUserId)) {
                is RemoteResult.Success -> _uiState.update { it.copy(isBusyAction = false, feedbackMessage = "Usuário bloqueado com segurança.") }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.unblockUser(targetUserId)) {
                is RemoteResult.Success -> _uiState.update { it.copy(isBusyAction = false, feedbackMessage = "Usuário desbloqueado.") }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun createGroup(
        name: String,
        description: String,
        iconKey: String,
        imageBytes: ByteArray? = null,
        onCreated: (String) -> Unit = {},
    ) {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            _uiState.update { it.copy(errorMessage = "O nome do grupo deve ter pelo menos 2 caracteres.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null, feedbackMessage = null) }
            when (val res = socialHubRepository.createGroup(cleanName, description.trim(), iconKey, imageBytes)) {
                is RemoteResult.Success -> {
                    _uiState.update {
                        it.copy(isBusyAction = false, feedbackMessage = "Grupo privado \"${res.data.name}\" criado!")
                    }
                    onCreated(res.data.id)
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun joinGroupByCode(code: String, onJoined: (String) -> Unit = {}) {
        val cleanCode = code.trim()
        if (cleanCode.length < 4) {
            _uiState.update { it.copy(errorMessage = "Informe o código válido do grupo (ex: GRP-123456).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.joinGroupByCode(cleanCode)) {
                is RemoteResult.Success -> {
                    _uiState.update { it.copy(isBusyAction = false, feedbackMessage = "Você entrou no grupo \"${res.data.name}\"!") }
                    onJoined(res.data.id)
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun respondGroupInvite(inviteId: String, accept: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.respondGroupInvite(inviteId, accept)) {
                is RemoteResult.Success -> _uiState.update {
                    it.copy(
                        isBusyAction = false,
                        feedbackMessage = if (accept) "Você entrou no grupo!" else "Convite recusado.",
                    )
                }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { socialHubRepository.markAllNotificationsRead() }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { socialHubRepository.markNotificationRead(notificationId) }
    }

    fun deleteMyCheckin(checkinId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyAction = true, errorMessage = null) }
            when (val res = socialHubRepository.deleteWorkoutCheckin(checkinId)) {
                is RemoteResult.Success -> _uiState.update { it.copy(isBusyAction = false, feedbackMessage = "Check-in removido.") }
                is RemoteResult.Error -> _uiState.update { it.copy(isBusyAction = false, errorMessage = res.messagePtBr) }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    suspend fun loadAvatarBytes(objectPath: String): ByteArray? =
        socialHubRepository.loadAvatarBytes(objectPath)

    suspend fun ensureCheckinPhotoCached(checkin: WorkoutCheckin): File? =
        socialHubRepository.ensureCheckinPhotoCached(checkin)

    private data class AmigosBundle(
        val data: SocialDashboardData,
        val rtState: RealtimeConnectionState,
        val isSyncing: Boolean,
        val avatarRev: Int,
        val workoutPhotoRev: Int,
    )
}
