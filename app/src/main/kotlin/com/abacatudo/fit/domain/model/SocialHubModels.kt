package com.abacatudo.fit.domain.model

import com.abacatudo.fit.domain.calc.WorkoutCalculators
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

enum class MealType(val labelPtBr: String) {
    BREAKFAST("Café da manhã"),
    LUNCH("Almoço"),
    DINNER("Jantar"),
    SNACKS("Lanches"),
}

enum class LogEntryType {
    RECIPE,
    FOOD,
}

enum class GroupRole(val rawValue: String, val labelPtBr: String) {
    OWNER("owner", "Dono"),
    ADMIN("admin", "Admin"),
    MEMBER("member", "Membro");

    val isAdminOrOwner: Boolean
        get() = this == OWNER || this == ADMIN

    companion object {
        fun fromRaw(raw: String?): GroupRole =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: MEMBER
    }
}

enum class RankingPeriod(val labelPtBr: String) {
    DAILY("Hoje"),
    WEEKLY("7 dias"),
    MONTHLY("30 dias"),
    ALL_TIME("Histórico"),
}

enum class RankingCriterion(val labelPtBr: String) {
    BEST_RESULT("Melhor resultado"),
    ACCUMULATED("Acumulado"),
    EVOLUTION("Evolução"),
    RECORD_COUNT("Registros"),
}

enum class WorkoutRankingCriterion(val labelPtBr: String) {
    TRAINED_DAYS("Dias treinados"),
    LONGEST_STREAK("Maior streak"),
    SCHEDULE_ADHERENCE("% da agenda"),
    TOTAL_CHECKINS("Check-ins"),
}

enum class SocialNotificationType(val rawValue: String, val labelPtBr: String) {
    FRIEND_REQUEST("friend_request", "Novo convite de amizade"),
    FRIEND_ACCEPTED("friend_accepted", "Solicitação de amizade aceita"),
    GROUP_INVITE("group_invite", "Convite para grupo"),
    GROUP_MEMBER_JOINED("group_member_joined", "Novo participante no grupo"),
    FRIEND_RESULT("friend_result", "Novo resultado registrado por amigo"),
    RANKING_CHANGED("ranking_changed", "Alteração no ranking do grupo"),
    WORKOUT_CHECKIN("workout_checkin", "Novo check-in de treino no grupo"),
    WORKOUT_NUDGE("workout_nudge", "Cutucada amigável para treinar"),
    MEETUP_INVITE("meetup_invite", "Convite Chamar GymBro"),
    MEETUP_RESPONSE("meetup_response", "Confirmação em treino junto"),
    CHALLENGE_CREATED("challenge_created", "Novo desafio no grupo");

