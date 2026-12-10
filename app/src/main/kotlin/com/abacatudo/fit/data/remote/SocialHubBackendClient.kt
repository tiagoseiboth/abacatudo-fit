package com.abacatudo.fit.data.remote

import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.EmailInviteResult
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.InviteCodePreview
import com.abacatudo.fit.domain.model.MeetupRsvpStatus
import com.abacatudo.fit.domain.model.NotificationPreferences
import com.abacatudo.fit.domain.model.PrivacyConsentSettings
import com.abacatudo.fit.domain.model.SharedDailyResult
import com.abacatudo.fit.domain.model.SocialNotificationItem
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutOverrideStatus
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSchedule
import kotlinx.serialization.Serializable

@Serializable
data class FriendshipRemoteDto(
    val id: String,
    val userLowId: String,
    val userHighId: String,
    val createdAtIso: String,
)

@Serializable
data class BlockedUserRemoteDto(
    val blockedUserId: String,
    val createdAtIso: String,
)

@Serializable
data class FriendshipRequestRemoteDto(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val source: String,
    val status: String,
    val createdAtIso: String,
)

@Serializable
data class UserInviteRemoteDto(
    val id: String,
    val invitedEmailMasked: String,
    val inviteToken: String,
    val status: String,
    val createdAtIso: String,
    val expiresAtIso: String,
)

@Serializable
data class GroupRemoteDto(
    val id: String,
    val name: String,
    val description: String,
    val iconKey: String,
    val imageUrl: String?,
    val inviteCode: String,
    val isPrivate: Boolean,
    val createdBy: String,
    val createdAtIso: String,
    val updatedAtIso: String,
)

@Serializable
data class GroupMemberRemoteDto(
    val groupId: String,
    val userId: String,
    val role: GroupRole,
    val joinedAtIso: String,
)

@Serializable
data class GroupInviteRemoteDto(
    val id: String,
    val groupId: String,
    val inviterId: String,
    val inviteeId: String,
    val status: String,
    val createdAtIso: String,
)

@Serializable
data class SocialRemoteSnapshot(
    val profiles: List<SocialProfile> = emptyList(),
    val friendships: List<FriendshipRemoteDto> = emptyList(),
    val blockedUsers: List<BlockedUserRemoteDto> = emptyList(),
    val friendshipRequests: List<FriendshipRequestRemoteDto> = emptyList(),
    val userInvites: List<UserInviteRemoteDto> = emptyList(),
    val groups: List<GroupRemoteDto> = emptyList(),
    val groupMembers: List<GroupMemberRemoteDto> = emptyList(),
    val groupInvites: List<GroupInviteRemoteDto> = emptyList(),
    val sharedResults: List<SharedDailyResult> = emptyList(),
    val notifications: List<SocialNotificationItem> = emptyList(),
)

@Serializable
data class WorkoutCheckinGroupRemoteDto(
    val checkinId: String,
    val groupId: String,
    val createdAtIso: String,
)

@Serializable
data class WorkoutScheduleOverrideRemoteDto(
    val userId: String,
    val targetDate: String,
    val status: WorkoutOverrideStatus,
    val updatedAtIso: String,
)

@Serializable
data class WorkoutMeetupRemoteDto(
    val id: String,
    val groupId: String,
    val creatorId: String,
    val title: String,
    val scheduledDate: String,
    val scheduledTime: String,
    val locationNote: String,
    val createdAtIso: String,
)

@Serializable
data class WorkoutMeetupRsvpRemoteDto(
    val meetupId: String,
    val userId: String,
    val status: MeetupRsvpStatus,
    val respondedAtIso: String,
)

@Serializable
data class WorkoutNudgeRemoteDto(
    val senderId: String,
    val targetUserId: String,
    val groupId: String,
    val nudgeDate: String,
    val createdAtIso: String,
)

@Serializable
data class WorkoutRemoteSnapshot(
    val schedules: List<WorkoutSchedule> = emptyList(),
    val overrides: List<WorkoutScheduleOverrideRemoteDto> = emptyList(),
    val checkins: List<WorkoutCheckin> = emptyList(),
    val checkinGroups: List<WorkoutCheckinGroupRemoteDto> = emptyList(),
    val challenges: List<GroupChallenge> = emptyList(),
    val meetups: List<WorkoutMeetupRemoteDto> = emptyList(),
    val meetupRsvps: List<WorkoutMeetupRsvpRemoteDto> = emptyList(),
    val nudges: List<WorkoutNudgeRemoteDto> = emptyList(),
)

