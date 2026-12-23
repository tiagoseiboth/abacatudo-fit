package com.abacatudo.fit.data.repository

import com.abacatudo.fit.core.network.NetworkStatusProvider
import com.abacatudo.fit.data.local.BodyDao
import com.abacatudo.fit.data.local.BodyMeasurementEntity
import com.abacatudo.fit.data.local.CachedAbacatudoGroupEntity
import com.abacatudo.fit.data.local.ExerciseDao
import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.ExerciseMediaEntity
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.local.PendingCheckinUploadEntity
import com.abacatudo.fit.data.local.ProgressPhotoEntity
import com.abacatudo.fit.data.local.SessionDao
import com.abacatudo.fit.data.local.SessionExerciseEntity
import com.abacatudo.fit.data.local.SessionSetEntity
import com.abacatudo.fit.data.local.SocialSyncDao
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.TemplateDao
import com.abacatudo.fit.data.local.TemplateExerciseEntity
import com.abacatudo.fit.data.local.WorkoutSessionEntity
import com.abacatudo.fit.data.local.WorkoutTemplateEntity
import com.abacatudo.fit.data.remote.FitBackendClient
import com.abacatudo.fit.data.remote.RemoteResult
import com.abacatudo.fit.domain.model.AbacatudoGroup
import com.abacatudo.fit.domain.model.BodyMeasurement
import com.abacatudo.fit.domain.model.BodyPoseTag
import com.abacatudo.fit.domain.model.CheckinSyncStatus
import com.abacatudo.fit.domain.model.EffortType
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.ExerciseMedia
import com.abacatudo.fit.domain.model.ExerciseMediaType
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.PendingCheckinUpload
import com.abacatudo.fit.domain.model.ProgressPhoto
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.ViewPairType
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.domain.model.WorkoutTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ExerciseRepository(
    private val exerciseDao: ExerciseDao,
    private val mediaStore: LocalMediaStore,
    private val preferencesStore: FitPreferencesStore,
) {
    val exercisesFlow: Flow<List<Exercise>> = exerciseDao.observeAll().map { list ->
        list.filter { it.isArchived == 0 }.map { it.toDomain() }
    }

    val mediaFlow: Flow<List<ExerciseMedia>> = exerciseDao.observeAllMedia().map { list ->
        list.map {
            ExerciseMedia(
                id = it.id,
                exerciseId = it.exerciseId,
                mediaType = ExerciseMediaType.fromRaw(it.mediaType),
                relativePath = it.relativePath,
                fileSizeBytes = it.fileSizeBytes,
                createdAtEpochMs = it.createdAtEpochMs,
            )
        }
    }

    suspend fun getAllActiveOnce(): List<Exercise> =
        exerciseDao.getAllOnce().filter { it.isArchived == 0 }.map { it.toDomain() }

    suspend fun saveExercise(exercise: Exercise) {
        exerciseDao.upsert(exercise.toEntity(System.currentTimeMillis()))
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun updateNotesAndVideo(exerciseId: String, notes: String, externalVideoUrl: String?, restSec: Int) {
        val current = exerciseDao.getById(exerciseId) ?: return
        exerciseDao.upsert(
            current.copy(
                notes = notes.trim(),
                externalVideoUrl = externalVideoUrl?.trim()?.takeIf { it.isNotEmpty() },
                defaultRestSec = restSec.coerceIn(10, 600),
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun setExerciseFavorite(exerciseId: String, isFavorite: Boolean) {
        exerciseDao.setFavorite(exerciseId, if (isFavorite) 1 else 0, System.currentTimeMillis())
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun deleteOrArchiveExercise(exerciseId: String) {
        val templateRefs = exerciseDao.countTemplateRefs(exerciseId)
        val sessionRefs = exerciseDao.countSessionRefs(exerciseId)
        if (templateRefs > 0 || sessionRefs > 0) {
            exerciseDao.setArchived(exerciseId, 1, System.currentTimeMillis())
        } else {
            exerciseDao.deleteById(exerciseId)
        }
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun addMedia(exerciseId: String, mediaType: ExerciseMediaType, relativePath: String, fileSizeBytes: Long) {
        exerciseDao.upsertMedia(
            ExerciseMediaEntity(
                id = "em_${UUID.randomUUID()}",
                exerciseId = exerciseId,
                mediaType = mediaType.rawValue,
                relativePath = relativePath,
                fileSizeBytes = fileSizeBytes,
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun removeMedia(media: ExerciseMedia) {
        exerciseDao.deleteMediaById(media.id)
        mediaStore.deleteRelativeFile(media.relativePath)
        preferencesStore.bumpLocalDataRevision()
    }
}

class WorkoutRepository(
    private val templateDao: TemplateDao,
    private val sessionDao: SessionDao,
    private val exerciseDao: ExerciseDao,
    private val preferencesStore: FitPreferencesStore,
) {
    val templatesFlow: Flow<List<WorkoutTemplate>> = combine(
        templateDao.observeTemplates(),
        templateDao.observeAllTemplateExercises(),
    ) { templates, items ->
        val grouped = items.groupBy { it.templateId }
        templates.map { t ->
            t.toDomain(grouped[t.id].orEmpty().sortedBy { it.orderIndex }.map { it.toDomain() })
        }
    }

    val sessionsFlow: Flow<List<WorkoutSession>> = combine(
        sessionDao.observeSessions(),
        sessionDao.observeAllSessionExercises(),
        sessionDao.observeAllSessionSets(),
    ) { sessions, exercises, sets ->
        val setsByEx = sets.groupBy { it.sessionExerciseId }
        val exBySession = exercises.groupBy { it.sessionId }
        sessions.map { s ->
            val sExercises = exBySession[s.id].orEmpty().sortedBy { it.orderIndex }.map { ex ->
                ex.toDomain(setsByEx[ex.id].orEmpty().sortedBy { it.orderIndex }.map { it.toDomain() })
            }
            s.toDomain(sExercises)
        }
    }

    suspend fun saveTemplate(template: WorkoutTemplate) {
        val now = System.currentTimeMillis()
        val entity = WorkoutTemplateEntity(
            id = template.id,
            name = template.name.trim(),
            description = template.description.trim(),
            defaultCategory = template.defaultCategory.rawValue,
            sortOrder = template.sortOrder,
            updatedAtEpochMs = now,
        )
        val items = template.exercises.mapIndexed { idx, it ->
            TemplateExerciseEntity(
                id = it.id,
                templateId = template.id,
                exerciseId = it.exerciseId,
                orderIndex = idx,
                supersetGroupId = it.supersetGroupId,
                targetSetsCount = it.targetSetsCount.coerceIn(1, 20),
                targetRepsLabel = it.targetRepsLabel.trim().ifBlank { "8-12" },
                targetDurationSec = it.targetDurationSec,
                restSec = it.restSec.coerceIn(10, 600),
                notes = it.notes.trim(),
            )
        }
        templateDao.saveTemplateWithExercises(entity, items)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun deleteTemplate(templateId: String) {
        templateDao.deleteTemplate(templateId)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun duplicateTemplate(template: WorkoutTemplate, nextSortOrder: Int) {
        val newId = "tpl_${UUID.randomUUID()}"
        val copy = template.copy(
            id = newId,
            name = "${template.name} (cópia)".take(80),
            sortOrder = nextSortOrder,
            updatedAtEpochMs = System.currentTimeMillis(),
            exercises = template.exercises.sortedBy { it.orderIndex }.mapIndexed { idx, item ->
                item.copy(
                    id = "${newId}_item_$idx",
                    templateId = newId,
                    orderIndex = idx,
                )
            },
        )
        saveTemplate(copy)
    }

    suspend fun updateTemplateFromSession(session: WorkoutSession) {
        val tplId = session.templateId ?: return
        val existingTemplates = templateDao.getTemplatesOnce()
        val tpl = existingTemplates.firstOrNull { it.id == tplId } ?: return
        val updatedItems = session.exercises
            .sortedBy { it.orderIndex }
            .mapIndexedNotNull { idx, se ->
                val exId = se.exerciseId ?: return@mapIndexedNotNull null
                val workingCount = se.sets.count { it.setType != SetType.WARMUP }.coerceIn(1, 20)
                TemplateExerciseItem(
                    id = "${tplId}_item_${idx}_${UUID.randomUUID().toString().take(6)}",
                    templateId = tplId,
                    exerciseId = exId,
                    orderIndex = idx,
                    supersetGroupId = se.supersetGroupId,
                    targetSetsCount = workingCount,
                    targetRepsLabel = "8-12",
                    targetDurationSec = null,
                    restSec = se.restSec,
                    notes = se.notes,
                )
            }
        saveTemplate(tpl.toDomain(updatedItems))
    }

    suspend fun startSessionFromTemplate(template: WorkoutTemplate): WorkoutSession {
        val existing = sessionDao.getActiveSessionOnce()
        if (existing != null) {
            return buildSessionById(existing.id) ?: createSessionInternal(template)
        }
        return createSessionInternal(template)
    }

    suspend fun startFreeSession(
        title: String = "Treino livre",
        category: WorkoutCategory = WorkoutCategory.STRENGTH,
    ): WorkoutSession {
        val existing = sessionDao.getActiveSessionOnce()
        if (existing != null) {
            return buildSessionById(existing.id)!!
        }
        val now = System.currentTimeMillis()
        val sessionId = "ses_${UUID.randomUUID()}"
        val entity = WorkoutSessionEntity(
            id = sessionId,
            templateId = null,
            title = title,
            category = category.rawValue,
            startedAtEpochMs = now,
            finishedAtEpochMs = null,
            durationSec = 0,
            notes = "",
            linkedCheckinId = null,
            checkinLocalPhotoPath = null,
            updatedAtEpochMs = now,
        )
        sessionDao.upsertSession(entity)
        preferencesStore.bumpLocalDataRevision()
        return entity.toDomain(emptyList())
    }

    private suspend fun createSessionInternal(template: WorkoutTemplate): WorkoutSession {
        val now = System.currentTimeMillis()
        val sessionId = "ses_${UUID.randomUUID()}"
        val allExercises = exerciseDao.getAllOnce().associateBy { it.id }

        val sessionEntity = WorkoutSessionEntity(
            id = sessionId,
            templateId = template.id,
            title = template.name,
            category = template.defaultCategory.rawValue,
            startedAtEpochMs = now,
            finishedAtEpochMs = null,
            durationSec = 0,
            notes = "",
            linkedCheckinId = null,
            checkinLocalPhotoPath = null,
            updatedAtEpochMs = now,
        )

        val exEntities = mutableListOf<SessionExerciseEntity>()
        val setEntities = mutableListOf<SessionSetEntity>()

        template.exercises.sortedBy { it.orderIndex }.forEachIndexed { idx, item ->
            val catalog = allExercises[item.exerciseId]
            val seId = "se_${UUID.randomUUID()}"
            exEntities += SessionExerciseEntity(
                id = seId,
                sessionId = sessionId,
                exerciseId = item.exerciseId,
                exerciseNameSnapshot = catalog?.name ?: "Exercício",
                trackingTypeSnapshot = catalog?.trackingType ?: TrackingType.WEIGHT_REPS.rawValue,
                muscleGroupSnapshot = catalog?.primaryMuscle ?: MuscleGroup.CHEST.rawValue,
                orderIndex = idx,
                supersetGroupId = item.supersetGroupId,
                restSec = item.restSec,
                notes = item.notes,
            )
            repeat(item.targetSetsCount.coerceIn(1, 20)) { sIdx ->
                setEntities += SessionSetEntity(
                    id = "set_${UUID.randomUUID()}",
                    sessionExerciseId = seId,
                    orderIndex = sIdx,
                    setType = SetType.WORKING.rawValue,
                    weightKg = null,
                    reps = null,
                    durationSec = item.targetDurationSec,
                    distanceKm = null,
                    effortType = null,
                    effortValue = null,
                    isCompleted = 0,
                    completedAtEpochMs = null,
                )
            }
        }
        sessionDao.saveFullSession(sessionEntity, exEntities, setEntities)
        preferencesStore.bumpLocalDataRevision()
        return buildSessionById(sessionId)!!
    }

    suspend fun addExerciseToSession(sessionId: String, exercise: Exercise, nextOrderIndex: Int, supersetGroupId: String? = null) {
        val seId = "se_${UUID.randomUUID()}"
        val se = SessionExerciseEntity(
            id = seId,
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseNameSnapshot = exercise.name,
            trackingTypeSnapshot = exercise.trackingType.rawValue,
            muscleGroupSnapshot = exercise.primaryMuscle.rawValue,
            orderIndex = nextOrderIndex,
            supersetGroupId = supersetGroupId,
            restSec = exercise.defaultRestSec,
            notes = "",
        )
        val defaultSet = SessionSetEntity(
            id = "set_${UUID.randomUUID()}",
            sessionExerciseId = seId,
            orderIndex = 0,
            setType = SetType.WORKING.rawValue,
            weightKg = null,
            reps = null,
            durationSec = null,
            distanceKm = null,
            effortType = null,
            effortValue = null,
            isCompleted = 0,
            completedAtEpochMs = null,
        )
        sessionDao.upsertSessionExercise(se)
        sessionDao.upsertSessionSet(defaultSet)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun updateSessionExercise(ex: SessionExercise) {
        sessionDao.upsertSessionExercise(
            SessionExerciseEntity(
                id = ex.id,
                sessionId = ex.sessionId,
                exerciseId = ex.exerciseId,
                exerciseNameSnapshot = ex.exerciseNameSnapshot,
                trackingTypeSnapshot = ex.trackingTypeSnapshot.rawValue,
                muscleGroupSnapshot = ex.muscleGroupSnapshot.rawValue,
                orderIndex = ex.orderIndex,
                supersetGroupId = ex.supersetGroupId,
                restSec = ex.restSec,
                notes = ex.notes,
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun removeSessionExercise(sessionExerciseId: String) {
        sessionDao.deleteSessionExerciseById(sessionExerciseId)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun saveSet(set: SessionSet) {
        sessionDao.upsertSessionSet(
            SessionSetEntity(
                id = set.id,
                sessionExerciseId = set.sessionExerciseId,
                orderIndex = set.orderIndex,
                setType = set.setType.rawValue,
                weightKg = set.weightKg,
                reps = set.reps,
                durationSec = set.durationSec,
                distanceKm = set.distanceKm,
                effortType = set.effortType?.rawValue,
                effortValue = set.effortValue,
                isCompleted = if (set.isCompleted) 1 else 0,
                completedAtEpochMs = set.completedAtEpochMs,
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun addSet(sessionExerciseId: String, nextOrderIndex: Int, copyFrom: SessionSet? = null): SessionSet {
        val created = SessionSet(
            id = "set_${UUID.randomUUID()}",
            sessionExerciseId = sessionExerciseId,
            orderIndex = nextOrderIndex,
            setType = copyFrom?.setType ?: SetType.WORKING,
            weightKg = copyFrom?.weightKg,
            reps = copyFrom?.reps,
            durationSec = copyFrom?.durationSec,
            distanceKm = copyFrom?.distanceKm,
            effortType = copyFrom?.effortType,
            effortValue = copyFrom?.effortValue,
            isCompleted = false,
            completedAtEpochMs = null,
        )
        saveSet(created)
        return created
    }

    suspend fun deleteSet(setId: String) {
        sessionDao.deleteSetById(setId)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun updateSessionMeta(sessionId: String, title: String, notes: String, category: WorkoutCategory) {
        val current = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.upsertSession(
            current.copy(
                title = title.trim().ifBlank { current.title },
                notes = notes,
                category = category.rawValue,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun finishSession(sessionId: String, updateBaseTemplate: Boolean = false): WorkoutSession? {
        val current = buildSessionById(sessionId) ?: return null
        val now = System.currentTimeMillis()
        val elapsedSec = (((now - current.startedAtEpochMs) / 1000L).toInt()).coerceAtLeast(60)
        val entity = sessionDao.getSessionById(sessionId) ?: return null
        sessionDao.upsertSession(
            entity.copy(
                finishedAtEpochMs = now,
                durationSec = if (current.durationSec > 0) current.durationSec else elapsedSec,
                updatedAtEpochMs = now,
            ),
        )

        if (updateBaseTemplate && current.templateId != null) {
            val base = templateDao.getTemplatesOnce().firstOrNull { it.id == current.templateId }
            if (base != null) {
                val items = current.exercises
                    .filter { it.exerciseId != null }
                    .mapIndexed { idx, ex ->
                        TemplateExerciseItem(
                            id = "${base.id}_upd_$idx",
                            templateId = base.id,
                            exerciseId = ex.exerciseId!!,
                            orderIndex = idx,
                            supersetGroupId = ex.supersetGroupId,
                            targetSetsCount = ex.sets.count { it.setType != SetType.WARMUP }.coerceIn(1, 20),
                            targetRepsLabel = "8-12",
                            restSec = ex.restSec,
                            notes = ex.notes,
                        )
                    }
                saveTemplate(base.toDomain(items))
            }
        }
        preferencesStore.bumpLocalDataRevision()
        return buildSessionById(sessionId)
    }

    suspend fun discardSession(sessionId: String) {
        sessionDao.deleteSessionById(sessionId)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun attachCheckinToSession(sessionId: String, checkinId: String, localPhotoPath: String) {
        val entity = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.upsertSession(
            entity.copy(
                linkedCheckinId = checkinId,
                checkinLocalPhotoPath = localPhotoPath,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    private suspend fun buildSessionById(sessionId: String): WorkoutSession? {
        val s = sessionDao.getSessionById(sessionId) ?: return null
        val exs = sessionDao.getSessionExercisesOnce().filter { it.sessionId == sessionId }.sortedBy { it.orderIndex }
        val exIds = exs.map { it.id }.toSet()
        val setsByEx = sessionDao.getSessionSetsOnce().filter { it.sessionExerciseId in exIds }.groupBy { it.sessionExerciseId }
        return s.toDomain(
            exs.map { ex -> ex.toDomain(setsByEx[ex.id].orEmpty().sortedBy { it.orderIndex }.map { it.toDomain() }) },
        )
    }
}

class BodyRepository(
    private val bodyDao: BodyDao,
    private val mediaStore: LocalMediaStore,
    private val preferencesStore: FitPreferencesStore,
) {
    val measurementsFlow: Flow<List<BodyMeasurement>> = bodyDao.observeMeasurements().map { list ->
        list.map {
            BodyMeasurement(
                id = it.id,
                measuredDate = it.measuredDate,
                weightKg = it.weightKg,
                bodyFatPercent = it.bodyFatPercent,
                chestCm = it.chestCm,
                waistCm = it.waistCm,
                hipCm = it.hipCm,
                armCm = it.armCm,
                thighCm = it.thighCm,
                calfCm = it.calfCm,
                notes = it.notes,
                updatedAtEpochMs = it.updatedAtEpochMs,
            )
        }
    }

    val progressPhotosFlow: Flow<List<ProgressPhoto>> = bodyDao.observeProgressPhotos().map { list ->
        list.map {
            ProgressPhoto(
                id = it.id,
                takenDate = it.takenDate,
                poseTag = BodyPoseTag.fromRaw(it.poseTag),
                relativePath = it.relativePath,
                notes = it.notes,
                createdAtEpochMs = it.createdAtEpochMs,
            )
        }
    }

    suspend fun saveMeasurement(m: BodyMeasurement) {
        bodyDao.upsertMeasurement(
            BodyMeasurementEntity(
                id = m.id,
                measuredDate = m.measuredDate,
                weightKg = m.weightKg,
                bodyFatPercent = m.bodyFatPercent,
                chestCm = m.chestCm,
                waistCm = m.waistCm,
                hipCm = m.hipCm,
                armCm = m.armCm,
                thighCm = m.thighCm,
                calfCm = m.calfCm,
                notes = m.notes,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun deleteMeasurement(id: String) {
        bodyDao.deleteMeasurement(id)
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun addProgressPhoto(takenDate: String, poseTag: BodyPoseTag, jpegBytes: ByteArray, notes: String) {
        val photoId = "pp_${UUID.randomUUID()}"
        val (relPath, _) = mediaStore.saveProgressPhotoBytes(photoId, jpegBytes)
        bodyDao.upsertProgressPhoto(
            ProgressPhotoEntity(
                id = photoId,
                takenDate = takenDate,
                poseTag = poseTag.rawValue,
                relativePath = relPath,
                notes = notes.trim(),
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        preferencesStore.bumpLocalDataRevision()
    }

    suspend fun deleteProgressPhoto(photo: ProgressPhoto) {
        bodyDao.deleteProgressPhoto(photo.id)
        mediaStore.deleteRelativeFile(photo.relativePath)
        preferencesStore.bumpLocalDataRevision()
    }
}

class SocialCheckinRepository(
    private val socialSyncDao: SocialSyncDao,
    private val workoutRepository: WorkoutRepository,
    private val backendClient: FitBackendClient,
    private val preferencesStore: FitPreferencesStore,
    private val mediaStore: LocalMediaStore,
    private val networkStatus: NetworkStatusProvider,
) {
    private val flushMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val sessionFlow: Flow<StoredSupabaseSession?> = preferencesStore.sessionFlow

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val myGroupsFlow: Flow<List<AbacatudoGroup>> = preferencesStore.sessionFlow.flatMapLatest { sess ->
        if (sess == null) {
            flowOf(emptyList())
        } else {
            socialSyncDao.observeGroupsForUser(sess.userId).map { list ->
                list.map { AbacatudoGroup(it.groupId, it.name, it.iconKey, it.memberCount) }
            }
        }
    }

    val pendingCheckinsFlow: Flow<List<PendingCheckinUpload>> = socialSyncDao.observePendingCheckins().map { list ->
        list.map {
            PendingCheckinUpload(
                checkinId = it.checkinId,
                sessionId = it.sessionId,
                userId = it.userId,
                workoutDate = it.workoutDate,
                category = WorkoutCategory.fromRaw(it.category),
                durationMin = it.durationMin,
                caption = it.caption,
                localPhotoPath = it.localPhotoPath,
                photoSource = WorkoutPhotoSource.fromRaw(it.photoSource),
                exifTakenAtIso = it.exifTakenAtIso,
                isRetroactive = it.isRetroactive == 1,
                groupIds = it.groupIdsCsv.split(",").filter { gid -> gid.isNotBlank() },
                includeExercises = it.includeExercises == 1,
                includeLoads = it.includeLoads == 1,
                workoutDetailsJson = it.workoutDetailsJson,
                syncStatus = CheckinSyncStatus.fromRaw(it.syncStatus),
                attemptCount = it.attemptCount,
                lastError = it.lastError,
                queuedAtEpochMs = it.queuedAtEpochMs,
            )
        }
    }

    suspend fun signUp(email: String, password: String, displayName: String): RemoteResult<com.abacatudo.fit.data.remote.FitAuthOutcome> {
        val prevUid = preferencesStore.getSession()?.userId
        val res = backendClient.signUp(email, password, displayName)
        if (res is RemoteResult.Success && !res.data.requiresEmailConfirmation) {
            if (prevUid != null && prevUid != res.data.session.userId) {
                socialSyncDao.clearAllGroups()
            }
            preferencesStore.saveSession(res.data.session)
            refreshGroups()
        }
        return res
    }

    suspend fun signIn(email: String, password: String): RemoteResult<StoredSupabaseSession> {
        val prevUid = preferencesStore.getSession()?.userId
        val res = backendClient.signIn(email, password)
        if (res is RemoteResult.Success) {
            if (prevUid != null && prevUid != res.data.userId) {
                socialSyncDao.clearAllGroups()
            }
            preferencesStore.saveSession(res.data)
            refreshGroups()
        }
        return res
    }

    suspend fun switchAccountSignOut(
        clearLocalData: Boolean = false,
        onClearLocalData: suspend () -> Unit = {},
    ) {
        runCatching { backendClient.signOut() }
        socialSyncDao.clearAllGroups()
        if (clearLocalData) {
            onClearLocalData()
        } else {
            preferencesStore.resetCloudBackupTracking(resetRevision = false)
        }
        preferencesStore.clearSession()
    }

    suspend fun signOut() {
        switchAccountSignOut(clearLocalData = false)
    }

    suspend fun sendPasswordRecovery(email: String): RemoteResult<Unit> =
        backendClient.sendPasswordRecovery(email)

    suspend fun resendSignupConfirmation(email: String): RemoteResult<Unit> =
        backendClient.resendSignupConfirmation(email)

    suspend fun refreshGroups(): RemoteResult<List<AbacatudoGroup>> {
        val sess = preferencesStore.getSession()
            ?: return RemoteResult.Error(com.abacatudo.fit.data.remote.RemoteErrorKind.UNAUTHORIZED, "Não autenticado.")
        if (!networkStatus.isOnline()) {
            return RemoteResult.Error(com.abacatudo.fit.data.remote.RemoteErrorKind.OFFLINE, "Sem internet.")
        }
        val res = backendClient.fetchMyGroups()
        if (res is RemoteResult.Success) {
            val now = System.currentTimeMillis()
            socialSyncDao.replaceGroupsForUser(
                userId = sess.userId,
                groups = res.data.map {
                    CachedAbacatudoGroupEntity(it.id, sess.userId, it.name, it.iconKey, it.memberCount, now)
                },
            )
        }
        return res
    }

    suspend fun saveAndQueueCheckin(
        sessionId: String,
        workoutDate: String,
        category: WorkoutCategory,
        durationMin: Int?,
        caption: String,
        jpegBytes: ByteArray,
        photoSource: WorkoutPhotoSource,
        exifTakenAtIso: String?,
        isRetroactive: Boolean,
        groupIds: List<String>,
        includeExercises: Boolean,
        includeLoads: Boolean,
        details: SharedWorkoutDetails?,
    ): CheckinSubmitResult {
        val checkinId = UUID.randomUUID().toString()
        val photoFile = mediaStore.saveCheckinPhotoBytes(checkinId, jpegBytes)
        workoutRepository.attachCheckinToSession(sessionId, checkinId, photoFile.absolutePath)

        val sess = preferencesStore.getSession()
        val cleanGroups = groupIds.distinct()
        if (sess == null || cleanGroups.isEmpty()) {
            return CheckinSubmitResult.SavedLocallyOnly
        }

        val detailsJsonStr = if (includeExercises && details != null) {
            json.encodeToString(SharedWorkoutDetails.serializer(), details)
        } else {
            null
        }

        val item = PendingCheckinUploadEntity(
            checkinId = checkinId,
            sessionId = sessionId,
            userId = sess.userId,
            workoutDate = workoutDate,
            category = category.rawValue,
            durationMin = durationMin,
            caption = caption.trim().take(240),
            localPhotoPath = photoFile.absolutePath,
            photoSource = photoSource.rawValue,
            exifTakenAtIso = exifTakenAtIso,
            isRetroactive = if (isRetroactive) 1 else 0,
            groupIdsCsv = cleanGroups.joinToString(","),
            includeExercises = if (includeExercises) 1 else 0,
            includeLoads = if (includeLoads) 1 else 0,
            workoutDetailsJson = detailsJsonStr,
            syncStatus = CheckinSyncStatus.PENDING.rawValue,
            attemptCount = 0,
            lastError = null,
            queuedAtEpochMs = System.currentTimeMillis(),
        )
        socialSyncDao.upsertPendingCheckin(item)
        preferencesStore.bumpLocalDataRevision()
        return flushSingleItem(item)
    }

    suspend fun flushPendingCheckins() = flushMutex.withLock {
        val sess = preferencesStore.getSession() ?: return@withLock
        if (!networkStatus.isOnline()) return@withLock
        val pending = socialSyncDao.getPendingCheckinsOnce()
            .filter { it.syncStatus != CheckinSyncStatus.SYNCED.rawValue && it.userId == sess.userId }
        for (item in pending) {
            flushSingleItemLocked(item)
        }
    }

    private suspend fun flushSingleItem(item: PendingCheckinUploadEntity): CheckinSubmitResult = flushMutex.withLock {
        flushSingleItemLocked(item)
    }

    private suspend fun flushSingleItemLocked(item: PendingCheckinUploadEntity): CheckinSubmitResult {
        val sess = preferencesStore.getSession()
            ?: return CheckinSubmitResult.QueuedOffline("Faça login para publicar nos grupos.")
        if (!networkStatus.isOnline()) {
            return CheckinSubmitResult.QueuedOffline("Sem sinal — salvo na fila para enviar quando reconectar.")
        }

        val photoFile = resolveCheckinFile(item.localPhotoPath)
        if (photoFile == null || !photoFile.exists()) {
            socialSyncDao.upsertPendingCheckin(
                item.copy(syncStatus = CheckinSyncStatus.FAILED.rawValue, lastError = "Foto local não encontrada."),
            )
            return CheckinSubmitResult.Failed("Foto local não encontrada.")
        }

        val storagePath = "${sess.userId}/${item.checkinId}.jpg"
        val upRes = backendClient.uploadCheckinPhoto(storagePath, photoFile.readBytes())
        if (upRes is RemoteResult.Error) {
            socialSyncDao.upsertPendingCheckin(
                item.copy(
                    syncStatus = CheckinSyncStatus.FAILED.rawValue,
                    attemptCount = item.attemptCount + 1,
                    lastError = upRes.messagePtBr,
                ),
            )
            return CheckinSubmitResult.QueuedOffline(upRes.messagePtBr)
        }

        val parsedDetails = item.workoutDetailsJson?.let { raw ->
            runCatching { json.decodeFromString(SharedWorkoutDetails.serializer(), raw) }.getOrNull()
        }
        val rpcRes = backendClient.createWorkoutCheckin(
            id = item.checkinId,
            workoutDate = item.workoutDate,
            category = WorkoutCategory.fromRaw(item.category),
            durationMin = item.durationMin,
            caption = item.caption,
            photoPath = storagePath,
            photoSource = WorkoutPhotoSource.fromRaw(item.photoSource),
            exifTakenAtIso = item.exifTakenAtIso,
            isRetroactive = item.isRetroactive == 1,
            groupIds = item.groupIdsCsv.split(",").filter { it.isNotBlank() },
            workoutDetails = parsedDetails,
        )

        return when (rpcRes) {
            is RemoteResult.Success -> {
                socialSyncDao.upsertPendingCheckin(
                    item.copy(syncStatus = CheckinSyncStatus.SYNCED.rawValue, lastError = null),
                )
                preferencesStore.bumpLocalDataRevision()
                CheckinSubmitResult.Published(usedLegacyFallback = rpcRes.data.usedLegacyFallback)
            }
            is RemoteResult.Error -> {
                socialSyncDao.upsertPendingCheckin(
                    item.copy(
                        syncStatus = CheckinSyncStatus.FAILED.rawValue,
                        attemptCount = item.attemptCount + 1,
                        lastError = rpcRes.messagePtBr,
                    ),
                )
                CheckinSubmitResult.QueuedOffline(rpcRes.messagePtBr)
            }
        }
    }

    private fun resolveCheckinFile(path: String): File? {
        val direct = File(path)
        if (direct.exists()) return direct
        val name = path.replace('\\', '/').substringAfterLast('/')
        return mediaStore.resolveSafeRelativeFile("${LocalMediaStore.FOLDER_CHECKINS}/$name")
    }
}

sealed interface CheckinSubmitResult {
    data object SavedLocallyOnly : CheckinSubmitResult
    data class Published(val usedLegacyFallback: Boolean) : CheckinSubmitResult
    data class QueuedOffline(val messagePtBr: String) : CheckinSubmitResult
    data class Failed(val messagePtBr: String) : CheckinSubmitResult
}

internal fun ExerciseEntity.toDomain() = Exercise(
    id = id,
    slug = slug,
    name = name,
    primaryMuscle = MuscleGroup.fromRaw(primaryMuscle),
    secondaryMuscles = secondaryMusclesCsv.split(",").filter { it.isNotBlank() }.map { MuscleGroup.fromRaw(it) },
    equipment = equipment,
    trackingType = TrackingType.fromRaw(trackingType),
    illustrationKey = illustrationKey,
    viewPairType = ViewPairType.fromRaw(viewPairType),
    instructionsText = instructionsText,
    commonMistakesText = commonMistakesText,
    defaultRestSec = defaultRestSec,
    externalVideoUrl = externalVideoUrl,
    notes = notes,
    isCustom = isCustom == 1,
    isArchived = isArchived == 1,
    updatedAtEpochMs = updatedAtEpochMs,
    isFavorite = isFavorite == 1,
)

internal fun Exercise.toEntity(updatedAt: Long) = ExerciseEntity(
    id = id,
    slug = slug,
    name = name,
    primaryMuscle = primaryMuscle.rawValue,
    secondaryMusclesCsv = secondaryMuscles.joinToString(",") { it.rawValue },
    equipment = equipment,
    trackingType = trackingType.rawValue,
    illustrationKey = illustrationKey,
    viewPairType = viewPairType.rawValue,
    instructionsText = instructionsText,
    commonMistakesText = commonMistakesText,
    defaultRestSec = defaultRestSec,
    externalVideoUrl = externalVideoUrl,
    notes = notes,
    isCustom = if (isCustom) 1 else 0,
    isArchived = if (isArchived) 1 else 0,
    updatedAtEpochMs = updatedAt,
    isFavorite = if (isFavorite) 1 else 0,
)

internal fun TemplateExerciseEntity.toDomain() = TemplateExerciseItem(
    id = id,
    templateId = templateId,
    exerciseId = exerciseId,
    orderIndex = orderIndex,
    supersetGroupId = supersetGroupId,
    targetSetsCount = targetSetsCount,
    targetRepsLabel = targetRepsLabel,
    targetDurationSec = targetDurationSec,
    restSec = restSec,
    notes = notes,
)

internal fun WorkoutTemplateEntity.toDomain(items: List<TemplateExerciseItem>) = WorkoutTemplate(
    id = id,
    name = name,
    description = description,
    defaultCategory = WorkoutCategory.fromRaw(defaultCategory),
    sortOrder = sortOrder,
    updatedAtEpochMs = updatedAtEpochMs,
    exercises = items,
)

internal fun SessionSetEntity.toDomain() = SessionSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    orderIndex = orderIndex,
    setType = SetType.fromRaw(setType),
    weightKg = weightKg,
    reps = reps,
    durationSec = durationSec,
    distanceKm = distanceKm,
    effortType = EffortType.fromRaw(effortType),
    effortValue = effortValue,
    isCompleted = isCompleted == 1,
    completedAtEpochMs = completedAtEpochMs,
)

internal fun SessionExerciseEntity.toDomain(sets: List<SessionSet>) = SessionExercise(
    id = id,
    sessionId = sessionId,
    exerciseId = exerciseId,
    exerciseNameSnapshot = exerciseNameSnapshot,
    trackingTypeSnapshot = TrackingType.fromRaw(trackingTypeSnapshot),
    muscleGroupSnapshot = MuscleGroup.fromRaw(muscleGroupSnapshot),
    orderIndex = orderIndex,
    supersetGroupId = supersetGroupId,
    restSec = restSec,
    notes = notes,
    sets = sets,
)

internal fun WorkoutSessionEntity.toDomain(exercises: List<SessionExercise>) = WorkoutSession(
    id = id,
    templateId = templateId,
    title = title,
    category = WorkoutCategory.fromRaw(category),
    startedAtEpochMs = startedAtEpochMs,
    finishedAtEpochMs = finishedAtEpochMs,
    durationSec = durationSec,
    notes = notes,
    linkedCheckinId = linkedCheckinId,
    checkinLocalPhotoPath = checkinLocalPhotoPath,
    updatedAtEpochMs = updatedAtEpochMs,
    exercises = exercises,
)
