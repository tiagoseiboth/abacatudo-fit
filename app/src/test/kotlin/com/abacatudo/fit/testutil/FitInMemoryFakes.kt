package com.abacatudo.fit.testutil

import com.abacatudo.fit.core.network.NetworkStatusProvider
import com.abacatudo.fit.data.local.BackupRestoreDao
import com.abacatudo.fit.data.local.BodyDao
import com.abacatudo.fit.data.local.BodyMeasurementEntity
import com.abacatudo.fit.data.local.CachedAbacatudoGroupEntity
import com.abacatudo.fit.data.local.ExerciseDao
import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.ExerciseMediaEntity
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.PendingCheckinUploadEntity
import com.abacatudo.fit.data.local.PersistedRestTimerState
import com.abacatudo.fit.data.local.ProgressPhotoEntity
import com.abacatudo.fit.data.local.SessionDao
import com.abacatudo.fit.data.local.SessionExerciseEntity
import com.abacatudo.fit.data.local.SessionSetEntity
import com.abacatudo.fit.data.local.SocialSyncDao
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.SupabaseRuntimeConfig
import com.abacatudo.fit.data.local.TemplateDao
import com.abacatudo.fit.data.local.TemplateExerciseEntity
import com.abacatudo.fit.data.local.WorkoutSessionEntity
import com.abacatudo.fit.data.local.WorkoutTemplateEntity
import com.abacatudo.fit.data.remote.CheckinUploadOutcome
import com.abacatudo.fit.data.remote.CloudBackupMetadataRemote
import com.abacatudo.fit.data.remote.FitAuthOutcome
import com.abacatudo.fit.data.remote.FitBackendClient
import com.abacatudo.fit.data.remote.RemoteErrorKind
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.domain.model.AbacatudoGroup
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.ThemeMode
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakePreferencesStore(
    initialPrefs: FitPreferences = FitPreferences(),
    initialSession: StoredSupabaseSession? = null,
) : FitPreferencesStore {
    val prefsState = MutableStateFlow(initialPrefs)
    val sessionState = MutableStateFlow(initialSession)
    val timerState = MutableStateFlow(PersistedRestTimerState())

    override val preferencesFlow: Flow<FitPreferences> = prefsState
    override val sessionFlow: Flow<StoredSupabaseSession?> = sessionState
    override val timerFlow: Flow<PersistedRestTimerState> = timerState

    override suspend fun getPreferences(): FitPreferences = prefsState.value
    override suspend fun getSession(): StoredSupabaseSession? = sessionState.value
    override suspend fun getRuntimeConfig() = SupabaseRuntimeConfig("https://example.supabase.co", "sb_pub_test")

    override suspend fun setThemeMode(mode: ThemeMode) { prefsState.value = prefsState.value.copy(themeMode = mode) }
    override suspend fun setDefaultRestSec(seconds: Int) {
        prefsState.value = prefsState.value.copy(defaultRestSec = seconds)
        bumpLocalDataRevision()
    }
    override suspend fun setAutoStartRestTimer(enabled: Boolean) { prefsState.value = prefsState.value.copy(autoStartRestTimer = enabled) }
    override suspend fun setRestSoundEnabled(enabled: Boolean) { prefsState.value = prefsState.value.copy(restSoundEnabled = enabled) }
    override suspend fun setRestVibrationEnabled(enabled: Boolean) { prefsState.value = prefsState.value.copy(restVibrationEnabled = enabled) }
    override suspend fun setShowRpeColumnDefault(show: Boolean) { prefsState.value = prefsState.value.copy(showRpeColumnDefault = show) }
    override suspend fun setIncludeVideosInCloudBackup(include: Boolean) {
        prefsState.value = prefsState.value.copy(includeVideosInCloudBackup = include)
        bumpLocalDataRevision()
    }
    override suspend fun setAutoBackupWifiEnabled(enabled: Boolean) {
        prefsState.value = prefsState.value.copy(autoBackupWifiEnabled = true)
    }
    override suspend fun setKeepScreenOnDuringWorkout(enabled: Boolean) {
        prefsState.value = prefsState.value.copy(keepScreenOnDuringWorkout = enabled)
        bumpLocalDataRevision()
    }
    override suspend fun setQuickWeightStepKg(stepKg: Double) {
        prefsState.value = prefsState.value.copy(quickWeightStepKg = stepKg.coerceIn(0.5, 10.0))
        bumpLocalDataRevision()
    }
    override suspend fun setLocalZipBackupEnabled(enabled: Boolean) {
        prefsState.value = prefsState.value.copy(localZipBackupEnabled = enabled)
    }
    override suspend fun setWeeklyWorkoutGoal(daysPerWeek: Int) {
        prefsState.value = prefsState.value.copy(weeklyWorkoutGoal = daysPerWeek.coerceIn(1, 7))
        bumpLocalDataRevision()
    }
    override suspend fun setBackupWorkoutsEnabled(enabled: Boolean) {
        prefsState.value = prefsState.value.copy(backupWorkoutsEnabled = enabled)
        bumpLocalDataRevision()
    }
    override suspend fun setBackupCheckinsEnabled(enabled: Boolean) {
        prefsState.value = prefsState.value.copy(backupCheckinsEnabled = enabled)
        bumpLocalDataRevision()
    }
    override suspend fun setBackupBodyEvolutionEnabled(enabled: Boolean) {
        prefsState.value = prefsState.value.copy(backupBodyEvolutionEnabled = enabled)
        bumpLocalDataRevision()
    }
    override suspend fun setSessionNeedsReauth(needsReauth: Boolean) {
        prefsState.value = prefsState.value.copy(sessionNeedsReauth = needsReauth)
    }
    override suspend fun resetCloudBackupTracking(resetRevision: Boolean) {
        prefsState.value = prefsState.value.copy(
            lastBackedUpRevision = -1L,
            lastBackedUpManifestSha256 = null,
            lastBackedUpAtIso = null,
            lastBackedUpTotalBytes = 0L,
            lastBackedUpUserId = null,
            localDataRevision = if (resetRevision) 0L else prefsState.value.localDataRevision,
        )
    }

    override suspend fun bumpLocalDataRevision(): Long {
        val next = prefsState.value.localDataRevision + 1L
        prefsState.value = prefsState.value.copy(localDataRevision = next)
        return next
    }

    override suspend fun markCloudBackupCompleted(
        revision: Long,
        manifestSha256: String,
        updatedAtIso: String,
        totalBytes: Long,
        userId: String,
    ) {
        prefsState.value = prefsState.value.copy(
            lastBackedUpRevision = revision,
            lastBackedUpManifestSha256 = manifestSha256,
            lastBackedUpAtIso = updatedAtIso,
            lastBackedUpTotalBytes = totalBytes,
            lastBackedUpUserId = userId,
        )
    }

    override suspend fun restoreBackupPreferences(
        defaultRestSec: Int,
        autoStartRestTimer: Boolean,
        restSoundEnabled: Boolean,
        restVibrationEnabled: Boolean,
        showRpeColumnDefault: Boolean,
        includeVideosInCloudBackup: Boolean,
        themeMode: ThemeMode,
        autoBackupWifiEnabled: Boolean,
        backupWorkoutsEnabled: Boolean,
        backupCheckinsEnabled: Boolean,
        backupBodyEvolutionEnabled: Boolean,
        weeklyWorkoutGoal: Int,
        keepScreenOnDuringWorkout: Boolean,
        quickWeightStepKg: Double,
    ) {
        prefsState.value = prefsState.value.copy(
            defaultRestSec = defaultRestSec,
            autoStartRestTimer = autoStartRestTimer,
            restSoundEnabled = restSoundEnabled,
            restVibrationEnabled = restVibrationEnabled,
            showRpeColumnDefault = showRpeColumnDefault,
            includeVideosInCloudBackup = includeVideosInCloudBackup,
            themeMode = themeMode,
            autoBackupWifiEnabled = true,
            backupWorkoutsEnabled = backupWorkoutsEnabled,
            backupCheckinsEnabled = backupCheckinsEnabled,
            backupBodyEvolutionEnabled = backupBodyEvolutionEnabled,
            weeklyWorkoutGoal = weeklyWorkoutGoal.coerceIn(1, 7),
            keepScreenOnDuringWorkout = keepScreenOnDuringWorkout,
            quickWeightStepKg = quickWeightStepKg.coerceIn(0.5, 10.0),
        )
        bumpLocalDataRevision()
    }

    override suspend fun saveSession(session: StoredSupabaseSession) {
        sessionState.value = session
        prefsState.value = prefsState.value.copy(sessionNeedsReauth = false)
    }
    override suspend fun clearSession() {
        sessionState.value = null
        prefsState.value = prefsState.value.copy(sessionNeedsReauth = false)
    }
    override suspend fun saveTimerState(endEpochMs: Long, totalSec: Int, exerciseName: String) {
        timerState.value = PersistedRestTimerState(endEpochMs, totalSec, exerciseName)
    }
    override suspend fun clearTimerState() { timerState.value = PersistedRestTimerState() }
}