    companion object {
        fun fromRaw(raw: String?): SocialNotificationType? =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class InviteRelationshipState(val rawValue: String) {
    NONE("NONE"),
    SELF("SELF"),
    ALREADY_FRIENDS("ALREADY_FRIENDS"),
    PENDING_OUTGOING("PENDING_OUTGOING"),
    PENDING_INCOMING("PENDING_INCOMING");

    companion object {
        fun fromRaw(raw: String?): InviteRelationshipState =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class EmailInviteOutcome(val rawValue: String) {
    REQUEST_SENT("request_sent"),
    INVITE_RECORDED("invite_recorded"),
    ALREADY_CONNECTED("already_connected"),
    PENDING_EXISTS("pending_exists");

    companion object {
        fun fromRaw(raw: String?): EmailInviteOutcome =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: INVITE_RECORDED
    }
}

enum class GroupIconOption(val key: String, val labelPtBr: String) {
    AVOCADO("avocado", "Abacate"),
    FITNESS("fitness", "Treino"),
    WATER("water", "Hidratação"),
    FIRE("fire", "Foco"),
    TROPHY("trophy", "Desafio"),
    SALAD("salad", "Nutrição"),
    RUN("run", "Corrida"),
    HEART("heart", "Saúde");

    companion object {
        fun fromKey(key: String?): GroupIconOption =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: AVOCADO
    }
}

enum class WorkoutOverrideStatus(val rawValue: String, val labelPtBr: String) {
    PLANNED("planned", "Agendado"),
    REST("rest", "Descanso"),
    SKIPPED("skipped", "Pulado");

    companion object {
        fun fromRaw(raw: String?): WorkoutOverrideStatus? =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class ChallengeCountMode(val rawValue: String, val labelPtBr: String) {
    UNIQUE_DAYS("unique_days", "Dias únicos"),
    TOTAL_CHECKINS("total_checkins", "Total de check-ins");

    companion object {
        fun fromRaw(raw: String?): ChallengeCountMode =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: UNIQUE_DAYS
    }
}

enum class MeetupRsvpStatus(val rawValue: String, val labelPtBr: String) {
    PENDING("pending", "Pendente"),
    GOING("going", "Vou"),
    DECLINED("declined", "Não posso");

    companion object {
        fun fromRaw(raw: String?): MeetupRsvpStatus =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

@Serializable
data class NotificationPreferences(
    val friendRequest: Boolean = true,
    val friendAccepted: Boolean = true,
    val groupInvite: Boolean = true,
    val groupMemberJoined: Boolean = true,
    val friendResult: Boolean = true,
    val rankingChanged: Boolean = true,
    val workoutCheckin: Boolean = true,
    val workoutNudge: Boolean = true,
    val meetupInvite: Boolean = true,
    val meetupResponse: Boolean = true,
    val challengeCreated: Boolean = true,
) {
    fun isEnabled(type: SocialNotificationType): Boolean = when (type) {
        SocialNotificationType.FRIEND_REQUEST -> friendRequest
        SocialNotificationType.FRIEND_ACCEPTED -> friendAccepted
        SocialNotificationType.GROUP_INVITE -> groupInvite
        SocialNotificationType.GROUP_MEMBER_JOINED -> groupMemberJoined
        SocialNotificationType.FRIEND_RESULT -> friendResult
        SocialNotificationType.RANKING_CHANGED -> rankingChanged
        SocialNotificationType.WORKOUT_CHECKIN -> workoutCheckin
        SocialNotificationType.WORKOUT_NUDGE -> workoutNudge
        SocialNotificationType.MEETUP_INVITE -> meetupInvite
        SocialNotificationType.MEETUP_RESPONSE -> meetupResponse
        SocialNotificationType.CHALLENGE_CREATED -> challengeCreated
    }
}

@Serializable
data class PrivacyConsentSettings(
    val shareResultsEnabled: Boolean = true,
    val shareCalories: Boolean = true,
    val shareMacros: Boolean = true,
    val shareWater: Boolean = true,
    val shareBodyMetrics: Boolean = false,
    val shareActivityStatus: Boolean = true,
    val shareMeals: Boolean = true,
)

@Serializable
data class SocialProfile(
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val activityStatus: String = "",
    val inviteCode: String = "",
    val consent: PrivacyConsentSettings = PrivacyConsentSettings(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val lastActiveAtIso: String = "",
    val updatedAtIso: String = "",
)

data class InviteCodePreview(
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val activityStatus: String = "",
    val relationshipState: InviteRelationshipState,
)

data class EmailInviteResult(
    val outcome: EmailInviteOutcome,
    val maskedEmail: String,
    val inviteToken: String? = null,
)

@Serializable
data class SharedMealItem(
    val mealType: MealType,
    val entryType: LogEntryType = LogEntryType.FOOD,
    val title: String,
    val quantityLabel: String = "",
    val kcal: Int? = null,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val fiberG: Double? = null,
    val loggedAtEpochMs: Long = 0L,
)

@Serializable
data class SharedDailyResult(
    val userId: String,
    val resultDate: String,
    val kcalConsumed: Int? = null,
    val calorieGoal: Int? = null,
    val calorieGoalMet: Boolean? = null,
    val proteinConsumedG: Double? = null,
    val proteinGoalG: Int? = null,
    val proteinGoalMet: Boolean? = null,
    val carbsConsumedG: Double? = null,
    val fatConsumedG: Double? = null,
    val fiberConsumedG: Double? = null,
    val waterConsumedMl: Int? = null,
    val waterGoalMl: Int? = null,
    val waterGoalMet: Boolean? = null,
    val mealEntryCount: Int = 0,
    val weightDeltaKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val adherencePercent: Double? = null,
    val goalsMetCount: Int = 0,
    val goalsEvaluatedCount: Int = 0,
    val updatedAtEpochMs: Long = 0L,
    val meals: List<SharedMealItem> = emptyList(),
)

@Serializable
data class WorkoutSchedule(
    val userId: String,
    val plannedWeekdays: Set<Int> = setOf(1, 3, 5),
    val weeklyGoal: Int = 3,
    val reminderEnabled: Boolean = false,
    val reminderTime: String = "18:00",
    val shareScheduleWithGroups: Boolean = true,
    val updatedAtIso: String = "",
) {
    fun isWeekdayPlanned(date: LocalDate): Boolean = date.dayOfWeek.value in plannedWeekdays
}

private val sharedWorkoutDetailsJsonParser = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

fun parseSharedWorkoutDetails(rawJson: String?): SharedWorkoutDetails? {
    val clean = rawJson?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching {
        sharedWorkoutDetailsJsonParser.decodeFromString(SharedWorkoutDetails.serializer(), clean)
            .takeIf { it.exercises.isNotEmpty() }
    }.getOrNull()
}

@Serializable
data class WorkoutCheckin(
    val id: String,
    val userId: String,
    val workoutDate: String,
    val category: WorkoutCategory,
    val durationMin: Int? = null,
    val caption: String = "",
    val localPhotoPath: String? = null,
    val remotePhotoPath: String? = null,
    val photoSource: WorkoutPhotoSource = WorkoutPhotoSource.CAMERA,
    val exifTakenAtIso: String? = null,
    val isRetroactive: Boolean = false,
    val createdAtIso: String = "",
    val updatedAtIso: String = "",
    val groupIds: List<String> = emptyList(),
    val workoutDetailsJson: String? = null,
) {
    val workoutDetails: SharedWorkoutDetails?
        get() = parseSharedWorkoutDetails(workoutDetailsJson)

    val recordedDate: String
        get() = createdAtIso.takeIf { it.length >= 10 }?.substring(0, 10) ?: workoutDate

    val badges: List<WorkoutBadge>
        get() {
            val base = WorkoutCalculators.resolveWorkoutBadges(
                photoSource = photoSource,
                workoutDate = workoutDate,
                recordedDate = recordedDate,
                exifTakenAtIso = exifTakenAtIso,
            ).toMutableList()
            if (isRetroactive && WorkoutBadge.RETROACTIVE !in base) {
                base += WorkoutBadge.RETROACTIVE
            }
            return base
        }
}

@Serializable
data class GroupChallenge(
    val id: String,
    val groupId: String,
    val createdBy: String,
    val title: String,
    val targetCount: Int,
    val countMode: ChallengeCountMode = ChallengeCountMode.UNIQUE_DAYS,
    val startDate: String,
    val endDate: String,
    val status: String = "active",
    val createdAtIso: String = "",
)

@Serializable
data class SocialNotificationItem(
    val id: String,
    val type: SocialNotificationType,
    val actorId: String? = null,
    val groupId: String? = null,
    val title: String,
    val body: String,
    val isRead: Boolean,
    val createdAtEpochMs: Long,
)

data class FriendSummary(
    val friendshipId: String,
    val profile: SocialProfile,
    val latestResult: SharedDailyResult? = null,
    val activeStreakDays: Int = 0,
    val loggedDaysLast7: Int = 0,
    val recentResults: List<SharedDailyResult> = emptyList(),
    val latestWorkoutCheckin: WorkoutCheckin? = null,
    val recentWorkoutCheckins: List<WorkoutCheckin> = emptyList(),
    val workoutsLast7Days: Int = 0,
    val didCardioLast7Days: Boolean = false,
)

data class FriendDailyMealsItem(
    val profile: SocialProfile,
    val isMe: Boolean,
    val result: SharedDailyResult,
)

data class FriendshipRequestItem(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val otherUserName: String,
    val otherUserAvatarUrl: String? = null,
    val source: String,
    val isIncoming: Boolean,
    val createdAtIso: String,
)

data class UserInviteItem(
    val id: String,
    val invitedEmailMasked: String,
    val inviteToken: String,
    val status: String,
    val createdAtIso: String,
    val expiresAtIso: String,
)

data class BlockedUserItem(
    val blockedUserId: String,
    val displayName: String,
    val createdAtIso: String,
)

data class GroupSummary(
    val id: String,
    val name: String,
    val description: String,
    val iconKey: String,
    val imageUrl: String? = null,
    val inviteCode: String,
    val isPrivate: Boolean,
    val createdBy: String,
    val myRole: GroupRole,
    val memberCount: Int,
    val createdAtIso: String,
    val updatedAtIso: String,
)

data class GroupMemberItem(
    val groupId: String,
    val profile: SocialProfile,
    val role: GroupRole,
    val joinedAtIso: String,
)

data class GroupInviteItem(
    val id: String,
    val groupId: String,
    val groupName: String,
    val groupIconKey: String,
    val inviterId: String,
    val inviterName: String,
    val createdAtIso: String,
)

data class GroupWorkoutFeedItem(
    val checkin: WorkoutCheckin,
    val author: SocialProfile,
    val groupNames: List<String> = emptyList(),
)

data class ChallengeParticipantProgress(
    val member: GroupMemberItem,
    val currentCount: Int,
    val targetCount: Int,
    val percent: Double,
    val completed: Boolean,
)

data class WorkoutMeetupRsvp(
    val meetupId: String,
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val status: MeetupRsvpStatus,
    val respondedAtIso: String = "",
)

data class WorkoutMeetup(
    val id: String,
    val groupId: String,
    val creatorId: String,
    val creatorName: String,
    val title: String,
    val scheduledDate: String,
    val scheduledTime: String,
    val locationNote: String = "",
    val createdAtIso: String = "",
    val rsvps: List<WorkoutMeetupRsvp> = emptyList(),
    val myRsvpStatus: MeetupRsvpStatus? = null,
)

data class NudgeCandidate(
    val member: GroupMemberItem,
    val alreadyNudgedToday: Boolean,
)

data class MemberRankingRow(
    val rank: Int?,
    val hasRealData: Boolean,
    val member: GroupMemberItem,
    val loggedDaysCount: Int,
    val totalMealEntries: Int,
    val totalGoalsMet: Int,
    val totalGoalsEvaluated: Int,
    val averageAdherencePercent: Double?,
    val bestDayAdherencePercent: Double?,
    val bestStreakDays: Int,
    val totalWaterMl: Int,
    val latestWeightDeltaKg: Double?,
    val latestBodyFatPercent: Double?,
    val latestResult: SharedDailyResult?,
    val evolutionDeltaPercent: Double?,
    val lastUpdatedAtEpochMs: Long?,
)

data class GroupCollectiveStats(
    val activeMembersCount: Int,
    val totalMembersCount: Int,
    val totalLoggedDays: Int,
    val totalGoalsMet: Int,
    val averageAdherencePercent: Double?,
    val totalWaterMl: Int,
    val lastUpdatedAtEpochMs: Long?,
)

data class WorkoutMemberRankingRow(
    val rank: Int?,
    val member: GroupMemberItem,
    val trainedDays: Int,
    val totalCheckins: Int,
    val longestStreak: Int,
    val scheduleAdherencePercent: Double?,
    val hasRealData: Boolean,
)
