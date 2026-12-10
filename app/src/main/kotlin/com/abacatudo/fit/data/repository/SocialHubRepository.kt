package com.abacatudo.fit.data.repository

import com.abacatudo.fit.core.network.NetworkStatusProvider
import com.abacatudo.fit.data.local.CachedAbacatudoGroupEntity
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.local.SocialSyncDao
import com.abacatudo.fit.data.remote.GroupRemoteDto
import com.abacatudo.fit.data.remote.RemoteErrorKind
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.remote.SocialHubBackendClient
import com.abacatudo.fit.data.remote.SocialRemoteSnapshot
import com.abacatudo.fit.data.remote.WorkoutMeetupRemoteDto
import com.abacatudo.fit.data.remote.WorkoutRemoteSnapshot
import com.abacatudo.fit.domain.calc.GroupRankingCalculator
import com.abacatudo.fit.domain.calc.WorkoutStreakCalculator
import com.abacatudo.fit.domain.model.BlockedUserItem
import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.ChallengeParticipantProgress
import com.abacatudo.fit.domain.model.EmailInviteResult
import com.abacatudo.fit.domain.model.FriendDailyMealsItem
import com.abacatudo.fit.domain.model.FriendSummary
import com.abacatudo.fit.domain.model.FriendshipRequestItem
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupInviteItem
import com.abacatudo.fit.domain.model.GroupMemberItem
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.GroupSummary
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.InviteCodePreview
import com.abacatudo.fit.domain.model.MeetupRsvpStatus
import com.abacatudo.fit.domain.model.NotificationPreferences
import com.abacatudo.fit.domain.model.NudgeCandidate
import com.abacatudo.fit.domain.model.PrivacyConsentSettings
import com.abacatudo.fit.domain.model.SharedDailyResult
import com.abacatudo.fit.domain.model.SocialNotificationItem
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.UserInviteItem
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutMeetup
import com.abacatudo.fit.domain.model.WorkoutMeetupRsvp
import com.abacatudo.fit.domain.model.WorkoutOverrideStatus
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSchedule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class SocialDashboardData(
    val userEmail: String = "",
    val myUserId: String = "",
    val myProfile: SocialProfile? = null,
    val friends: List<FriendSummary> = emptyList(),
    val workoutFeedItems: List<GroupWorkoutFeedItem> = emptyList(),
    val mealFeedEntries: List<FriendDailyMealsItem> = emptyList(),
    val incomingFriendRequests: List<FriendshipRequestItem> = emptyList(),
    val outgoingFriendRequests: List<FriendshipRequestItem> = emptyList(),
    val pendingEmailInvites: List<UserInviteItem> = emptyList(),
    val blockedUsers: List<BlockedUserItem> = emptyList(),
    val groups: List<GroupSummary> = emptyList(),
    val incomingGroupInvites: List<GroupInviteItem> = emptyList(),
    val notifications: List<SocialNotificationItem> = emptyList(),
)

data class GroupDetailData(
    val myUserId: String,
    val group: GroupSummary,
    val members: List<GroupMemberItem>,
    val sharedResults: List<SharedDailyResult>,
    val friendsNotInGroup: List<SocialProfile>,
    val availableGroups: List<GroupSummary>,
    val allGroupCheckins: List<WorkoutCheckin>,
    val feedItems: List<GroupWorkoutFeedItem>,
    val challengesWithProgress: List<Pair<GroupChallenge, List<ChallengeParticipantProgress>>>,
    val meetups: List<WorkoutMeetup>,
    val schedulesByUser: Map<String, WorkoutSchedule>,
    val overridesByUser: Map<String, Map<String, WorkoutOverrideStatus>>,
    val nudgeCandidatesToday: List<NudgeCandidate>,
)

/**
 * Repositório offline-first do hub Amigos, Grupos, Check-ins e Refeições compartilhadas.
 * Persiste snapshots JSON por usuário em `files/social_cache` para manter o Room em v1
 * sem afetar backups locais ou em nuvem, e nunca sobrescreve `shared_results` ou `workout_schedules`.
 */