class FakeNetworkStatus(
    var online: Boolean = true,
    var wifi: Boolean = true,
) : NetworkStatusProvider {
    override fun isOnline(): Boolean = online
    override fun isOnValidatedWifi(): Boolean = online && wifi
    override fun observeIsOnline(): Flow<Boolean> = flowOf(online)
}

class FakeExerciseDao : ExerciseDao {
    val exercises = MutableStateFlow<List<ExerciseEntity>>(emptyList())
    val media = MutableStateFlow<List<ExerciseMediaEntity>>(emptyList())

    override fun observeAll() = exercises
    override suspend fun getAllOnce() = exercises.value
    override suspend fun getAllIdsOnce() = exercises.value.map { it.id }
    override suspend fun getById(id: String) = exercises.value.firstOrNull { it.id == id }
    override suspend fun insertIgnore(items: List<ExerciseEntity>) {
        val existing = exercises.value.associateBy { it.id }.toMutableMap()
        items.forEach { if (it.id !in existing) existing[it.id] = it }
        exercises.value = existing.values.toList()
    }
    override suspend fun upsert(item: ExerciseEntity) {
        exercises.value = exercises.value.filterNot { it.id == item.id } + item
    }
    override suspend fun setArchived(id: String, archived: Int, updatedAt: Long) {
        exercises.value = exercises.value.map { if (it.id == id) it.copy(isArchived = archived, updatedAtEpochMs = updatedAt) else it }
    }
    override suspend fun setFavorite(id: String, isFavorite: Int, updatedAt: Long) {
        exercises.value = exercises.value.map { if (it.id == id) it.copy(isFavorite = isFavorite, updatedAtEpochMs = updatedAt) else it }
    }
    override suspend fun countTemplateRefs(exerciseId: String) = 0
    override suspend fun countSessionRefs(exerciseId: String) = 0
    override suspend fun deleteById(id: String) {
        exercises.value = exercises.value.filterNot { it.id == id }
    }
    override fun observeAllMedia() = media
    override suspend fun getAllMediaOnce() = media.value
    override suspend fun upsertMedia(item: ExerciseMediaEntity) {
        media.value = media.value.filterNot { it.id == item.id } + item
    }
    override suspend fun deleteMediaById(mediaId: String) {
        media.value = media.value.filterNot { it.id == mediaId }
    }
}

