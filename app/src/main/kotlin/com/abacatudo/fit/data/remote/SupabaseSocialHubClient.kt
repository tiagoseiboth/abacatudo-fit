package com.abacatudo.fit.data.remote

import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.EmailInviteOutcome
import com.abacatudo.fit.domain.model.EmailInviteResult
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.InviteCodePreview
import com.abacatudo.fit.domain.model.InviteRelationshipState
import com.abacatudo.fit.domain.model.LogEntryType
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
import com.abacatudo.fit.domain.model.WorkoutOverrideStatus
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSchedule
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/**
 * Implementação HTTP compartilhada para Amigos, Grupos, Refeições do Receitas,
 * Check-ins de Treino, Desafios e GymBro usando a mesma instância Supabase do Abacatudo.
 */
class SupabaseSocialHubClient(
    private val transport: SupabaseFitClient,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) : SocialHubBackendClient {

    override suspend fun ensureProfile(displayName: String?): RemoteResult<SocialProfile> {
        val body = buildJsonObject {
            if (displayName != null) {
                put("p_display_name", displayName.trim())
            } else {
                put("p_display_name", JsonNull)
            }
        }.toString()
        val res = postRpc("/rest/v1/rpc/ensure_my_profile", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<SocialProfileRowDto>(res.data)?.let {
                RemoteResult.Success(it.toDomain())
            } ?: parseError()
        }
    }

    override suspend fun updateProfile(
        displayName: String,
        activityStatus: String,
        avatarUrl: String?,
        consent: PrivacyConsentSettings,
        notificationPreferences: NotificationPreferences,
    ): RemoteResult<SocialProfile> {
        val prefsObj = buildJsonObject {
            put("friend_request", notificationPreferences.friendRequest)
            put("friend_accepted", notificationPreferences.friendAccepted)
            put("group_invite", notificationPreferences.groupInvite)
            put("group_member_joined", notificationPreferences.groupMemberJoined)
            put("friend_result", notificationPreferences.friendResult)
            put("ranking_changed", notificationPreferences.rankingChanged)
            put("workout_checkin", notificationPreferences.workoutCheckin)
            put("workout_nudge", notificationPreferences.workoutNudge)
            put("meetup_invite", notificationPreferences.meetupInvite)
            put("meetup_response", notificationPreferences.meetupResponse)
            put("challenge_created", notificationPreferences.challengeCreated)
        }
        val legacyBody = buildJsonObject {
            put("p_display_name", displayName.trim())
            put("p_activity_status", activityStatus.trim())
            if (avatarUrl.isNullOrBlank()) put("p_avatar_url", JsonNull) else put("p_avatar_url", avatarUrl.trim())
            put("p_share_results_enabled", consent.shareResultsEnabled)
            put("p_share_calories", consent.shareCalories)
            put("p_share_macros", consent.shareMacros)
            put("p_share_water", consent.shareWater)
            put("p_share_body_metrics", consent.shareBodyMetrics)
            put("p_share_activity_status", consent.shareActivityStatus)
            put("p_notification_prefs", prefsObj)
        }.toString()
        val bodyWithMeals = buildJsonObject {
            put("p_display_name", displayName.trim())
            put("p_activity_status", activityStatus.trim())
            if (avatarUrl.isNullOrBlank()) put("p_avatar_url", JsonNull) else put("p_avatar_url", avatarUrl.trim())
            put("p_share_results_enabled", consent.shareResultsEnabled)
            put("p_share_calories", consent.shareCalories)
            put("p_share_macros", consent.shareMacros)
            put("p_share_water", consent.shareWater)
            put("p_share_body_metrics", consent.shareBodyMetrics)
            put("p_share_activity_status", consent.shareActivityStatus)
            put("p_notification_prefs", prefsObj)
            put("p_share_meals", consent.shareMeals)
        }.toString()

        val firstRaw = transport.authenticatedPostRaw("/rest/v1/rpc/update_social_profile", bodyWithMeals)
        val res = if (isMissingRpcSignatureError(firstRaw)) {
            if (!consent.shareMeals) {
                return RemoteResult.Error(
                    kind = RemoteErrorKind.NOT_FOUND,
                    messagePtBr = "Para desativar o compartilhamento de refeições, aplique a migration 20261209180000_shared_meal_details.sql no Supabase.",
                )
            }
            firstFallbackPost("/rest/v1/rpc/update_social_profile", legacyBody)
        } else {
            firstRaw.toMappedResult()
        }
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<SocialProfileRowDto>(res.data)?.let {
                RemoteResult.Success(it.toDomain())
            } ?: parseError()
        }
    }

    override suspend fun fetchSocialSnapshot(): RemoteResult<SocialRemoteSnapshot> = coroutineScope {
        val profilesDef = async {
            getWithColumnFallback(
                primaryPath = "/rest/v1/social_profiles?select=user_id,display_name,avatar_url,activity_status,invite_code,share_results_enabled,share_calories,share_macros,share_water,share_body_metrics,share_activity_status,notification_prefs,last_active_at,updated_at,share_meals",
                fallbackPath = "/rest/v1/social_profiles?select=user_id,display_name,avatar_url,activity_status,invite_code,share_results_enabled,share_calories,share_macros,share_water,share_body_metrics,share_activity_status,notification_prefs,last_active_at,updated_at",
                missingColumn = "share_meals",
            )
        }
        val friendshipsDef = async { getOk("/rest/v1/friendships?select=id,user_low_id,user_high_id,created_at") }
        val blockedDef = async { getOk("/rest/v1/blocked_users?select=blocked_id,created_at") }
        val requestsDef = async {
            getOk("/rest/v1/friendship_requests?select=id,sender_id,receiver_id,source,status,created_at&status=eq.pending")
        }
        val invitesDef = async {
            getOk("/rest/v1/user_invites?select=id,invited_email_masked,invite_token,status,created_at,expires_at&status=eq.pending")
        }
        val groupsDef = async {
            getOk("/rest/v1/groups?select=id,name,description,icon_key,image_url,invite_code,is_private,created_by,created_at,updated_at")
        }
        val membersDef = async { getOk("/rest/v1/group_members?select=group_id,user_id,role,joined_at") }
        val groupInvitesDef = async {
            getOk("/rest/v1/group_invites?select=id,group_id,inviter_id,invitee_id,status,created_at&status=eq.pending")
        }
        val resultsDef = async {
            getWithColumnFallback(
                primaryPath = "/rest/v1/shared_results?select=user_id,result_date,kcal_consumed,calorie_goal,calorie_goal_met,protein_consumed_g,protein_goal_g,protein_goal_met,carbs_consumed_g,fat_consumed_g,fiber_consumed_g,water_consumed_ml,water_goal_ml,water_goal_met,meal_entry_count,weight_delta_kg,body_fat_percent,adherence_percent,goals_met_count,goals_evaluated_count,updated_at,meals_json&order=result_date.desc&limit=500",
                fallbackPath = "/rest/v1/shared_results?select=user_id,result_date,kcal_consumed,calorie_goal,calorie_goal_met,protein_consumed_g,protein_goal_g,protein_goal_met,carbs_consumed_g,fat_consumed_g,fiber_consumed_g,water_consumed_ml,water_goal_ml,water_goal_met,meal_entry_count,weight_delta_kg,body_fat_percent,adherence_percent,goals_met_count,goals_evaluated_count,updated_at&order=result_date.desc&limit=500",
                missingColumn = "meals_json",
            )
        }
        val notificationsDef = async {
            getOk("/rest/v1/notifications?select=id,type,actor_id,group_id,title,body,is_read,created_at&order=created_at.desc&limit=100")
        }

        val results = listOf(
            profilesDef.await(),
            friendshipsDef.await(),
            blockedDef.await(),
            requestsDef.await(),
            invitesDef.await(),
            groupsDef.await(),
            membersDef.await(),
            groupInvitesDef.await(),
            resultsDef.await(),
            notificationsDef.await(),
        )
        val firstError = results.filterIsInstance<RemoteResult.Error>().firstOrNull()
        if (firstError != null) return@coroutineScope firstError

        val profiles = decodeDto<List<SocialProfileRowDto>>((results[0] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val friendships = decodeDto<List<FriendshipRowDto>>((results[1] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val blocked = decodeDto<List<BlockedUserRowDto>>((results[2] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val requests = decodeDto<List<FriendshipRequestRowDto>>((results[3] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val invites = decodeDto<List<UserInviteRowDto>>((results[4] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val groups = decodeDto<List<GroupRowDto>>((results[5] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val members = decodeDto<List<GroupMemberRowDto>>((results[6] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val groupInvites = decodeDto<List<GroupInviteRowDto>>((results[7] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val sharedResults = decodeDto<List<SharedResultRowDto>>((results[8] as RemoteResult.Success).data) ?: return@coroutineScope parseError()
        val notifications = decodeDto<List<NotificationRowDto>>((results[9] as RemoteResult.Success).data) ?: return@coroutineScope parseError()

        RemoteResult.Success(
            SocialRemoteSnapshot(
                profiles = profiles.map { it.toDomain() },
                friendships = friendships.map { FriendshipRemoteDto(it.id, it.userLowId, it.userHighId, it.createdAt) },
                blockedUsers = blocked.map { BlockedUserRemoteDto(it.blockedId, it.createdAt) },
                friendshipRequests = requests.map {
                    FriendshipRequestRemoteDto(it.id, it.senderId, it.receiverId, it.source, it.status, it.createdAt)
                },
                userInvites = invites.map {
                    UserInviteRemoteDto(it.id, it.invitedEmailMasked, it.inviteToken, it.status, it.createdAt, it.expiresAt)
                },
                groups = groups.map { it.toDomain() },
                groupMembers = members.map {
                    GroupMemberRemoteDto(it.groupId, it.userId, GroupRole.fromRaw(it.role), it.joinedAt)
                },
                groupInvites = groupInvites.map {
                    GroupInviteRemoteDto(it.id, it.groupId, it.inviterId, it.inviteeId, it.status, it.createdAt)
                },
                sharedResults = sharedResults.map { it.toDomain() },
                notifications = notifications.mapNotNull { it.toDomain() },
            ),
        )
    }

    override suspend fun fetchWorkoutSnapshot(): RemoteResult<WorkoutRemoteSnapshot> = coroutineScope {
        val schedulesDef = async { getOk("/rest/v1/workout_schedules?select=*") }
        val overridesDef = async { getOk("/rest/v1/workout_schedule_overrides?select=*") }
        val checkinsDef = async {
            getOk("/rest/v1/workout_checkins?select=*&order=workout_date.desc,created_at.desc&limit=500")
        }
        val checkinGroupsDef = async { getOk("/rest/v1/workout_checkin_groups?select=*") }
        val challengesDef = async { getOk("/rest/v1/group_challenges?select=*&order=created_at.desc") }
        val meetupsDef = async { getOk("/rest/v1/workout_meetups?select=*&order=scheduled_date.asc,scheduled_time.asc") }
        val rsvpsDef = async { getOk("/rest/v1/workout_meetup_rsvps?select=*") }
        val nudgesDef = async { getOk("/rest/v1/workout_nudges?select=*&order=nudge_date.desc&limit=200") }

        val schedulesRes = schedulesDef.await()
        if (schedulesRes is RemoteResult.Error) return@coroutineScope schedulesRes
        val overridesRes = overridesDef.await()
        if (overridesRes is RemoteResult.Error) return@coroutineScope overridesRes
        val checkinsRes = checkinsDef.await()
        if (checkinsRes is RemoteResult.Error) return@coroutineScope checkinsRes
        val checkinGroupsRes = checkinGroupsDef.await()
        if (checkinGroupsRes is RemoteResult.Error) return@coroutineScope checkinGroupsRes
        val challengesRes = challengesDef.await()
        if (challengesRes is RemoteResult.Error) return@coroutineScope challengesRes
        val meetupsRes = meetupsDef.await()
        if (meetupsRes is RemoteResult.Error) return@coroutineScope meetupsRes
        val rsvpsRes = rsvpsDef.await()
        if (rsvpsRes is RemoteResult.Error) return@coroutineScope rsvpsRes
        val nudgesRes = nudgesDef.await()
        if (nudgesRes is RemoteResult.Error) return@coroutineScope nudgesRes

        val schedules = decodeDto<List<WorkoutScheduleRowDto>>((schedulesRes as RemoteResult.Success).data)
            ?.map { it.toDomain() } ?: return@coroutineScope parseError()
        val overrides = decodeDto<List<WorkoutScheduleOverrideRowDto>>((overridesRes as RemoteResult.Success).data)
            ?.mapNotNull { it.toDomain() } ?: return@coroutineScope parseError()
        val checkinGroups = decodeDto<List<WorkoutCheckinGroupRowDto>>((checkinGroupsRes as RemoteResult.Success).data)
            ?.map { WorkoutCheckinGroupRemoteDto(it.checkinId, it.groupId, it.createdAt) }
            ?: return@coroutineScope parseError()
        val groupsByCheckin = checkinGroups.groupBy { it.checkinId }.mapValues { (_, list) -> list.map { it.groupId } }
        val checkins = decodeDto<List<WorkoutCheckinRowDto>>((checkinsRes as RemoteResult.Success).data)
            ?.map { it.toDomain(groupsByCheckin[it.id].orEmpty()) } ?: return@coroutineScope parseError()
        val challenges = decodeDto<List<GroupChallengeRowDto>>((challengesRes as RemoteResult.Success).data)
            ?.map { it.toDomain() } ?: return@coroutineScope parseError()
        val meetups = decodeDto<List<WorkoutMeetupRowDto>>((meetupsRes as RemoteResult.Success).data)
            ?.map { it.toDomain() } ?: return@coroutineScope parseError()
        val rsvps = decodeDto<List<WorkoutMeetupRsvpRowDto>>((rsvpsRes as RemoteResult.Success).data)
            ?.map { it.toDomain() } ?: return@coroutineScope parseError()
        val nudges = decodeDto<List<WorkoutNudgeRowDto>>((nudgesRes as RemoteResult.Success).data)
            ?.map { it.toDomain() } ?: return@coroutineScope parseError()

        RemoteResult.Success(
            WorkoutRemoteSnapshot(
                schedules = schedules,
                overrides = overrides,
                checkins = checkins,
                checkinGroups = checkinGroups,
                challenges = challenges,
                meetups = meetups,
                meetupRsvps = rsvps,
                nudges = nudges,
            ),
        )
    }

    override suspend fun previewInviteCode(code: String): RemoteResult<InviteCodePreview> {
        val body = buildJsonObject { put("p_code", code.trim()) }.toString()
        val res = postRpc("/rest/v1/rpc/preview_invite_code", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<PreviewInviteCodeDto>(res.data)?.let {
                RemoteResult.Success(
                    InviteCodePreview(
                        userId = it.userId,
                        displayName = it.displayName,
                        avatarUrl = it.avatarUrl,
                        activityStatus = it.activityStatus,
                        relationshipState = InviteRelationshipState.fromRaw(it.relationshipState),
                    ),
                )
            } ?: parseError()
        }
    }

    override suspend fun requestFriendByCode(code: String): RemoteResult<String> {
        val body = buildJsonObject { put("p_code", code.trim()) }.toString()
        val res = postRpc("/rest/v1/rpc/request_friend_by_code", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<StatusResponseDto>(res.data)?.let {
                RemoteResult.Success(it.status)
            } ?: parseError()
        }
    }

    override suspend fun requestOrInviteByEmail(email: String): RemoteResult<EmailInviteResult> {
        val body = buildJsonObject { put("p_email", email.trim().lowercase()) }.toString()
        val res = postRpc("/rest/v1/rpc/request_or_invite_by_email", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<EmailInviteResponseDto>(res.data)?.let {
                RemoteResult.Success(
                    EmailInviteResult(
                        outcome = EmailInviteOutcome.fromRaw(it.outcome),
                        maskedEmail = it.maskedEmail,
                        inviteToken = it.inviteToken,
                    ),
                )
            } ?: parseError()
        }
    }

    override suspend fun respondFriendRequest(requestId: String, accept: Boolean): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_request_id", requestId)
            put("p_accept", accept)
        }.toString()
        return postRpc("/rest/v1/rpc/respond_friend_request", body).mapUnit()
    }

    override suspend fun removeFriend(friendUserId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_friend_user_id", friendUserId) }.toString()
        return postRpc("/rest/v1/rpc/remove_friend", body).mapUnit()
    }

    override suspend fun blockUser(targetUserId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_target_user_id", targetUserId) }.toString()
        return postRpc("/rest/v1/rpc/block_user", body).mapUnit()
    }

    override suspend fun unblockUser(targetUserId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_target_user_id", targetUserId) }.toString()
        return postRpc("/rest/v1/rpc/unblock_user", body).mapUnit()
    }

    override suspend fun cancelUserInvite(inviteId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_invite_id", inviteId) }.toString()
        return postRpc("/rest/v1/rpc/cancel_user_invite", body).mapUnit()
    }

    override suspend fun createGroup(
        name: String,
        description: String,
        iconKey: String,
        imageUrl: String?,
    ): RemoteResult<GroupRemoteDto> {
        val body = buildJsonObject {
            put("p_name", name.trim())
            put("p_description", description.trim())
            put("p_icon_key", iconKey.trim())
            if (imageUrl.isNullOrBlank()) put("p_image_url", JsonNull) else put("p_image_url", imageUrl.trim())
        }.toString()
        val res = postRpc("/rest/v1/rpc/create_group", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<GroupRowDto>(res.data)?.let {
                RemoteResult.Success(it.toDomain())
            } ?: parseError()
        }
    }

    override suspend fun updateGroup(
        groupId: String,
        name: String,
        description: String,
        iconKey: String,
        imageUrl: String?,
    ): RemoteResult<GroupRemoteDto> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_name", name.trim())
            put("p_description", description.trim())
            put("p_icon_key", iconKey.trim())
            if (imageUrl.isNullOrBlank()) put("p_image_url", JsonNull) else put("p_image_url", imageUrl.trim())
        }.toString()
        val res = postRpc("/rest/v1/rpc/update_group", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<GroupRowDto>(res.data)?.let {
                RemoteResult.Success(it.toDomain())
            } ?: parseError()
        }
    }

    override suspend fun joinGroupByCode(code: String): RemoteResult<GroupRemoteDto> {
        val body = buildJsonObject { put("p_code", code.trim()) }.toString()
        val res = postRpc("/rest/v1/rpc/join_group_by_code", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<GroupRowDto>(res.data)?.let {
                RemoteResult.Success(it.toDomain())
            } ?: parseError()
        }
    }

    override suspend fun inviteFriendToGroup(groupId: String, friendUserId: String): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_friend_user_id", friendUserId)
        }.toString()
        return postRpc("/rest/v1/rpc/invite_friend_to_group", body).mapUnit()
    }

    override suspend fun respondGroupInvite(inviteId: String, accept: Boolean): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_invite_id", inviteId)
            put("p_accept", accept)
        }.toString()
        return postRpc("/rest/v1/rpc/respond_group_invite", body).mapUnit()
    }

    override suspend fun updateGroupMemberRole(
        groupId: String,
        targetUserId: String,
        role: GroupRole,
    ): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_target_user_id", targetUserId)
            put("p_role", role.rawValue)
        }.toString()
        return postRpc("/rest/v1/rpc/update_group_member_role", body).mapUnit()
    }

    override suspend fun removeGroupMember(groupId: String, targetUserId: String): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_target_user_id", targetUserId)
        }.toString()
        return postRpc("/rest/v1/rpc/remove_group_member", body).mapUnit()
    }

    override suspend fun leaveGroup(groupId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_group_id", groupId) }.toString()
        return postRpc("/rest/v1/rpc/leave_group", body).mapUnit()
    }

    override suspend fun markNotificationsRead(notificationIds: List<String>?): RemoteResult<Unit> {
        val body = buildJsonObject {
            if (notificationIds == null) {
                put("p_notification_ids", JsonNull)
            } else {
                put("p_notification_ids", buildJsonArray { notificationIds.forEach { add(JsonPrimitive(it)) } })
            }
        }.toString()
        return postRpc("/rest/v1/rpc/mark_notifications_read", body).mapUnit()
    }

    override suspend fun uploadAvatar(objectPath: String, jpegBytes: ByteArray): RemoteResult<String> {
        val cleanPath = objectPath.trimStart('/')
        if (cleanPath.isBlank()) {
            return RemoteResult.Error(RemoteErrorKind.INVALID_IMAGE, "Caminho de avatar inválido.")
        }
        val res = transport.authenticatedBinary(
            method = "POST",
            path = "/storage/v1/object/avatars/$cleanPath",
            bytes = jpegBytes,
            contentType = "image/jpeg",
            extraHeaders = mapOf("x-upsert" to "true"),
        )
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> RemoteResult.Success(cleanPath)
        }
    }

    override suspend fun downloadAvatarBytes(objectPath: String): RemoteResult<ByteArray> {
        val cleanPath = objectPath.trimStart('/')
        if (cleanPath.isBlank()) {
            return RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "Avatar não informado.")
        }
        return transport.authenticatedGetBytes("/storage/v1/object/authenticated/avatars/$cleanPath")
    }

    override suspend fun uploadCheckinPhoto(storagePath: String, jpegBytes: ByteArray): RemoteResult<String> {
        val cleanPath = storagePath.trimStart('/')
        val res = transport.authenticatedBinary(
            method = "POST",
            path = "/storage/v1/object/checkin-photos/$cleanPath",
            bytes = jpegBytes,
            contentType = "image/jpeg",
            extraHeaders = mapOf("x-upsert" to "true"),
        )
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> RemoteResult.Success(cleanPath)
        }
    }

    override suspend fun downloadCheckinPhoto(storagePath: String): RemoteResult<ByteArray> {
        val cleanPath = storagePath.trimStart('/')
        if (cleanPath.isBlank()) {
            return RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "Foto não informada.")
        }
        return transport.authenticatedGetBytes("/storage/v1/object/checkin-photos/$cleanPath")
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
    ): RemoteResult<WorkoutCheckin> {
        val cleanGroups = groupIds.distinct()
        val body = buildJsonObject {
            put("p_id", id)
            put("p_workout_date", workoutDate)
            put("p_category", category.rawValue)
            if (durationMin == null) put("p_duration_min", JsonNull) else put("p_duration_min", durationMin)
            put("p_caption", caption.trim().take(240))
            put("p_photo_path", photoPath.trimStart('/'))
            put("p_photo_source", photoSource.rawValue)
            if (exifTakenAtIso.isNullOrBlank()) put("p_exif_taken_at", JsonNull) else put("p_exif_taken_at", exifTakenAtIso.trim())
            put("p_is_retroactive", isRetroactive)
            put(
                "p_group_ids",
                buildJsonArray { cleanGroups.forEach { add(JsonPrimitive(it)) } },
            )
        }.toString()
        val res = postRpc("/rest/v1/rpc/create_workout_checkin", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<WorkoutCheckinRowDto>(res.data)
                ?.let { RemoteResult.Success(it.toDomain(cleanGroups)) }
                ?: parseError()
        }
    }

    override suspend fun deleteWorkoutCheckin(checkinId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_checkin_id", checkinId) }.toString()
        return postRpc("/rest/v1/rpc/delete_workout_checkin", body).mapUnit()
    }

    override suspend fun createGroupChallenge(
        groupId: String,
        title: String,
        targetCount: Int,
        countMode: ChallengeCountMode,
        startDate: String,
        endDate: String,
    ): RemoteResult<GroupChallenge> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_title", title.trim())
            put("p_target_count", targetCount)
            put("p_count_mode", countMode.rawValue)
            put("p_start_date", startDate)
            put("p_end_date", endDate)
        }.toString()
        val res = postRpc("/rest/v1/rpc/create_group_challenge", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<GroupChallengeRowDto>(res.data)
                ?.let { RemoteResult.Success(it.toDomain()) }
                ?: parseError()
        }
    }

    override suspend fun deleteGroupChallenge(challengeId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_challenge_id", challengeId) }.toString()
        return postRpc("/rest/v1/rpc/delete_group_challenge", body).mapUnit()
    }

    override suspend fun createWorkoutMeetup(
        groupId: String,
        title: String,
        scheduledDate: String,
        scheduledTime: String,
        locationNote: String,
        inviteeIds: List<String>,
    ): RemoteResult<WorkoutMeetupRemoteDto> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_title", title.trim())
            put("p_scheduled_date", scheduledDate)
            put("p_scheduled_time", scheduledTime.trim())
            put("p_location_note", locationNote.trim().take(120))
            put(
                "p_invitee_ids",
                buildJsonArray { inviteeIds.distinct().forEach { add(JsonPrimitive(it)) } },
            )
        }.toString()
        val res = postRpc("/rest/v1/rpc/create_workout_meetup", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> decodeDto<WorkoutMeetupRowDto>(res.data)
                ?.let { RemoteResult.Success(it.toDomain()) }
                ?: parseError()
        }
    }

    override suspend fun respondWorkoutMeetup(meetupId: String, status: MeetupRsvpStatus): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_meetup_id", meetupId)
            put("p_status", status.rawValue)
        }.toString()
        return postRpc("/rest/v1/rpc/respond_workout_meetup", body).mapUnit()
    }

    override suspend fun deleteWorkoutMeetup(meetupId: String): RemoteResult<Unit> {
        val body = buildJsonObject { put("p_meetup_id", meetupId) }.toString()
        return postRpc("/rest/v1/rpc/delete_workout_meetup", body).mapUnit()
    }

    override suspend fun sendWorkoutNudge(
        groupId: String,
        targetUserId: String,
        nudgeDate: String,
    ): RemoteResult<Unit> {
        val body = buildJsonObject {
            put("p_group_id", groupId)
            put("p_target_user_id", targetUserId)
            put("p_nudge_date", nudgeDate)
        }.toString()
        return postRpc("/rest/v1/rpc/send_workout_nudge", body).mapUnit()
    }

    private suspend fun getOk(path: String): RemoteResult<String> =
        transport.authenticatedGetRaw(path).toMappedResult()

    private suspend fun getWithColumnFallback(
        primaryPath: String,
        fallbackPath: String,
        missingColumn: String,
    ): RemoteResult<String> {
        val primary = transport.authenticatedGetRaw(primaryPath)
        return if (isMissingColumnError(primary, missingColumn)) {
            getOk(fallbackPath)
        } else {
            primary.toMappedResult()
        }
    }

    private suspend fun postRpc(path: String, bodyJson: String): RemoteResult<String> =
        transport.authenticatedPostRaw(path, bodyJson).toMappedResult()

    private suspend fun firstFallbackPost(path: String, bodyJson: String): RemoteResult<String> =
        transport.authenticatedPostRaw(path, bodyJson).toMappedResult()

    private fun SupabaseFitClient.RawHttpResponse.toMappedResult(): RemoteResult<String> {
        if (error != null) return error
        return if (httpCode in 200..299) {
            RemoteResult.Success(body)
        } else {
            mapSocialHttpError(httpCode, body)
        }
    }

    private fun isMissingColumnError(raw: SupabaseFitClient.RawHttpResponse, columnName: String): Boolean {
        if (raw.error != null || raw.httpCode != 400) return false
        val lower = raw.body.lowercase()
        return columnName.lowercase() in lower &&
            ("42703" in lower || "pgrst204" in lower || "does not exist" in lower)
    }

    private fun isMissingRpcSignatureError(raw: SupabaseFitClient.RawHttpResponse): Boolean {
        if (raw.error != null || raw.httpCode != 404) return false
        val lower = raw.body.lowercase()
        return "pgrst202" in lower || "could not find the function" in lower
    }

    private fun mapSocialHttpError(code: Int, rawBody: String): RemoteResult.Error {
        val combined = rawBody.lowercase()
        val friendly = when {
            "invite_not_found" in combined -> "Código de convite não encontrado."
            "cannot_add_self" in combined -> "Você não pode adicionar ou convidar a si mesmo."
            "already_friends" in combined -> "Vocês já são amigos."
            "request_already_pending" in combined -> "Já existe uma solicitação pendente para este usuário."
            "user_blocked" in combined -> "Não foi possível completar a ação devido às configurações de bloqueio."
            "invalid_email" in combined -> "Informe um endereço de e-mail válido."
            "invalid_display_name" in combined -> "Informe um nome com pelo menos 2 caracteres."
            "group_not_found" in combined -> "Código do grupo não encontrado."
            "already_in_group" in combined -> "Participante já faz parte deste grupo."
            "invite_already_pending" in combined -> "Já existe um convite pendente para este amigo neste grupo."
            "not_friends" in combined -> "Somente amigos adicionados podem ser convidados diretamente para grupos."
            "already_nudged_today" in combined -> "Você já enviou uma cutucada hoje para este amigo neste grupo."
            "target_schedule_private" in combined -> "Este amigo não compartilhou os dias de treino nas configurações."
            "future_workout_date_not_allowed" in combined -> "Não é possível confirmar um treino em uma data futura."
            "forbidden_group" in combined || "forbidden" in combined || code == 403 ->
                "Você não tem permissão para realizar esta ação."
            "not_authenticated" in combined || code == 401 ->
                "Faça login na sua conta para acessar os recursos sociais."
            "pgrst202" in combined || "pgrst205" in combined || code == 404 ->
                "Registro ou recurso social não encontrado no servidor."
            code == 429 -> "Muitas solicitações seguidas. Aguarde alguns instantes e tente novamente."
            code in 500..599 -> "Erro interno no servidor social (HTTP $code)."
            else -> "Erro ao comunicar com o servidor social (HTTP $code)."
        }

        val kind = when {
            code == 401 || "not_authenticated" in combined -> RemoteErrorKind.UNAUTHORIZED
            code == 403 || "forbidden" in combined -> RemoteErrorKind.FORBIDDEN
            code == 404 || "invite_not_found" in combined || "group_not_found" in combined ||
                "pgrst202" in combined || "pgrst205" in combined -> RemoteErrorKind.NOT_FOUND
            code in 500..599 -> RemoteErrorKind.SERVER_ERROR
            code in 400..499 -> RemoteErrorKind.PARSE_ERROR
            else -> RemoteErrorKind.NETWORK_ERROR
        }
        return RemoteResult.Error(kind = kind, messagePtBr = friendly)
    }

    private inline fun <reified T> decodeDto(rawJson: String): T? =
        runCatching { json.decodeFromString<T>(rawJson) }.getOrNull()

    private fun RemoteResult<String>.mapUnit(): RemoteResult<Unit> = when (this) {
        is RemoteResult.Success -> RemoteResult.Success(Unit)
        is RemoteResult.Error -> this
    }

    private fun parseError() = RemoteResult.Error(
        kind = RemoteErrorKind.PARSE_ERROR,
        messagePtBr = "Não foi possível interpretar a resposta do servidor.",
    )

    @Serializable
    private data class SocialProfileRowDto(
        @SerialName("user_id") val userId: String,
        @SerialName("display_name") val displayName: String,
        @SerialName("avatar_url") val avatarUrl: String? = null,
        @SerialName("activity_status") val activityStatus: String = "",
        @SerialName("invite_code") val inviteCode: String = "",
        @SerialName("share_results_enabled") val shareResultsEnabled: Boolean = true,
        @SerialName("share_calories") val shareCalories: Boolean = true,
        @SerialName("share_macros") val shareMacros: Boolean = true,
        @SerialName("share_water") val shareWater: Boolean = true,
        @SerialName("share_body_metrics") val shareBodyMetrics: Boolean = false,
        @SerialName("share_activity_status") val shareActivityStatus: Boolean = true,
        @SerialName("share_meals") val shareMeals: Boolean = true,
        @SerialName("notification_prefs") val notificationPrefs: NotificationPrefsDto = NotificationPrefsDto(),
        @SerialName("last_active_at") val lastActiveAt: String = "",
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain() = SocialProfile(
            userId = userId,
            displayName = displayName,
            avatarUrl = avatarUrl,
            activityStatus = if (shareActivityStatus) activityStatus else "",
            inviteCode = inviteCode,
            consent = PrivacyConsentSettings(
                shareResultsEnabled = shareResultsEnabled,
                shareCalories = shareCalories,
                shareMacros = shareMacros,
                shareWater = shareWater,
                shareBodyMetrics = shareBodyMetrics,
                shareActivityStatus = shareActivityStatus,
                shareMeals = shareMeals,
            ),
            notificationPreferences = notificationPrefs.toDomain(),
            lastActiveAtIso = lastActiveAt,
            updatedAtIso = updatedAt,
        )
    }

    @Serializable
    private data class NotificationPrefsDto(
        @SerialName("friend_request") val friendRequest: Boolean = true,
        @SerialName("friend_accepted") val friendAccepted: Boolean = true,
        @SerialName("group_invite") val groupInvite: Boolean = true,
        @SerialName("group_member_joined") val groupMemberJoined: Boolean = true,
        @SerialName("friend_result") val friendResult: Boolean = true,
        @SerialName("ranking_changed") val rankingChanged: Boolean = true,
        @SerialName("workout_checkin") val workoutCheckin: Boolean = true,
        @SerialName("workout_nudge") val workoutNudge: Boolean = true,
        @SerialName("meetup_invite") val meetupInvite: Boolean = true,
        @SerialName("meetup_response") val meetupResponse: Boolean = true,
        @SerialName("challenge_created") val challengeCreated: Boolean = true,
    ) {
        fun toDomain() = NotificationPreferences(
            friendRequest = friendRequest,
            friendAccepted = friendAccepted,
            groupInvite = groupInvite,
            groupMemberJoined = groupMemberJoined,
            friendResult = friendResult,
            rankingChanged = rankingChanged,
            workoutCheckin = workoutCheckin,
            workoutNudge = workoutNudge,
            meetupInvite = meetupInvite,
            meetupResponse = meetupResponse,
            challengeCreated = challengeCreated,
        )
    }

    @Serializable
    private data class FriendshipRowDto(
        val id: String,
        @SerialName("user_low_id") val userLowId: String,
        @SerialName("user_high_id") val userHighId: String,
        @SerialName("created_at") val createdAt: String = "",
    )

    @Serializable
    private data class BlockedUserRowDto(
        @SerialName("blocked_id") val blockedId: String,
        @SerialName("created_at") val createdAt: String = "",
    )

    @Serializable
    private data class FriendshipRequestRowDto(
        val id: String,
        @SerialName("sender_id") val senderId: String,
        @SerialName("receiver_id") val receiverId: String,
        val source: String = "code",
        val status: String = "pending",
        @SerialName("created_at") val createdAt: String = "",
    )

    @Serializable
    private data class UserInviteRowDto(
        val id: String,
        @SerialName("invited_email_masked") val invitedEmailMasked: String,
        @SerialName("invite_token") val inviteToken: String,
        val status: String = "pending",
        @SerialName("created_at") val createdAt: String = "",
        @SerialName("expires_at") val expiresAt: String = "",
    )

    @Serializable
    private data class GroupRowDto(
        val id: String,
        val name: String,
        val description: String = "",
        @SerialName("icon_key") val iconKey: String = "avocado",
        @SerialName("image_url") val imageUrl: String? = null,
        @SerialName("invite_code") val inviteCode: String = "",
        @SerialName("is_private") val isPrivate: Boolean = true,
        @SerialName("created_by") val createdBy: String = "",
        @SerialName("created_at") val createdAt: String = "",
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain() = GroupRemoteDto(
            id = id,
            name = name,
            description = description,
            iconKey = iconKey,
            imageUrl = imageUrl,
            inviteCode = inviteCode,
            isPrivate = isPrivate,
            createdBy = createdBy,
            createdAtIso = createdAt,
            updatedAtIso = updatedAt,
        )
    }

    @Serializable
    private data class GroupMemberRowDto(
        @SerialName("group_id") val groupId: String,
        @SerialName("user_id") val userId: String,
        val role: String = "member",
        @SerialName("joined_at") val joinedAt: String = "",
    )

    @Serializable
    private data class GroupInviteRowDto(
        val id: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("inviter_id") val inviterId: String,
        @SerialName("invitee_id") val inviteeId: String,
        val status: String = "pending",
        @SerialName("created_at") val createdAt: String = "",
    )

    @Serializable
    private data class SharedMealItemDto(
        @SerialName("meal_type") val mealType: String = "",
        @SerialName("entry_type") val entryType: String = "FOOD",
        val title: String = "",
        @SerialName("quantity_label") val quantityLabel: String = "",
        val kcal: Int? = null,
        @SerialName("protein_g") val proteinG: Double? = null,
        @SerialName("carbs_g") val carbsG: Double? = null,
        @SerialName("fat_g") val fatG: Double? = null,
        @SerialName("fiber_g") val fiberG: Double? = null,
        @SerialName("logged_at_ms") val loggedAtMs: Long = 0L,
    ) {
        fun toDomain(): SharedMealItem? {
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) return null
            val parsedMeal = runCatching { MealType.valueOf(mealType.trim().uppercase()) }.getOrNull()
                ?: return null
            val parsedEntry = runCatching { LogEntryType.valueOf(entryType.trim().uppercase()) }
                .getOrDefault(LogEntryType.FOOD)
            return SharedMealItem(
                mealType = parsedMeal,
                entryType = parsedEntry,
                title = cleanTitle,
                quantityLabel = quantityLabel.trim(),
                kcal = kcal,
                proteinG = proteinG,
                carbsG = carbsG,
                fatG = fatG,
                fiberG = fiberG,
                loggedAtEpochMs = loggedAtMs,
            )
        }
    }

    @Serializable
    private data class SharedResultRowDto(
        @SerialName("user_id") val userId: String = "",
        @SerialName("result_date") val resultDate: String = "",
        @SerialName("kcal_consumed") val kcalConsumed: Int? = null,
        @SerialName("calorie_goal") val calorieGoal: Int? = null,
        @SerialName("calorie_goal_met") val calorieGoalMet: Boolean? = null,
        @SerialName("protein_consumed_g") val proteinConsumedG: Double? = null,
        @SerialName("protein_goal_g") val proteinGoalG: Int? = null,
        @SerialName("protein_goal_met") val proteinGoalMet: Boolean? = null,
        @SerialName("carbs_consumed_g") val carbsConsumedG: Double? = null,
        @SerialName("fat_consumed_g") val fatConsumedG: Double? = null,
        @SerialName("fiber_consumed_g") val fiberConsumedG: Double? = null,
        @SerialName("water_consumed_ml") val waterConsumedMl: Int? = null,
        @SerialName("water_goal_ml") val waterGoalMl: Int? = null,
        @SerialName("water_goal_met") val waterGoalMet: Boolean? = null,
        @SerialName("meal_entry_count") val mealEntryCount: Int = 0,
        @SerialName("weight_delta_kg") val weightDeltaKg: Double? = null,
        @SerialName("body_fat_percent") val bodyFatPercent: Double? = null,
        @SerialName("adherence_percent") val adherencePercent: Double? = null,
        @SerialName("goals_met_count") val goalsMetCount: Int = 0,
        @SerialName("goals_evaluated_count") val goalsEvaluatedCount: Int = 0,
        @SerialName("meals_json") val mealsJson: List<SharedMealItemDto>? = null,
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain() = SharedDailyResult(
            userId = userId,
            resultDate = resultDate,
            kcalConsumed = kcalConsumed,
            calorieGoal = calorieGoal,
            calorieGoalMet = calorieGoalMet,
            proteinConsumedG = proteinConsumedG,
            proteinGoalG = proteinGoalG,
            proteinGoalMet = proteinGoalMet,
            carbsConsumedG = carbsConsumedG,
            fatConsumedG = fatConsumedG,
            fiberConsumedG = fiberConsumedG,
            waterConsumedMl = waterConsumedMl,
            waterGoalMl = waterGoalMl,
            waterGoalMet = waterGoalMet,
            mealEntryCount = mealEntryCount,
            weightDeltaKg = weightDeltaKg,
            bodyFatPercent = bodyFatPercent,
            adherencePercent = adherencePercent,
            goalsMetCount = goalsMetCount,
            goalsEvaluatedCount = goalsEvaluatedCount,
            updatedAtEpochMs = parseIsoEpochMs(updatedAt),
            meals = mealsJson?.mapNotNull { it.toDomain() }.orEmpty(),
        )
    }

    @Serializable
    private data class NotificationRowDto(
        val id: String,
        val type: String,
        @SerialName("actor_id") val actorId: String? = null,
        @SerialName("group_id") val groupId: String? = null,
        val title: String,
        val body: String,
        @SerialName("is_read") val isRead: Boolean = false,
        @SerialName("created_at") val createdAt: String = "",
    ) {
        fun toDomain(): SocialNotificationItem? {
            val parsedType = SocialNotificationType.fromRaw(type) ?: return null
            return SocialNotificationItem(
                id = id,
                type = parsedType,
                actorId = actorId,
                groupId = groupId,
                title = title,
                body = body,
                isRead = isRead,
                createdAtEpochMs = parseIsoEpochMs(createdAt),
            )
        }
    }

    @Serializable
    private data class PreviewInviteCodeDto(
        @SerialName("user_id") val userId: String,
        @SerialName("display_name") val displayName: String,
        @SerialName("avatar_url") val avatarUrl: String? = null,
        @SerialName("activity_status") val activityStatus: String = "",
        @SerialName("relationship_state") val relationshipState: String = "NONE",
    )

    @Serializable
    private data class StatusResponseDto(val status: String = "")

    @Serializable
    private data class EmailInviteResponseDto(
        val outcome: String,
        @SerialName("masked_email") val maskedEmail: String,
        @SerialName("invite_token") val inviteToken: String? = null,
    )

    @Serializable
    private data class WorkoutScheduleRowDto(
        @SerialName("user_id") val userId: String,
        @SerialName("planned_weekdays") val plannedWeekdays: List<Int> = emptyList(),
        @SerialName("weekly_goal") val weeklyGoal: Int = 3,
        @SerialName("reminder_enabled") val reminderEnabled: Boolean = false,
        @SerialName("reminder_time") val reminderTime: String = "18:00",
        @SerialName("share_schedule_with_groups") val shareScheduleWithGroups: Boolean = true,
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain() = WorkoutSchedule(
            userId = userId,
            plannedWeekdays = plannedWeekdays.filter { it in 1..7 }.toSet(),
            weeklyGoal = weeklyGoal.coerceIn(1, 7),
            reminderEnabled = reminderEnabled,
            reminderTime = reminderTime,
            shareScheduleWithGroups = shareScheduleWithGroups,
            updatedAtIso = updatedAt,
        )
    }

    @Serializable
    private data class WorkoutScheduleOverrideRowDto(
        @SerialName("user_id") val userId: String,
        @SerialName("target_date") val targetDate: String,
        val status: String,
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain(): WorkoutScheduleOverrideRemoteDto? {
            val st = WorkoutOverrideStatus.fromRaw(status) ?: return null
            return WorkoutScheduleOverrideRemoteDto(userId, targetDate, st, updatedAt)
        }
    }

    @Serializable
    private data class WorkoutCheckinRowDto(
        val id: String,
        @SerialName("user_id") val userId: String,
        @SerialName("workout_date") val workoutDate: String,
        val category: String,
        @SerialName("duration_min") val durationMin: Int? = null,
        val caption: String = "",
        @SerialName("photo_path") val photoPath: String,
        @SerialName("photo_source") val photoSource: String,
        @SerialName("exif_taken_at") val exifTakenAt: String? = null,
        @SerialName("is_retroactive") val isRetroactive: Boolean = false,
        @SerialName("workout_details_json") val workoutDetailsJson: JsonElement? = null,
        @SerialName("created_at") val createdAt: String = "",
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain(groupIds: List<String>) = WorkoutCheckin(
            id = id,
            userId = userId,
            workoutDate = workoutDate,
            category = WorkoutCategory.fromRaw(category),
            durationMin = durationMin,
            caption = caption,
            localPhotoPath = null,
            remotePhotoPath = photoPath,
            photoSource = WorkoutPhotoSource.fromRaw(photoSource),
            exifTakenAtIso = exifTakenAt,
            isRetroactive = isRetroactive,
            createdAtIso = createdAt,
            updatedAtIso = updatedAt,
            groupIds = groupIds,
            workoutDetailsJson = (workoutDetailsJson as? JsonObject)?.toString(),
        )
    }

    @Serializable
    private data class WorkoutCheckinGroupRowDto(
        @SerialName("checkin_id") val checkinId: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("created_at") val createdAt: String = "",
    )

    @Serializable
    private data class GroupChallengeRowDto(
        val id: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("created_by") val createdBy: String,
        val title: String,
        @SerialName("target_count") val targetCount: Int,
        @SerialName("count_mode") val countMode: String = "unique_days",
        @SerialName("start_date") val startDate: String,
        @SerialName("end_date") val endDate: String,
        val status: String = "active",
        @SerialName("created_at") val createdAt: String = "",
    ) {
        fun toDomain() = GroupChallenge(
            id = id,
            groupId = groupId,
            createdBy = createdBy,
            title = title,
            targetCount = targetCount,
            countMode = ChallengeCountMode.fromRaw(countMode),
            startDate = startDate,
            endDate = endDate,
            status = status,
            createdAtIso = createdAt,
        )
    }

    @Serializable
    private data class WorkoutMeetupRowDto(
        val id: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("creator_id") val creatorId: String,
        val title: String,
        @SerialName("scheduled_date") val scheduledDate: String,
        @SerialName("scheduled_time") val scheduledTime: String,
        @SerialName("location_note") val locationNote: String = "",
        @SerialName("created_at") val createdAt: String = "",
    ) {
        fun toDomain() = WorkoutMeetupRemoteDto(
            id = id,
            groupId = groupId,
            creatorId = creatorId,
            title = title,
            scheduledDate = scheduledDate,
            scheduledTime = scheduledTime,
            locationNote = locationNote,
            createdAtIso = createdAt,
        )
    }

    @Serializable
    private data class WorkoutMeetupRsvpRowDto(
        @SerialName("meetup_id") val meetupId: String,
        @SerialName("user_id") val userId: String,
        val status: String,
        @SerialName("responded_at") val respondedAt: String = "",
    ) {
        fun toDomain() = WorkoutMeetupRsvpRemoteDto(
            meetupId = meetupId,
            userId = userId,
            status = MeetupRsvpStatus.fromRaw(status),
            respondedAtIso = respondedAt,
        )
    }

    @Serializable
    private data class WorkoutNudgeRowDto(
        @SerialName("sender_id") val senderId: String,
        @SerialName("target_user_id") val targetUserId: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("nudge_date") val nudgeDate: String,
        @SerialName("created_at") val createdAt: String = "",
    ) {
        fun toDomain() = WorkoutNudgeRemoteDto(
            senderId = senderId,
            targetUserId = targetUserId,
            groupId = groupId,
            nudgeDate = nudgeDate,
            createdAtIso = createdAt,
        )
    }

    companion object {
        private fun parseIsoEpochMs(iso: String): Long =
            if (iso.isBlank()) 0L else runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)
    }
}