class SocialHubRepository(
    private val backend: SocialHubBackendClient,
    private val preferencesStore: FitPreferencesStore,
    private val socialSyncDao: SocialSyncDao,
    private val mediaStore: LocalMediaStore? = null,
    private val cacheRootDir: File,
    private val avatarCacheDir: File,
    private val checkinPhotoCacheDir: File,
    private val networkStatus: NetworkStatusProvider,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val nowIsoProvider: () -> String = { Instant.now().toString() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    @Serializable
    private data class CachedSocialBundle(
        val social: SocialRemoteSnapshot = SocialRemoteSnapshot(),
        val workout: WorkoutRemoteSnapshot = WorkoutRemoteSnapshot(),
    )

    private val syncMutex = Mutex()
    private val photoDownloadMutex = Mutex()
    private val inFlightDownloads = mutableSetOf<String>()

    private val cacheState = MutableStateFlow<Pair<String, CachedSocialBundle>?>(null)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncingFlow: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _avatarVersionFlow = MutableStateFlow(0)
    val avatarVersionFlow: StateFlow<Int> = _avatarVersionFlow.asStateFlow()

    private val _workoutPhotoVersionFlow = MutableStateFlow(0)
    val workoutPhotoVersionFlow: StateFlow<Int> = _workoutPhotoVersionFlow.asStateFlow()

    suspend fun ensureLoadedForCurrentUser() {
        val uid = preferencesStore.getSession()?.userId
        if (uid.isNullOrBlank()) {
            cacheState.value = null
            return
        }
        val current = cacheState.value
        if (current != null && current.first == uid) return
        val disk = readBundleFromDisk(uid)
        if (disk != null) {
            cacheState.value = uid to disk
        } else {
            cacheState.value = uid to CachedSocialBundle()
        }
    }

    suspend fun refreshAll(): RemoteResult<Unit> = syncMutex.withLock {
        val session = preferencesStore.getSession()
        if (session == null || session.userId.isBlank()) {
            cacheState.value = null
            return@withLock RemoteResult.Error(RemoteErrorKind.UNAUTHORIZED, "Faça login para sincronizar Amigos e Grupos.")
        }
        val uid = session.userId
        if (cacheState.value?.first != uid) {
            cacheState.value = uid to (readBundleFromDisk(uid) ?: CachedSocialBundle())
        }
        if (!networkStatus.isOnline()) {
            return@withLock RemoteResult.Error(RemoteErrorKind.OFFLINE, "Sem conexão. Exibindo dados salvos localmente.")
        }

        _isSyncing.value = true
        try {
            val (socialRes, workoutRes) = coroutineScope {
                val s = async { backend.fetchSocialSnapshot() }
                val w = async { backend.fetchWorkoutSnapshot() }
                s.await() to w.await()
            }

            val existing = cacheState.value?.takeIf { it.first == uid }?.second ?: CachedSocialBundle()
            var nextSocial = existing.social
            var nextWorkout = existing.workout

            if (socialRes is RemoteResult.Success) {
                var snapshot = socialRes.data
                if (snapshot.profiles.none { it.userId == uid }) {
                    val ensured = backend.ensureProfile(session.displayName.takeIf { it.isNotBlank() })
                    if (ensured is RemoteResult.Success) {
                        snapshot = snapshot.copy(
                            profiles = listOf(ensured.data) + snapshot.profiles,
                        )
                    }
                }
                nextSocial = snapshot
            }

            if (workoutRes is RemoteResult.Success) {
                nextWorkout = workoutRes.data
            }

            if (socialRes is RemoteResult.Success || workoutRes is RemoteResult.Success) {
                val merged = CachedSocialBundle(social = nextSocial, workout = nextWorkout)
                writeBundleToDisk(uid, merged)
                cacheState.value = uid to merged

                if (socialRes is RemoteResult.Success) {
                    val countsByGroup = nextSocial.groupMembers.groupingBy { it.groupId }.eachCount()
                    val now = System.currentTimeMillis()
                    socialSyncDao.replaceGroupsForUser(
                        userId = uid,
                        groups = nextSocial.groups.map { g ->
                            CachedAbacatudoGroupEntity(
                                groupId = g.id,
                                userId = uid,
                                name = g.name,
                                iconKey = g.iconKey,
                                memberCount = (countsByGroup[g.id] ?: 1).coerceAtLeast(1),
                                updatedAtEpochMs = now,
                            )
                        },
                    )
                }
            }

            when {
                socialRes is RemoteResult.Error -> socialRes
                workoutRes is RemoteResult.Error -> workoutRes
                else -> RemoteResult.Success(Unit)
            }
        } finally {
            _isSyncing.value = false
        }
    }

    fun observeUnreadBadgeCount(): Flow<Int> = combine(
        preferencesStore.sessionFlow,
        cacheState,
    ) { session, statePair ->
        val uid = session?.userId ?: return@combine 0
        val bundle = statePair?.takeIf { it.first == uid }?.second ?: return@combine 0
        val unreadNotifs = bundle.social.notifications.count { !it.isRead }
        val pendingFriends = bundle.social.friendshipRequests.count { it.status == "pending" && it.receiverId == uid }
        val pendingGroups = bundle.social.groupInvites.count { it.status == "pending" && it.inviteeId == uid }
        unreadNotifs + pendingFriends + pendingGroups
    }

    fun observeDashboardData(): Flow<SocialDashboardData> = combine(
        preferencesStore.sessionFlow,
        cacheState,
    ) { session, statePair ->
        val uid = session?.userId.orEmpty()
        if (uid.isBlank()) {
            return@combine SocialDashboardData()
        }
        val bundle = statePair?.takeIf { it.first == uid }?.second ?: CachedSocialBundle()
        val social = bundle.social
        val workout = bundle.workout

        val profileMap = social.profiles.associateBy { it.userId }
        val myProfile = profileMap[uid]
        val today = todayProvider()
        val todayStr = today.toString()
        val last7Start = today.minusDays(6).toString()

        val resultsByUser = social.sharedResults.groupBy { it.userId }
        val groupsById = social.groups.associateBy { it.id }
        val memberCountByGroup = social.groupMembers.groupingBy { it.groupId }.eachCount()
        val myRoleByGroup = social.groupMembers
            .filter { it.userId == uid }
            .associate { it.groupId to it.role }

        val checkinsSorted = workout.checkins
            .sortedWith(compareByDescending<WorkoutCheckin> { it.workoutDate }.thenByDescending { it.createdAtIso })
        val checkinsByUser = checkinsSorted.groupBy { it.userId }

        val friendIds = social.friendships.map { fr ->
            if (fr.userLowId == uid) fr.userHighId else fr.userLowId
        }.toSet()

        val friends = social.friendships.map { fr ->
            val friendUid = if (fr.userLowId == uid) fr.userHighId else fr.userLowId
            val profile = profileMap[friendUid] ?: SocialProfile(
                userId = friendUid,
                displayName = "Participante",
            )
            val userResults = resultsByUser[friendUid].orEmpty()
                .filter { it.resultDate <= todayStr }
                .sortedBy { it.resultDate }
            val latest = userResults.lastOrNull()
            val streak = GroupRankingCalculator.computeBestGoalStreak(userResults)
            val loggedLast7 = userResults.count { it.resultDate in last7Start..todayStr }

            val friendCheckins = checkinsByUser[friendUid].orEmpty()
                .filter { it.workoutDate <= todayStr }
            val recentWorkouts = friendCheckins.take(30)
            val workoutsLast7 = friendCheckins.count { it.workoutDate in last7Start..todayStr }
            val didCardio = friendCheckins.any { chk ->
                chk.workoutDate in last7Start..todayStr && isCardioCheckin(chk)
            }

            FriendSummary(
                friendshipId = fr.id,
                profile = profile,
                latestResult = latest,
                activeStreakDays = streak,
                loggedDaysLast7 = loggedLast7,
                recentResults = userResults.sortedByDescending { it.resultDate }.take(30),
                latestWorkoutCheckin = recentWorkouts.firstOrNull(),
                recentWorkoutCheckins = recentWorkouts,
                workoutsLast7Days = workoutsLast7,
                didCardioLast7Days = didCardio,
            )
        }.sortedBy { it.profile.displayName.lowercase() }

        val myGroupIds = social.groupMembers.filter { it.userId == uid }.map { it.groupId }.toSet()
        val workoutFeedItems = checkinsSorted
            .distinctBy { it.id }
            .filter { chk -> chk.userId == uid || chk.groupIds.any { it in myGroupIds } }
            .map { chk ->
                val author = profileMap[chk.userId] ?: SocialProfile(
                    userId = chk.userId,
                    displayName = if (chk.userId == uid) "Você" else "Participante",
                )
                val groupNames = chk.groupIds
                    .mapNotNull { gid -> groupsById[gid]?.name }
                    .distinct()
                    .sorted()
                GroupWorkoutFeedItem(
                    checkin = chk,
                    author = author,
                    groupNames = groupNames,
                )
            }

        val mealFeedEntries = resultsByUser
            .asSequence()
            .filter { (userId, _) -> userId == uid || userId in friendIds }
            .flatMap { (userId, userResults) ->
                val profile = profileMap[userId] ?: SocialProfile(
                    userId = userId,
                    displayName = if (userId == uid) "Você" else "Participante",
                )
                if (!profile.consent.shareResultsEnabled || !profile.consent.shareMeals) {
                    emptySequence()
                } else {
                    userResults.asSequence()
                        .filter { it.resultDate <= todayStr && it.meals.isNotEmpty() }
                        .map { res ->
                            FriendDailyMealsItem(
                                profile = profile,
                                isMe = userId == uid,
                                result = res,
                            )
                        }
                }
            }
            .sortedWith(
                compareByDescending<FriendDailyMealsItem> { it.result.resultDate }
                    .thenByDescending { it.result.updatedAtEpochMs },
            )
            .toList()

        val pendingFriendReqs = social.friendshipRequests
            .filter { it.status == "pending" }
            .map { req ->
                val isIncoming = req.receiverId == uid
                val otherId = if (isIncoming) req.senderId else req.receiverId
                val knownProfile = profileMap[otherId]
                FriendshipRequestItem(
                    id = req.id,
                    senderId = req.senderId,
                    receiverId = req.receiverId,
                    otherUserName = knownProfile?.displayName ?: "Participante",
                    otherUserAvatarUrl = knownProfile?.avatarUrl,
                    source = req.source,
                    isIncoming = isIncoming,
                    createdAtIso = req.createdAtIso,
                )
            }

        val groups = social.groups.map { g ->
            GroupSummary(
                id = g.id,
                name = g.name,
                description = g.description,
                iconKey = g.iconKey,
                imageUrl = g.imageUrl,
                inviteCode = g.inviteCode,
                isPrivate = g.isPrivate,
                createdBy = g.createdBy,
                myRole = myRoleByGroup[g.id] ?: GroupRole.MEMBER,
                memberCount = (memberCountByGroup[g.id] ?: 1).coerceAtLeast(1),
                createdAtIso = g.createdAtIso,
                updatedAtIso = g.updatedAtIso,
            )
        }.sortedBy { it.name.lowercase() }

        val groupInvites = social.groupInvites
            .filter { it.status == "pending" && it.inviteeId == uid }
            .map { inv ->
                val grp = groupsById[inv.groupId]
                GroupInviteItem(
                    id = inv.id,
                    groupId = inv.groupId,
                    groupName = grp?.name ?: "Grupo",
                    groupIconKey = grp?.iconKey ?: "avocado",
                    inviterId = inv.inviterId,
                    inviterName = profileMap[inv.inviterId]?.displayName ?: "Participante",
                    createdAtIso = inv.createdAtIso,
                )
            }

        val pendingUserInvites = social.userInvites
            .filter { it.status == "pending" }
            .map { u ->
                UserInviteItem(u.id, u.invitedEmailMasked, u.inviteToken, u.status, u.createdAtIso, u.expiresAtIso)
            }

        val blockedUsers = social.blockedUsers.map { b ->
            BlockedUserItem(
                blockedUserId = b.blockedUserId,
                displayName = profileMap[b.blockedUserId]?.displayName ?: "Participante",
                createdAtIso = b.createdAtIso,
            )
        }

        SocialDashboardData(
            userEmail = session?.email.orEmpty(),
            myUserId = uid,
            myProfile = myProfile,
            friends = friends,
            workoutFeedItems = workoutFeedItems,
            mealFeedEntries = mealFeedEntries,
            incomingFriendRequests = pendingFriendReqs.filter { it.isIncoming },
            outgoingFriendRequests = pendingFriendReqs.filter { !it.isIncoming },
            pendingEmailInvites = pendingUserInvites,
            blockedUsers = blockedUsers,
            groups = groups,
            incomingGroupInvites = groupInvites,
            notifications = social.notifications.sortedByDescending { it.createdAtEpochMs },
        )
    }

    fun observeGroupDetailData(groupId: String): Flow<GroupDetailData?> = combine(
        preferencesStore.sessionFlow,
        cacheState,
    ) { session, statePair ->
        val uid = session?.userId ?: return@combine null
        val bundle = statePair?.takeIf { it.first == uid }?.second ?: return@combine null
        val social = bundle.social
        val workout = bundle.workout

        val rawGroup = social.groups.firstOrNull { it.id == groupId } ?: return@combine null
        val profileMap = social.profiles.associateBy { it.userId }
        val memberCountByGroup = social.groupMembers.groupingBy { it.groupId }.eachCount()
        val myRoleByGroup = social.groupMembers
            .filter { it.userId == uid }
            .associate { it.groupId to it.role }

        fun GroupRemoteDto.toSummary() = GroupSummary(
            id = id,
            name = name,
            description = description,
            iconKey = iconKey,
            imageUrl = imageUrl,
            inviteCode = inviteCode,
            isPrivate = isPrivate,
            createdBy = createdBy,
            myRole = myRoleByGroup[id] ?: GroupRole.MEMBER,
            memberCount = (memberCountByGroup[id] ?: 1).coerceAtLeast(1),
            createdAtIso = createdAtIso,
            updatedAtIso = updatedAtIso,
        )

        val groupSummary = rawGroup.toSummary()
        val availableGroups = social.groups.map { it.toSummary() }.sortedBy { it.name.lowercase() }

        val groupMembersRaw = social.groupMembers.filter { it.groupId == groupId }
        val memberItems = groupMembersRaw.map { gm ->
            GroupMemberItem(
                groupId = groupId,
                profile = profileMap[gm.userId] ?: SocialProfile(gm.userId, "Participante"),
                role = gm.role,
                joinedAtIso = gm.joinedAtIso,
            )
        }
        val memberIds = memberItems.map { it.profile.userId }.toSet()
        val memberMap = memberItems.associateBy { it.profile.userId }

        val friendIds = social.friendships.map { fr ->
            if (fr.userLowId == uid) fr.userHighId else fr.userLowId
        }.toSet()
        val friendsNotInGroup = friendIds
            .mapNotNull { profileMap[it] }
            .filter { it.userId !in memberIds }
            .sortedBy { it.displayName.lowercase() }

        val groupResults = social.sharedResults.filter { it.userId in memberIds }

        val allGroupCheckins = workout.checkins
            .filter { groupId in it.groupIds }
            .sortedWith(compareByDescending<WorkoutCheckin> { it.workoutDate }.thenByDescending { it.createdAtIso })

        val feedItems = allGroupCheckins.mapNotNull { chk ->
            val author = profileMap[chk.userId] ?: memberMap[chk.userId]?.profile ?: return@mapNotNull null
            GroupWorkoutFeedItem(checkin = chk, author = author)
        }

        val challengesWithProgress = workout.challenges
            .filter { it.groupId == groupId }
            .map { ch ->
                ch to WorkoutStreakCalculator.computeChallengeProgress(ch, memberItems, allGroupCheckins)
            }

        val rsvpsByMeetup = workout.meetupRsvps.groupBy { it.meetupId }
        val meetups = workout.meetups
            .filter { it.groupId == groupId }
            .map { m ->
                val rsvpItems = rsvpsByMeetup[m.id].orEmpty().map { r ->
                    WorkoutMeetupRsvp(
                        meetupId = r.meetupId,
                        userId = r.userId,
                        displayName = profileMap[r.userId]?.displayName ?: "Participante",
                        avatarUrl = profileMap[r.userId]?.avatarUrl,
                        status = r.status,
                        respondedAtIso = r.respondedAtIso,
                    )
                }
                WorkoutMeetup(
                    id = m.id,
                    groupId = m.groupId,
                    creatorId = m.creatorId,
                    creatorName = profileMap[m.creatorId]?.displayName ?: "Participante",
                    title = m.title,
                    scheduledDate = m.scheduledDate,
                    scheduledTime = m.scheduledTime,
                    locationNote = m.locationNote,
                    createdAtIso = m.createdAtIso,
                    rsvps = rsvpItems,
                    myRsvpStatus = rsvpItems.firstOrNull { it.userId == uid }?.status,
                )
            }

        val schedulesByUser = workout.schedules.associateBy { it.userId }
        val overridesByUser = workout.overrides.groupBy { it.userId }.mapValues { (_, list) ->
            list.associate { it.targetDate to it.status }
        }

        val today = todayProvider()
        val todayStr = today.toString()
        val nudgedTodayTargets = workout.nudges
            .filter { it.groupId == groupId && it.senderId == uid && it.nudgeDate == todayStr }
            .map { it.targetUserId }
            .toSet()
        val checkedInToday = allGroupCheckins
            .filter { it.workoutDate == todayStr }
            .map { it.userId }
            .toSet()

        val nudgeCandidates = memberItems.mapNotNull { member ->
            val targetUid = member.profile.userId
            if (targetUid == uid) return@mapNotNull null
            val sched = schedulesByUser[targetUid] ?: return@mapNotNull null
            if (!sched.shareScheduleWithGroups) return@mapNotNull null
            if (targetUid in checkedInToday) return@mapNotNull null
            val userOverrides = overridesByUser[targetUid].orEmpty()
            if (!WorkoutStreakCalculator.isDateExpectedForWorkout(today, sched, userOverrides)) {
                return@mapNotNull null
            }
            NudgeCandidate(
                member = member,
                alreadyNudgedToday = targetUid in nudgedTodayTargets,
            )
        }

        GroupDetailData(
            myUserId = uid,
            group = groupSummary,
            members = memberItems,
            sharedResults = groupResults,
            friendsNotInGroup = friendsNotInGroup,
            availableGroups = availableGroups,
            allGroupCheckins = allGroupCheckins,
            feedItems = feedItems,
            challengesWithProgress = challengesWithProgress,
            meetups = meetups,
            schedulesByUser = schedulesByUser,
            overridesByUser = overridesByUser,
            nudgeCandidatesToday = nudgeCandidates,
        )
    }

    suspend fun updateProfileAndPrivacy(
        displayName: String,
        activityStatus: String,
        avatarUrl: String?,
        consent: PrivacyConsentSettings,
        notificationPreferences: NotificationPreferences,
    ): RemoteResult<SocialProfile> {
        val res = backend.updateProfile(displayName, activityStatus, avatarUrl, consent, notificationPreferences)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun uploadMyAvatar(jpegBytes: ByteArray): RemoteResult<SocialProfile> {
        val session = preferencesStore.getSession()
            ?: return RemoteResult.Error(RemoteErrorKind.UNAUTHORIZED, "Sessão não encontrada.")
        val current = cacheState.value?.takeIf { it.first == session.userId }?.second?.social?.profiles
            ?.firstOrNull { it.userId == session.userId }
            ?: SocialProfile(
                userId = session.userId,
                displayName = session.displayName.ifBlank { "Participante" },
            )
        val path = "users/${session.userId}.jpg"
        val upRes = backend.uploadAvatar(path, jpegBytes)
        if (upRes is RemoteResult.Error) return upRes

        writeAvatarCacheFile(path, jpegBytes)
        _avatarVersionFlow.update { it + 1 }

        val updRes = backend.updateProfile(
            displayName = current.displayName,
            activityStatus = current.activityStatus,
            avatarUrl = path,
            consent = current.consent,
            notificationPreferences = current.notificationPreferences,
        )
        if (updRes is RemoteResult.Success) refreshAll()
        return updRes
    }

    suspend fun loadAvatarBytes(objectPath: String): ByteArray? {
        val file = resolveSafeAvatarCacheFile(objectPath)
        if (file != null && file.exists() && file.length() > 0L) {
            return withContext(ioDispatcher) { runCatching { file.readBytes() }.getOrNull() }
        }
        if (!networkStatus.isOnline()) return null
        return when (val res = backend.downloadAvatarBytes(objectPath)) {
            is RemoteResult.Success -> {
                writeAvatarCacheFile(objectPath, res.data)
                res.data
            }
            is RemoteResult.Error -> null
        }
    }

    suspend fun ensureCheckinPhotoCached(checkin: WorkoutCheckin): File? {
        val directPath = checkin.localPhotoPath?.takeIf { it.isNotBlank() }
        if (directPath != null) {
            val f = File(directPath)
            if (f.exists() && f.length() > 0L) return f
        }
        val mediaFile = mediaStore?.resolveSafeRelativeFile("${LocalMediaStore.FOLDER_CHECKINS}/${checkin.id}.jpg")
        if (mediaFile != null && mediaFile.exists() && mediaFile.length() > 0L) {
            return mediaFile
        }
        val cachedFile = resolveSafeCheckinCacheFile(checkin.id) ?: return null
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return cachedFile
        }
        val remotePath = checkin.remotePhotoPath?.takeIf { it.isNotBlank() } ?: return null
        if (!networkStatus.isOnline()) return null

        val shouldDownload = photoDownloadMutex.withLock {
            if (cachedFile.exists() && cachedFile.length() > 0L) {
                false
            } else if (checkin.id in inFlightDownloads) {
                false
            } else {
                inFlightDownloads += checkin.id
                true
            }
        }
        if (!shouldDownload) {
            return cachedFile.takeIf { it.exists() && it.length() > 0L }
        }

        return try {
            when (val res = backend.downloadCheckinPhoto(remotePath)) {
                is RemoteResult.Success -> {
                    writeBytesAtomically(cachedFile, res.data)
                    _workoutPhotoVersionFlow.update { it + 1 }
                    cachedFile
                }
                is RemoteResult.Error -> null
            }
        } finally {
            photoDownloadMutex.withLock { inFlightDownloads -= checkin.id }
        }
    }

    suspend fun previewInviteCode(code: String): RemoteResult<InviteCodePreview> =
        backend.previewInviteCode(code)

    suspend fun requestFriendByCode(code: String): RemoteResult<String> {
        val res = backend.requestFriendByCode(code)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun requestOrInviteByEmail(email: String): RemoteResult<EmailInviteResult> {
        val res = backend.requestOrInviteByEmail(email)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun respondFriendRequest(requestId: String, accept: Boolean): RemoteResult<Unit> {
        val res = backend.respondFriendRequest(requestId, accept)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun removeFriend(friendUserId: String): RemoteResult<Unit> {
        val res = backend.removeFriend(friendUserId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun blockUser(targetUserId: String): RemoteResult<Unit> {
        val res = backend.blockUser(targetUserId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun unblockUser(targetUserId: String): RemoteResult<Unit> {
        val res = backend.unblockUser(targetUserId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun cancelUserInvite(inviteId: String): RemoteResult<Unit> {
        val res = backend.cancelUserInvite(inviteId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun createGroup(
        name: String,
        description: String,
        iconKey: String,
        imageBytes: ByteArray?,
    ): RemoteResult<GroupRemoteDto> {
        val createRes = backend.createGroup(name, description, iconKey, null)
        if (createRes is RemoteResult.Error) return createRes
        var group = (createRes as RemoteResult.Success).data
        if (imageBytes != null && imageBytes.isNotEmpty()) {
            val path = "groups/${group.id}.jpg"
            val up = backend.uploadAvatar(path, imageBytes)
            if (up is RemoteResult.Success) {
                writeAvatarCacheFile(path, imageBytes)
                _avatarVersionFlow.update { it + 1 }
                val upd = backend.updateGroup(group.id, name, description, iconKey, path)
                if (upd is RemoteResult.Success) group = upd.data
            }
        }
        refreshAll()
        return RemoteResult.Success(group)
    }

    suspend fun updateGroup(
        groupId: String,
        name: String,
        description: String,
        iconKey: String,
        imageUrl: String?,
    ): RemoteResult<GroupRemoteDto> {
        val res = backend.updateGroup(groupId, name, description, iconKey, imageUrl)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun uploadGroupAvatar(groupId: String, jpegBytes: ByteArray): RemoteResult<GroupRemoteDto> {
        val uid = preferencesStore.getSession()?.userId
        val grp = uid?.let { u ->
            cacheState.value?.takeIf { it.first == u }?.second?.social?.groups?.firstOrNull { it.id == groupId }
        } ?: return RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "Grupo não encontrado.")
        val path = "groups/$groupId.jpg"
        val upRes = backend.uploadAvatar(path, jpegBytes)
        if (upRes is RemoteResult.Error) return upRes
        writeAvatarCacheFile(path, jpegBytes)
        _avatarVersionFlow.update { it + 1 }
        val upd = backend.updateGroup(groupId, grp.name, grp.description, grp.iconKey, path)
        if (upd is RemoteResult.Success) refreshAll()
        return upd
    }

    suspend fun joinGroupByCode(code: String): RemoteResult<GroupRemoteDto> {
        val res = backend.joinGroupByCode(code)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun inviteFriendToGroup(groupId: String, friendUserId: String): RemoteResult<Unit> {
        val res = backend.inviteFriendToGroup(groupId, friendUserId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun respondGroupInvite(inviteId: String, accept: Boolean): RemoteResult<Unit> {
        val res = backend.respondGroupInvite(inviteId, accept)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun updateGroupMemberRole(groupId: String, targetUserId: String, role: GroupRole): RemoteResult<Unit> {
        val res = backend.updateGroupMemberRole(groupId, targetUserId, role)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun removeGroupMember(groupId: String, targetUserId: String): RemoteResult<Unit> {
        val res = backend.removeGroupMember(groupId, targetUserId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun leaveGroup(groupId: String): RemoteResult<Unit> {
        val res = backend.leaveGroup(groupId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun markAllNotificationsRead(): RemoteResult<Unit> {
        val pair = cacheState.value
        if (pair != null) {
            val updatedSocial = pair.second.social.copy(
                notifications = pair.second.social.notifications.map { it.copy(isRead = true) },
            )
            val updated = pair.second.copy(social = updatedSocial)
            cacheState.value = pair.first to updated
            writeBundleToDisk(pair.first, updated)
        }
        return backend.markNotificationsRead(null)
    }

    suspend fun markNotificationRead(notificationId: String): RemoteResult<Unit> {
        val pair = cacheState.value
        if (pair != null) {
            val updatedSocial = pair.second.social.copy(
                notifications = pair.second.social.notifications.map {
                    if (it.id == notificationId) it.copy(isRead = true) else it
                },
            )
            val updated = pair.second.copy(social = updatedSocial)
            cacheState.value = pair.first to updated
            writeBundleToDisk(pair.first, updated)
        }
        return backend.markNotificationsRead(listOf(notificationId))
    }

    suspend fun createQuickCheckin(
        workoutDate: String,
        category: WorkoutCategory,
        durationMin: Int?,
        caption: String,
        jpegBytes: ByteArray,
        photoSource: WorkoutPhotoSource,
        exifTakenAtIso: String?,
        groupIds: List<String>,
    ): RemoteResult<WorkoutCheckin> {
        val session = preferencesStore.getSession()
            ?: return RemoteResult.Error(RemoteErrorKind.UNAUTHORIZED, "Faça login para publicar check-in.")
        if (groupIds.isEmpty()) {
            return RemoteResult.Error(RemoteErrorKind.PARSE_ERROR, "Selecione ao menos um grupo.")
        }
        val checkinId = idGenerator()
        val storagePath = "${session.userId}/$checkinId.jpg"
        val upRes = backend.uploadCheckinPhoto(storagePath, jpegBytes)
        if (upRes is RemoteResult.Error) return upRes

        resolveSafeCheckinCacheFile(checkinId)?.let { cacheFile ->
            writeBytesAtomically(cacheFile, jpegBytes)
            _workoutPhotoVersionFlow.update { it + 1 }
        }

        val todayStr = todayProvider().toString()
        val isRetroactive = workoutDate < todayStr
        val rpcRes = backend.createQuickWorkoutCheckin(
            id = checkinId,
            workoutDate = workoutDate,
            category = category,
            durationMin = durationMin,
            caption = caption,
            photoPath = storagePath,
            photoSource = photoSource,
            exifTakenAtIso = exifTakenAtIso,
            isRetroactive = isRetroactive,
            groupIds = groupIds.distinct(),
        )
        if (rpcRes is RemoteResult.Success) {
            refreshAll()
        }
        return rpcRes
    }

    suspend fun deleteWorkoutCheckin(checkinId: String): RemoteResult<Unit> {
        val res = backend.deleteWorkoutCheckin(checkinId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun createGroupChallenge(
        groupId: String,
        title: String,
        targetCount: Int,
        countMode: ChallengeCountMode,
        startDate: String,
        endDate: String,
    ): RemoteResult<GroupChallenge> {
        val res = backend.createGroupChallenge(groupId, title, targetCount, countMode, startDate, endDate)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun deleteGroupChallenge(challengeId: String): RemoteResult<Unit> {
        val res = backend.deleteGroupChallenge(challengeId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun createWorkoutMeetup(
        groupId: String,
        title: String,
        scheduledDate: String,
        scheduledTime: String,
        locationNote: String,
        inviteeIds: List<String>,
    ): RemoteResult<WorkoutMeetupRemoteDto> {
        val res = backend.createWorkoutMeetup(groupId, title, scheduledDate, scheduledTime, locationNote, inviteeIds)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun respondWorkoutMeetup(meetupId: String, status: MeetupRsvpStatus): RemoteResult<Unit> {
        val res = backend.respondWorkoutMeetup(meetupId, status)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun deleteWorkoutMeetup(meetupId: String): RemoteResult<Unit> {
        val res = backend.deleteWorkoutMeetup(meetupId)
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    suspend fun sendNudge(groupId: String, targetUserId: String): RemoteResult<Unit> {
        val res = backend.sendWorkoutNudge(groupId, targetUserId, todayProvider().toString())
        if (res is RemoteResult.Success) refreshAll()
        return res
    }

    private fun isCardioCheckin(chk: WorkoutCheckin): Boolean {
        if (chk.category == WorkoutCategory.CARDIO || chk.category == WorkoutCategory.RUNNING) return true
        val details = chk.workoutDetails ?: return false
        return details.exercises.any {
            it.muscleGroup.contains("cardio", ignoreCase = true) ||
                it.trackingType == "duration_distance"
        }
    }

    private suspend fun readBundleFromDisk(userId: String): CachedSocialBundle? = withContext(ioDispatcher) {
        val target = resolveCacheFile(userId)
        if (!target.exists()) return@withContext null
        runCatching {
            val raw = target.readText(Charsets.UTF_8)
            json.decodeFromString(CachedSocialBundle.serializer(), raw)
        }.getOrNull()
    }

    private suspend fun writeBundleToDisk(userId: String, bundle: CachedSocialBundle) = withContext(ioDispatcher) {
        val target = resolveCacheFile(userId)
        val encoded = json.encodeToString(CachedSocialBundle.serializer(), bundle)
        writeBytesAtomically(target, encoded.toByteArray(Charsets.UTF_8))
    }

    private fun resolveCacheFile(userId: String): File {
        cacheRootDir.mkdirs()
        return File(cacheRootDir, "social_${safeKey(userId)}.json")
    }

    private suspend fun writeAvatarCacheFile(objectPath: String, bytes: ByteArray) {
        val file = resolveSafeAvatarCacheFile(objectPath) ?: return
        writeBytesAtomically(file, bytes)
    }

    private fun resolveSafeAvatarCacheFile(objectPath: String): File? {
        val clean = objectPath.trimStart('/')
        if (clean.isBlank() || ".." in clean || "\\" in clean) return null
        if (!SAFE_RELATIVE_REGEX.matches(clean)) return null
        avatarCacheDir.mkdirs()
        val candidate = File(avatarCacheDir, clean)
        val rootCanon = runCatching { avatarCacheDir.canonicalPath }.getOrNull() ?: return null
        val candCanon = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!candCanon.startsWith(rootCanon + File.separator)) return null
        return candidate
    }

    private fun resolveSafeCheckinCacheFile(checkinId: String): File? {
        val safe = safeKey(checkinId)
        checkinPhotoCacheDir.mkdirs()
        return File(checkinPhotoCacheDir, "$safe.jpg")
    }

    private suspend fun writeBytesAtomically(target: File, bytes: ByteArray) = withContext(ioDispatcher) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }

    companion object {
        private val SAFE_RELATIVE_REGEX = Regex("^[a-zA-Z0-9_./-]+$")
    }
}
