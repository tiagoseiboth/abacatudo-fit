package com.abacatudo.fit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY isCustom ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises")
    suspend fun getAllOnce(): List<ExerciseEntity>

    @Query("SELECT id FROM exercises")
    suspend fun getAllIdsOnce(): List<String>

    @Query("SELECT * FROM exercises WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ExerciseEntity)

    @Query("UPDATE exercises SET isArchived = :archived, updatedAtEpochMs = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Int, updatedAt: Long)

    @Query("UPDATE exercises SET isFavorite = :isFavorite, updatedAtEpochMs = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Int, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM template_exercises WHERE exerciseId = :exerciseId")
    suspend fun countTemplateRefs(exerciseId: String): Int

    @Query("SELECT COUNT(*) FROM session_exercises WHERE exerciseId = :exerciseId")
    suspend fun countSessionRefs(exerciseId: String): Int

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM exercise_media ORDER BY createdAtEpochMs DESC")
    fun observeAllMedia(): Flow<List<ExerciseMediaEntity>>

    @Query("SELECT * FROM exercise_media")
    suspend fun getAllMediaOnce(): List<ExerciseMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedia(item: ExerciseMediaEntity)

    @Query("DELETE FROM exercise_media WHERE id = :mediaId")
    suspend fun deleteMediaById(mediaId: String)
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM workout_templates ORDER BY sortOrder ASC, updatedAtEpochMs DESC")
    fun observeTemplates(): Flow<List<WorkoutTemplateEntity>>

    @Query("SELECT * FROM template_exercises ORDER BY orderIndex ASC")
    fun observeAllTemplateExercises(): Flow<List<TemplateExerciseEntity>>

    @Query("SELECT * FROM workout_templates")
    suspend fun getTemplatesOnce(): List<WorkoutTemplateEntity>

    @Query("SELECT * FROM template_exercises ORDER BY orderIndex ASC")
    suspend fun getTemplateExercisesOnce(): List<TemplateExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: WorkoutTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplateExercises(items: List<TemplateExerciseEntity>)

    @Query("DELETE FROM template_exercises WHERE templateId = :templateId")
    suspend fun deleteExercisesForTemplate(templateId: String)

    @Query("DELETE FROM workout_templates WHERE id = :templateId")
    suspend fun deleteTemplate(templateId: String)

    @Transaction
    suspend fun saveTemplateWithExercises(
        template: WorkoutTemplateEntity,
        items: List<TemplateExerciseEntity>,
    ) {
        upsertTemplate(template)
        deleteExercisesForTemplate(template.id)
        if (items.isNotEmpty()) {
            upsertTemplateExercises(items)
        }
    }
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM workout_sessions ORDER BY startedAtEpochMs DESC")
    fun observeSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM session_exercises ORDER BY orderIndex ASC")
    fun observeAllSessionExercises(): Flow<List<SessionExerciseEntity>>

    @Query("SELECT * FROM session_sets ORDER BY orderIndex ASC")
    fun observeAllSessionSets(): Flow<List<SessionSetEntity>>

    @Query("SELECT * FROM workout_sessions")
    suspend fun getSessionsOnce(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM session_exercises ORDER BY orderIndex ASC")
    suspend fun getSessionExercisesOnce(): List<SessionExerciseEntity>

    @Query("SELECT * FROM session_sets ORDER BY orderIndex ASC")
    suspend fun getSessionSetsOnce(): List<SessionSetEntity>

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE finishedAtEpochMs IS NULL ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getActiveSessionOnce(): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionExercise(item: SessionExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionExercises(items: List<SessionExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionSet(item: SessionSetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionSets(items: List<SessionSetEntity>)

    @Query("DELETE FROM session_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: String)

    @Query("DELETE FROM session_exercises WHERE id = :sessionExerciseId")
    suspend fun deleteSessionExerciseById(sessionExerciseId: String)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Transaction
    suspend fun saveFullSession(
        session: WorkoutSessionEntity,
        exercises: List<SessionExerciseEntity>,
        sets: List<SessionSetEntity>,
    ) {
        upsertSession(session)
        if (exercises.isNotEmpty()) upsertSessionExercises(exercises)
        if (sets.isNotEmpty()) upsertSessionSets(sets)
    }
}

@Dao
interface BodyDao {
    @Query("SELECT * FROM body_measurements ORDER BY measuredDate DESC, updatedAtEpochMs DESC")
    fun observeMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM progress_photos ORDER BY takenDate DESC, createdAtEpochMs DESC")
    fun observeProgressPhotos(): Flow<List<ProgressPhotoEntity>>

    @Query("SELECT * FROM body_measurements")
    suspend fun getMeasurementsOnce(): List<BodyMeasurementEntity>

    @Query("SELECT * FROM progress_photos")
    suspend fun getProgressPhotosOnce(): List<ProgressPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeasurement(item: BodyMeasurementEntity)

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun deleteMeasurement(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressPhoto(item: ProgressPhotoEntity)

    @Query("DELETE FROM progress_photos WHERE id = :id")
    suspend fun deleteProgressPhoto(id: String)
}

@Dao
interface SocialSyncDao {
    @Query("SELECT * FROM cached_abacatudo_groups WHERE userId = :userId ORDER BY name COLLATE NOCASE ASC")
    fun observeGroupsForUser(userId: String): Flow<List<CachedAbacatudoGroupEntity>>

    @Query("SELECT * FROM pending_checkin_uploads ORDER BY queuedAtEpochMs ASC")
    fun observePendingCheckins(): Flow<List<PendingCheckinUploadEntity>>

    @Query("SELECT * FROM pending_checkin_uploads")
    suspend fun getPendingCheckinsOnce(): List<PendingCheckinUploadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroups(groups: List<CachedAbacatudoGroupEntity>)

    @Query("DELETE FROM cached_abacatudo_groups WHERE userId = :userId")
    suspend fun deleteGroupsForUser(userId: String)

    @Query("DELETE FROM cached_abacatudo_groups")
    suspend fun clearAllGroups()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingCheckin(item: PendingCheckinUploadEntity)

    @Query("DELETE FROM pending_checkin_uploads WHERE checkinId = :checkinId")
    suspend fun deletePendingCheckin(checkinId: String)

    @Transaction
    suspend fun replaceGroupsForUser(userId: String, groups: List<CachedAbacatudoGroupEntity>) {
        deleteGroupsForUser(userId)
        if (groups.isNotEmpty()) upsertGroups(groups)
    }
}

@Dao
interface BackupRestoreDao {
    @Query("DELETE FROM pending_checkin_uploads")
    suspend fun clearPendingCheckins()

    @Query("DELETE FROM progress_photos")
    suspend fun clearProgressPhotos()

    @Query("DELETE FROM body_measurements")
    suspend fun clearBodyMeasurements()

    @Query("DELETE FROM session_sets")
    suspend fun clearSessionSets()

    @Query("DELETE FROM session_exercises")
    suspend fun clearSessionExercises()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearWorkoutSessions()

    @Query("DELETE FROM template_exercises")
    suspend fun clearTemplateExercises()

    @Query("DELETE FROM workout_templates")
    suspend fun clearWorkoutTemplates()

    @Query("DELETE FROM exercise_media")
    suspend fun clearExerciseMedia()

    @Query("DELETE FROM exercises")
    suspend fun clearExercises()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExerciseMedia(items: List<ExerciseMediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(items: List<WorkoutTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateExercises(items: List<TemplateExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(items: List<WorkoutSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionExercises(items: List<SessionExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionSets(items: List<SessionSetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyMeasurements(items: List<BodyMeasurementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressPhotos(items: List<ProgressPhotoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingCheckins(items: List<PendingCheckinUploadEntity>)

    @Transaction
    suspend fun replaceAllUserData(
        exercises: List<ExerciseEntity>,
        exerciseMedia: List<ExerciseMediaEntity>,
        templates: List<WorkoutTemplateEntity>,
        templateExercises: List<TemplateExerciseEntity>,
        sessions: List<WorkoutSessionEntity>,
        sessionExercises: List<SessionExerciseEntity>,
        sessionSets: List<SessionSetEntity>,
        bodyMeasurements: List<BodyMeasurementEntity>,
        progressPhotos: List<ProgressPhotoEntity>,
        pendingCheckins: List<PendingCheckinUploadEntity>,
    ) {
        clearPendingCheckins()
        clearProgressPhotos()
        clearBodyMeasurements()
        clearSessionSets()
        clearSessionExercises()
        clearWorkoutSessions()
        clearTemplateExercises()
        clearWorkoutTemplates()
        clearExerciseMedia()
        clearExercises()

        if (exercises.isNotEmpty()) insertExercises(exercises)
        if (exerciseMedia.isNotEmpty()) insertExerciseMedia(exerciseMedia)
        if (templates.isNotEmpty()) insertTemplates(templates)
        if (templateExercises.isNotEmpty()) insertTemplateExercises(templateExercises)
        if (sessions.isNotEmpty()) insertSessions(sessions)
        if (sessionExercises.isNotEmpty()) insertSessionExercises(sessionExercises)
        if (sessionSets.isNotEmpty()) insertSessionSets(sessionSets)
        if (bodyMeasurements.isNotEmpty()) insertBodyMeasurements(bodyMeasurements)
        if (progressPhotos.isNotEmpty()) insertProgressPhotos(progressPhotos)
        if (pendingCheckins.isNotEmpty()) insertPendingCheckins(pendingCheckins)
    }
}