class FakeTemplateDao : TemplateDao {
    val templates = MutableStateFlow<List<WorkoutTemplateEntity>>(emptyList())
    val items = MutableStateFlow<List<TemplateExerciseEntity>>(emptyList())

    override fun observeTemplates() = templates
    override fun observeAllTemplateExercises() = items
    override suspend fun getTemplatesOnce() = templates.value
    override suspend fun getTemplateExercisesOnce() = items.value
    override suspend fun upsertTemplate(template: WorkoutTemplateEntity) {
        templates.value = templates.value.filterNot { it.id == template.id } + template
    }
    override suspend fun upsertTemplateExercises(items: List<TemplateExerciseEntity>) {
        val map = this.items.value.associateBy { it.id }.toMutableMap()
        items.forEach { map[it.id] = it }
        this.items.value = map.values.toList()
    }
    override suspend fun deleteExercisesForTemplate(templateId: String) {
        items.value = items.value.filterNot { it.templateId == templateId }
    }
    override suspend fun deleteTemplate(templateId: String) {
        templates.value = templates.value.filterNot { it.id == templateId }
        deleteExercisesForTemplate(templateId)
    }
}

class FakeSessionDao : SessionDao {
    val sessions = MutableStateFlow<List<WorkoutSessionEntity>>(emptyList())
    val exercises = MutableStateFlow<List<SessionExerciseEntity>>(emptyList())
    val sets = MutableStateFlow<List<SessionSetEntity>>(emptyList())

