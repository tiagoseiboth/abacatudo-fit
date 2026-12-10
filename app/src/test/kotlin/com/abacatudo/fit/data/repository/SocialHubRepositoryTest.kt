package com.abacatudo.fit.data.repository

import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.remote.FriendshipRemoteDto
import com.abacatudo.fit.data.remote.GroupInviteRemoteDto
import com.abacatudo.fit.data.remote.GroupMemberRemoteDto
import com.abacatudo.fit.data.remote.GroupRemoteDto
import com.abacatudo.fit.data.remote.RemoteErrorKind
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.data.remote.SocialHubBackendClient
import com.abacatudo.fit.data.remote.SocialRemoteSnapshot
import com.abacatudo.fit.data.remote.WorkoutCheckinGroupRemoteDto
import com.abacatudo.fit.data.remote.WorkoutMeetupRemoteDto
import com.abacatudo.fit.data.remote.WorkoutNudgeRemoteDto
import com.abacatudo.fit.data.remote.WorkoutRemoteSnapshot
import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.EmailInviteOutcome
import com.abacatudo.fit.domain.model.EmailInviteResult
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.InviteCodePreview
import com.abacatudo.fit.domain.model.InviteRelationshipState
import com.abacatudo.fit.domain.model.MealType
import com.abacatudo.fit.domain.model.MeetupRsvpStatus
import com.abacatudo.fit.domain.model.NotificationPreferences
import com.abacatudo.fit.domain.model.PrivacyConsentSettings
import com.abacatudo.fit.domain.model.SharedDailyResult
import com.abacatudo.fit.domain.model.SharedMealItem
import com.abacatudo.fit.domain.model.SocialNotificationItem
import com.abacatudo.fit.domain.model.SocialNotificationType
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSchedule
import com.abacatudo.fit.testutil.FakeNetworkStatus
import com.abacatudo.fit.testutil.FakePreferencesStore
import com.abacatudo.fit.testutil.FakeSocialSyncDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class SocialHubRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSocialHubBackend(
        var socialSnapshot: SocialRemoteSnapshot,
        var workoutSnapshot: WorkoutRemoteSnapshot,
    ) : SocialHubBackendClient {
        var checkinPhotoDownloadCalls = 0
        val checkinPhotos = mutableMapOf<String, ByteArray>()

        override suspend fun ensureProfile(displayName: String?) = RemoteResult.Success(SocialProfile("u-1", displayName ?: "Ana"))
        override suspend fun updateProfile(
            displayName: String,
            activityStatus: String,
            avatarUrl: String?,
            consent: PrivacyConsentSettings,
            notificationPreferences: NotificationPreferences,
        ) = RemoteResult.Success(SocialProfile("u-1", displayName, avatarUrl, activityStatus, consent = consent, notificationPreferences = notificationPreferences))
        override suspend fun fetchSocialSnapshot() = RemoteResult.Success(socialSnapshot)
        override suspend fun fetchWorkoutSnapshot() = RemoteResult.Success(workoutSnapshot)
        override suspend fun previewInviteCode(code: String) = RemoteResult.Success(InviteCodePreview("u-9", "Novo", relationshipState = InviteRelationshipState.NONE))
        override suspend fun requestFriendByCode(code: String) = RemoteResult.Success("pending")
        override suspend fun requestOrInviteByEmail(email: String) = RemoteResult.Success(EmailInviteResult(EmailInviteOutcome.REQUEST_SENT, email))
        override suspend fun respondFriendRequest(requestId: String, accept: Boolean) = RemoteResult.Success(Unit)
        override suspend fun removeFriend(friendUserId: String) = RemoteResult.Success(Unit)
        override suspend fun blockUser(targetUserId: String) = RemoteResult.Success(Unit)
        override suspend fun unblockUser(targetUserId: String) = RemoteResult.Success(Unit)
        override suspend fun cancelUserInvite(inviteId: String) = RemoteResult.Success(Unit)
        override suspend fun createGroup(name: String, description: String, iconKey: String, imageUrl: String?) =
            RemoteResult.Success(GroupRemoteDto("g-new", name, description, iconKey, imageUrl, "GRP-NEW", true, "u-1", "", ""))
        override suspend fun updateGroup(groupId: String, name: String, description: String, iconKey: String, imageUrl: String?) =
            RemoteResult.Success(GroupRemoteDto(groupId, name, description, iconKey, imageUrl, "GRP-1", true, "u-1", "", ""))
        override suspend fun joinGroupByCode(code: String) =
            RemoteResult.Success(GroupRemoteDto("g-join", "Joined", "", "fitness", null, code, true, "u-2", "", ""))
        override suspend fun inviteFriendToGroup(groupId: String, friendUserId: String) = RemoteResult.Success(Unit)
        override suspend fun respondGroupInvite(inviteId: String, accept: Boolean) = RemoteResult.Success(Unit)
        override suspend fun updateGroupMemberRole(groupId: String, targetUserId: String, role: GroupRole) = RemoteResult.Success(Unit)
        override suspend fun removeGroupMember(groupId: String, targetUserId: String) = RemoteResult.Success(Unit)
        override suspend fun leaveGroup(groupId: String) = RemoteResult.Success(Unit)
        override suspend fun markNotificationsRead(notificationIds: List<String>?) = RemoteResult.Success(Unit)
        override suspend fun uploadAvatar(objectPath: String, jpegBytes: ByteArray) = RemoteResult.Success(objectPath)
        override suspend fun downloadAvatarBytes(objectPath: String) = RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "missing")
        override suspend fun uploadCheckinPhoto(storagePath: String, jpegBytes: ByteArray): RemoteResult<String> {
            checkinPhotos[storagePath] = jpegBytes
            return RemoteResult.Success(storagePath)
        }
        override suspend fun downloadCheckinPhoto(storagePath: String): RemoteResult<ByteArray> {
            checkinPhotoDownloadCalls += 1
            return checkinPhotos[storagePath]?.let { RemoteResult.Success(it) }
                ?: RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "missing")
        }
        override suspend fun createQuickWorkoutCheckin(
            id: String,
            workoutDate: String,
            category: WorkoutCategory,
            durationMin: Int?,
            caption: String,
            photoPath: String,
            photoSource: WorkoutPhotoSource,
            exifTakenAtIso: String?,
            isRetroactive: Boolean,
            groupIds: List<String>,
        ) = RemoteResult.Success(WorkoutCheckin(id, "u-1", workoutDate, category, durationMin, caption, null, photoPath, photoSource, exifTakenAtIso, isRetroactive, groupIds = groupIds))
        override suspend fun deleteWorkoutCheckin(checkinId: String) = RemoteResult.Success(Unit)
        override suspend fun createGroupChallenge(groupId: String, title: String, targetCount: Int, countMode: ChallengeCountMode, startDate: String, endDate: String) =
            RemoteResult.Success(GroupChallenge("ch-new", groupId, "u-1", title, targetCount, countMode, startDate, endDate))
        override suspend fun deleteGroupChallenge(challengeId: String) = RemoteResult.Success(Unit)
        override suspend fun createWorkoutMeetup(groupId: String, title: String, scheduledDate: String, scheduledTime: String, locationNote: String, inviteeIds: List<String>) =
            RemoteResult.Success(WorkoutMeetupRemoteDto("m-new", groupId, "u-1", title, scheduledDate, scheduledTime, locationNote, ""))
        override suspend fun respondWorkoutMeetup(meetupId: String, status: MeetupRsvpStatus) = RemoteResult.Success(Unit)
        override suspend fun deleteWorkoutMeetup(meetupId: String) = RemoteResult.Success(Unit)
        override suspend fun sendWorkoutNudge(groupId: String, targetUserId: String, nudgeDate: String) = RemoteResult.Success(Unit)
    }

    @Test
    fun `refreshAll caches per user on disk, merges nutrition + workouts, deduplicates feed, and respects auth switches`() = runTest {
        val root = tempFolder.newFolder("hub")
        val today = LocalDate.of(2026, 12, 10) // Thursday
        val backend = FakeSocialHubBackend(
            socialSnapshot = SocialRemoteSnapshot(
                profiles = listOf(
                    SocialProfile("u-1", "Ana"),
                    SocialProfile("u-2", "Bruno"),
                    SocialProfile("u-3", "Carlos"),
                ),
                friendships = listOf(FriendshipRemoteDto("fr-1", "u-1", "u-2", "2026-12-01T00:00:00Z")),
                groups = listOf(
                    GroupRemoteDto("g-1", "Academia Top", "", "fitness", null, "GRP-1", true, "u-1", "", ""),
                    GroupRemoteDto("g-2", "Corrida 5K", "", "run", null, "GRP-2", true, "u-2", "", ""),
                ),
                groupMembers = listOf(
                    GroupMemberRemoteDto("g-1", "u-1", GroupRole.OWNER, ""),
                    GroupMemberRemoteDto("g-1", "u-2", GroupRole.MEMBER, ""),
                    GroupMemberRemoteDto("g-1", "u-3", GroupRole.MEMBER, ""),
                    GroupMemberRemoteDto("g-2", "u-1", GroupRole.MEMBER, ""),
                    GroupMemberRemoteDto("g-2", "u-2", GroupRole.OWNER, ""),
                ),
                groupInvites = listOf(GroupInviteRemoteDto("gi-1", "g-3", "u-2", "u-1", "pending", "")),
                sharedResults = listOf(
                    SharedDailyResult(
                        userId = "u-2",
                        resultDate = "2026-12-10",
                        kcalConsumed = 2250,
                        proteinConsumedG = 155.0,
                        waterConsumedMl = 2800,
                        adherencePercent = 92.0,
                        goalsMetCount = 3,
                        goalsEvaluatedCount = 3,
                        mealEntryCount = 2,
                        meals = listOf(SharedMealItem(MealType.LUNCH, title = "Frango e arroz", kcal = 650)),
                    ),
                ),
                notifications = listOf(
                    SocialNotificationItem("n-1", SocialNotificationType.WORKOUT_CHECKIN, "u-2", "g-1", "Check-in", "Bruno treinou", isRead = false, createdAtEpochMs = 100L),
                    SocialNotificationItem("n-2", SocialNotificationType.FRIEND_RESULT, "u-2", null, "Dieta", "Ok", isRead = true, createdAtEpochMs = 50L),
                ),
            ),
            workoutSnapshot = WorkoutRemoteSnapshot(
                schedules = listOf(
                    WorkoutSchedule("u-2", plannedWeekdays = setOf(4), shareScheduleWithGroups = true),
                    WorkoutSchedule("u-3", plannedWeekdays = setOf(4), shareScheduleWithGroups = true),
                ),
                checkins = listOf(
                    // Bruno postou check-in compartilhado nos 2 grupos -> deve aparecer 1 vez no feed geral com os 2 nomes
                    WorkoutCheckin("chk-bruno", "u-2", "2026-12-10", WorkoutCategory.CARDIO, durationMin = 40, caption = "Bike", remotePhotoPath = "u-2/chk-bruno.jpg", groupIds = listOf("g-1", "g-2")),
                ),
                checkinGroups = listOf(
                    WorkoutCheckinGroupRemoteDto("chk-bruno", "g-1", ""),
                    WorkoutCheckinGroupRemoteDto("chk-bruno", "g-2", ""),
                ),
                nudges = emptyList<WorkoutNudgeRemoteDto>(),
            ),
        ).apply {
            checkinPhotos["u-2/chk-bruno.jpg"] = byteArrayOf(11, 22, 33)
        }

        val prefStore = FakePreferencesStore(
            FitPreferences(),
            StoredSupabaseSession("jwt-1", "ref-1", 9999999999L, "u-1", "ana@abacatudo.com", "Ana"),
        )
        val syncDao = FakeSocialSyncDao()
        val net = FakeNetworkStatus(online = true, wifi = true)
        val cacheDir = File(root, "cache")
        val avatarsDir = File(root, "avatars")
        val checkinsDir = File(root, "checkins")

        val repo = SocialHubRepository(
            backend = backend,
            preferencesStore = prefStore,
            socialSyncDao = syncDao,
            cacheRootDir = cacheDir,
            avatarCacheDir = avatarsDir,
            checkinPhotoCacheDir = checkinsDir,
            networkStatus = net,
            todayProvider = { today },
        )

        val refreshRes = repo.refreshAll()
        assertTrue(refreshRes is RemoteResult.Success)
        assertEquals(2, syncDao.groups.value.size)
        assertEquals(2, repo.observeUnreadBadgeCount().first()) // 1 notif nao lida + 1 convite grupo

        val dash = repo.observeDashboardData().first()
        assertEquals(1, dash.friends.size)
        val bruno = dash.friends.first()
        assertEquals(2250, bruno.latestResult?.kcalConsumed)
        assertEquals(1, bruno.workoutsLast7Days)
        assertTrue(bruno.didCardioLast7Days)
        assertEquals("chk-bruno", bruno.latestWorkoutCheckin?.id)

        // Feed cross-group deduplicado com os 2 nomes de grupo
        assertEquals(1, dash.workoutFeedItems.size)
        assertEquals(listOf("Academia Top", "Corrida 5K"), dash.workoutFeedItems.first().groupNames)

        // Nudge candidates no grupo g-1: Bruno ja treinou hoje; apenas Carlos fica elegivel
        val g1Detail = repo.observeGroupDetailData("g-1").first()!!
        assertEquals(1, g1Detail.nudgeCandidatesToday.size)
        assertEquals("u-3", g1Detail.nudgeCandidatesToday.first().member.profile.userId)

        // Check-in photo download cache hit
        val chkObj = bruno.latestWorkoutCheckin!!
        val f1 = repo.ensureCheckinPhotoCached(chkObj)
        val f2 = repo.ensureCheckinPhotoCached(chkObj)
        assertNotNull(f1)
        assertEquals(f1?.absolutePath, f2?.absolutePath)
        assertEquals(1, backend.checkinPhotoDownloadCalls)

        // Offline em nova instancia do repositorio recarrega snapshot do disco
        net.online = false
        val offlineRepo = SocialHubRepository(
            backend = backend,
            preferencesStore = prefStore,
            socialSyncDao = syncDao,
            cacheRootDir = cacheDir,
            avatarCacheDir = avatarsDir,
            checkinPhotoCacheDir = checkinsDir,
            networkStatus = net,
            todayProvider = { today },
        )
        offlineRepo.ensureLoadedForCurrentUser()
        assertEquals(1, offlineRepo.observeDashboardData().first().friends.size)

        // Logout limpa estado visivel imediatamente
        prefStore.clearSession()
        val afterLogout = offlineRepo.observeDashboardData().first()
        assertTrue(afterLogout.friends.isEmpty())
        assertNull(afterLogout.myProfile)
        assertFalse(offlineRepo.observeUnreadBadgeCount().first() > 0)
    }
}