/** Contrato compartilhado com o Abacatudo Receitas para o hub Amigos, Grupos, Check-ins e Desafios. */
interface SocialHubBackendClient {
    suspend fun ensureProfile(displayName: String? = null): RemoteResult<SocialProfile>

    suspend fun updateProfile(
        displayName: String,
        activityStatus: String,
        avatarUrl: String?,
        consent: PrivacyConsentSettings,
        notificationPreferences: NotificationPreferences,
    ): RemoteResult<SocialProfile>

    suspend fun fetchSocialSnapshot(): RemoteResult<SocialRemoteSnapshot>

    suspend fun fetchWorkoutSnapshot(): RemoteResult<WorkoutRemoteSnapshot>

    suspend fun previewInviteCode(code: String): RemoteResult<InviteCodePreview>

    suspend fun requestFriendByCode(code: String): RemoteResult<String>

    suspend fun requestOrInviteByEmail(email: String): RemoteResult<EmailInviteResult>

    suspend fun respondFriendRequest(requestId: String, accept: Boolean): RemoteResult<Unit>

    suspend fun removeFriend(friendUserId: String): RemoteResult<Unit>

    suspend fun blockUser(targetUserId: String): RemoteResult<Unit>

    suspend fun unblockUser(targetUserId: String): RemoteResult<Unit>

    suspend fun cancelUserInvite(inviteId: String): RemoteResult<Unit>

    suspend fun createGroup(
        name: String,
        description: String,
        iconKey: String,
        imageUrl: String? = null,
    ): RemoteResult<GroupRemoteDto>

    suspend fun updateGroup(
        groupId: String,
        name: String,
        description: String,
        iconKey: String,
        imageUrl: String?,
    ): RemoteResult<GroupRemoteDto>

    suspend fun joinGroupByCode(code: String): RemoteResult<GroupRemoteDto>

    suspend fun inviteFriendToGroup(groupId: String, friendUserId: String): RemoteResult<Unit>

    suspend fun respondGroupInvite(inviteId: String, accept: Boolean): RemoteResult<Unit>

    suspend fun updateGroupMemberRole(groupId: String, targetUserId: String, role: GroupRole): RemoteResult<Unit>

    suspend fun removeGroupMember(groupId: String, targetUserId: String): RemoteResult<Unit>

    suspend fun leaveGroup(groupId: String): RemoteResult<Unit>

    suspend fun markNotificationsRead(notificationIds: List<String>? = null): RemoteResult<Unit>

    suspend fun uploadAvatar(objectPath: String, jpegBytes: ByteArray): RemoteResult<String>

    suspend fun downloadAvatarBytes(objectPath: String): RemoteResult<ByteArray>

    suspend fun uploadCheckinPhoto(storagePath: String, jpegBytes: ByteArray): RemoteResult<String>

    suspend fun downloadCheckinPhoto(storagePath: String): RemoteResult<ByteArray>

    suspend fun createQuickWorkoutCheckin(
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
    ): RemoteResult<WorkoutCheckin>

    suspend fun deleteWorkoutCheckin(checkinId: String): RemoteResult<Unit>

    suspend fun createGroupChallenge(
        groupId: String,
        title: String,
        targetCount: Int,
        countMode: ChallengeCountMode,
        startDate: String,
        endDate: String,
    ): RemoteResult<GroupChallenge>

    suspend fun deleteGroupChallenge(challengeId: String): RemoteResult<Unit>

    suspend fun createWorkoutMeetup(
        groupId: String,
        title: String,
        scheduledDate: String,
        scheduledTime: String,
        locationNote: String,
        inviteeIds: List<String>,
    ): RemoteResult<WorkoutMeetupRemoteDto>

    suspend fun respondWorkoutMeetup(meetupId: String, status: MeetupRsvpStatus): RemoteResult<Unit>

    suspend fun deleteWorkoutMeetup(meetupId: String): RemoteResult<Unit>

    suspend fun sendWorkoutNudge(
        groupId: String,
        targetUserId: String,
        nudgeDate: String,
    ): RemoteResult<Unit>
}