    override fun observeSessions() = sessions
    override fun observeAllSessionExercises() = exercises
    override fun observeAllSessionSets() = sets
    override suspend fun getSessionsOnce() = sessions.value
    override suspend fun getSessionExercisesOnce() = exercises.value
    override suspend fun getSessionSetsOnce() = sets.value
    override suspend fun getSessionById(sessionId: String) = sessions.value.firstOrNull { it.id == sessionId }
    override suspend fun getActiveSessionOnce() = sessions.value.firstOrNull { it.finishedAtEpochMs == null }
    override suspend fun upsertSession(session: WorkoutSessionEntity) {
        sessions.value = sessions.value.filterNot { it.id == session.id } + session
    }
    override suspend fun upsertSessionExercise(item: SessionExerciseEntity) {
        exercises.value = exercises.value.filterNot { it.id == item.id } + item
    }
    override suspend fun upsertSessionExercises(items: List<SessionExerciseEntity>) {
        val m = exercises.value.associateBy { it.id }.toMutableMap()
        items.forEach { m[it.id] = it }
        exercises.value = m.values.toList()
    }
    override suspend fun upsertSessionSet(item: SessionSetEntity) {
        sets.value = sets.value.filterNot { it.id == item.id } + item
    }
    override suspend fun upsertSessionSets(items: List<SessionSetEntity>) {
        val m = sets.value.associateBy { it.id }.toMutableMap()
        items.forEach { m[it.id] = it }
        sets.value = m.values.toList()
    }
    override suspend fun deleteSetById(setId: String) {
        sets.value = sets.value.filterNot { it.id == setId }
    }
    override suspend fun deleteSessionExerciseById(sessionExerciseId: String) {
        exercises.value = exercises.value.filterNot { it.id == sessionExerciseId }
        sets.value = sets.value.filterNot { it.sessionExerciseId == sessionExerciseId }
    }
    override suspend fun deleteSessionById(sessionId: String) {
        val exIds = exercises.value.filter { it.sessionId == sessionId }.map { it.id }.toSet()
        sets.value = sets.value.filterNot { it.sessionExerciseId in exIds }
        exercises.value = exercises.value.filterNot { it.sessionId == sessionId }
        sessions.value = sessions.value.filterNot { it.id == sessionId }
    }
}

class FakeBodyDao : BodyDao {
    val measurements = MutableStateFlow<List<BodyMeasurementEntity>>(emptyList())
    val photos = MutableStateFlow<List<ProgressPhotoEntity>>(emptyList())

    override fun observeMeasurements() = measurements
    override fun observeProgressPhotos() = photos
    override suspend fun getMeasurementsOnce() = measurements.value
    override suspend fun getProgressPhotosOnce() = photos.value
    override suspend fun upsertMeasurement(item: BodyMeasurementEntity) {
        measurements.value = measurements.value.filterNot { it.id == item.id } + item
    }
    override suspend fun deleteMeasurement(id: String) {
        measurements.value = measurements.value.filterNot { it.id == id }
    }
    override suspend fun upsertProgressPhoto(item: ProgressPhotoEntity) {
        photos.value = photos.value.filterNot { it.id == item.id } + item
    }
    override suspend fun deleteProgressPhoto(id: String) {
        photos.value = photos.value.filterNot { it.id == id }
    }
}

class FakeSocialSyncDao : SocialSyncDao {
    val groups = MutableStateFlow<List<CachedAbacatudoGroupEntity>>(emptyList())
    val pending = MutableStateFlow<List<PendingCheckinUploadEntity>>(emptyList())

    override fun observeGroupsForUser(userId: String) = groups.map { l -> l.filter { it.userId == userId } }
    override fun observePendingCheckins() = pending
    override suspend fun getPendingCheckinsOnce() = pending.value
    override suspend fun upsertGroups(groups: List<CachedAbacatudoGroupEntity>) {
        val m = this.groups.value.associateBy { it.groupId }.toMutableMap()
        groups.forEach { m[it.groupId] = it }
        this.groups.value = m.values.toList()
    }
    override suspend fun deleteGroupsForUser(userId: String) {
        groups.value = groups.value.filterNot { it.userId == userId }
    }
    override suspend fun clearAllGroups() { groups.value = emptyList() }
    override suspend fun upsertPendingCheckin(item: PendingCheckinUploadEntity) {
        pending.value = pending.value.filterNot { it.checkinId == item.checkinId } + item
    }
    override suspend fun deletePendingCheckin(checkinId: String) {
        pending.value = pending.value.filterNot { it.checkinId == checkinId }
    }
}

class FakeBackupRestoreDao(
    private val exerciseDao: FakeExerciseDao,
    private val templateDao: FakeTemplateDao,
    private val sessionDao: FakeSessionDao,
    private val bodyDao: FakeBodyDao,
    private val socialSyncDao: FakeSocialSyncDao,
) : BackupRestoreDao {
    override suspend fun clearPendingCheckins() { socialSyncDao.pending.value = emptyList() }
    override suspend fun clearProgressPhotos() { bodyDao.photos.value = emptyList() }
    override suspend fun clearBodyMeasurements() { bodyDao.measurements.value = emptyList() }
    override suspend fun clearSessionSets() { sessionDao.sets.value = emptyList() }
    override suspend fun clearSessionExercises() { sessionDao.exercises.value = emptyList() }
    override suspend fun clearWorkoutSessions() { sessionDao.sessions.value = emptyList() }
    override suspend fun clearTemplateExercises() { templateDao.items.value = emptyList() }
    override suspend fun clearWorkoutTemplates() { templateDao.templates.value = emptyList() }
    override suspend fun clearExerciseMedia() { exerciseDao.media.value = emptyList() }
    override suspend fun clearExercises() { exerciseDao.exercises.value = emptyList() }
    override suspend fun insertExercises(items: List<ExerciseEntity>) { exerciseDao.exercises.value = items }
    override suspend fun insertExerciseMedia(items: List<ExerciseMediaEntity>) { exerciseDao.media.value = items }
    override suspend fun insertTemplates(items: List<WorkoutTemplateEntity>) { templateDao.templates.value = items }
    override suspend fun insertTemplateExercises(items: List<TemplateExerciseEntity>) { templateDao.items.value = items }
    override suspend fun insertSessions(items: List<WorkoutSessionEntity>) { sessionDao.sessions.value = items }
    override suspend fun insertSessionExercises(items: List<SessionExerciseEntity>) { sessionDao.exercises.value = items }
    override suspend fun insertSessionSets(items: List<SessionSetEntity>) { sessionDao.sets.value = items }
    override suspend fun insertBodyMeasurements(items: List<BodyMeasurementEntity>) { bodyDao.measurements.value = items }
    override suspend fun insertProgressPhotos(items: List<ProgressPhotoEntity>) { bodyDao.photos.value = items }
    override suspend fun insertPendingCheckins(items: List<PendingCheckinUploadEntity>) { socialSyncDao.pending.value = items }
}

class FakeFitBackendClient : FitBackendClient {
    val backupBucket = linkedMapOf<String, ByteArray>()
    val checkinBucket = linkedMapOf<String, ByteArray>()
    val uploadedBackupPaths = mutableListOf<String>()
    var metadata: CloudBackupMetadataRemote? = null
    var signUpRequiresEmailConfirmation: Boolean = false

    override suspend fun signUp(email: String, password: String, displayName: String) =
        RemoteResult.Success(
            FitAuthOutcome(
                session = if (signUpRequiresEmailConfirmation) {
                    StoredSupabaseSession("", "", 0L, "usr-1", email, displayName)
                } else {
                    StoredSupabaseSession("jwt", "ref", 9999999999L, "usr-1", email, displayName)
                },
                requiresEmailConfirmation = signUpRequiresEmailConfirmation,
            ),
        )

    override suspend fun signIn(email: String, password: String) =
        RemoteResult.Success(StoredSupabaseSession("jwt", "ref", 9999999999L, "usr-1", email))

    override suspend fun sendPasswordRecovery(email: String) = RemoteResult.Success(Unit)
    override suspend fun resendSignupConfirmation(email: String) = RemoteResult.Success(Unit)
    override suspend fun signOut() = RemoteResult.Success(Unit)
    override suspend fun fetchMyGroups() = RemoteResult.Success(listOf(AbacatudoGroup("g1", "Gym", "fitness", 3)))
    override suspend fun uploadCheckinPhoto(storagePath: String, jpegBytes: ByteArray): RemoteResult<String> {
        checkinBucket[storagePath] = jpegBytes
        return RemoteResult.Success(storagePath)
    }
    override suspend fun downloadCheckinPhoto(storagePath: String): RemoteResult<ByteArray> =
        checkinBucket[storagePath]?.let { RemoteResult.Success(it) }
            ?: RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "Not found")

    override suspend fun createWorkoutCheckin(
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
        workoutDetails: SharedWorkoutDetails?,
    ) = RemoteResult.Success(CheckinUploadOutcome(id, false))

    override suspend fun fetchBackupMetadata(): RemoteResult<CloudBackupMetadataRemote?> =
        RemoteResult.Success(metadata)

    override suspend fun upsertBackupMetadata(
        schemaVersion: Int,
        sessionsCount: Int,
        mediaCount: Int,
        totalBytes: Long,
        manifestSha256: String,
    ): RemoteResult<CloudBackupMetadataRemote> {
        val m = CloudBackupMetadataRemote("usr-1", schemaVersion, sessionsCount, mediaCount, totalBytes, manifestSha256, "2026-12-10T12:00:00Z")
        metadata = m
        return RemoteResult.Success(m)
    }

    override suspend fun uploadBackupObject(storagePath: String, bytes: ByteArray, contentType: String): RemoteResult<Unit> {
        backupBucket[storagePath] = bytes
        uploadedBackupPaths += storagePath
        return RemoteResult.Success(Unit)
    }

    override suspend fun downloadBackupObject(storagePath: String): RemoteResult<ByteArray> =
        backupBucket[storagePath]?.let { RemoteResult.Success(it) }
            ?: RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "Não encontrado")
}
