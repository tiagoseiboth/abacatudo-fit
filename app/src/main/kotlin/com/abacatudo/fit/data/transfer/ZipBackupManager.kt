package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.BuildConfig
import com.abacatudo.fit.data.local.BackupRestoreDao
import com.abacatudo.fit.data.local.BodyDao
import com.abacatudo.fit.data.local.ExerciseDao
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.local.SessionDao
import com.abacatudo.fit.data.local.SocialSyncDao
import com.abacatudo.fit.data.local.TemplateDao
import com.abacatudo.fit.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupBuildSnapshot(
    val manifest: BackupManifestDto,
    val manifestBytes: ByteArray,
    val manifestSha256: String,
    val dataPayload: BackupDataPayloadDto,
    val dataJsonBytes: ByteArray,
    val mediaFiles: List<Pair<BackupMediaFileEntry, File>>,
    val skippedMediaCount: Int = 0,
)

data class BackupRestoreSummary(
    val sessionsCount: Int,
    val templatesCount: Int,
    val mediaFilesCount: Int,
)

class ZipBackupManager(
    private val exerciseDao: ExerciseDao,
    private val templateDao: TemplateDao,
    private val sessionDao: SessionDao,
    private val bodyDao: BodyDao,
    private val socialSyncDao: SocialSyncDao,
    private val backupRestoreDao: BackupRestoreDao,
    private val preferencesStore: FitPreferencesStore,
    private val mediaStore: LocalMediaStore,
    private val cacheRootDir: File,
    private val appVersionName: String = BuildConfig.VERSION_NAME,
    private val nowIsoProvider: () -> String = { Instant.now().toString() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    suspend fun buildBackupSnapshot(
        includeVideos: Boolean = true,
        maxCloudObjectBytes: Long? = null,
        includeWorkouts: Boolean = true,
        includeCheckins: Boolean = true,
        includeBodyEvolution: Boolean = true,
    ): BackupBuildSnapshot = withContext(Dispatchers.IO) {
        val prefs = preferencesStore.getPreferences()
        val exercises = if (includeWorkouts) exerciseDao.getAllOnce() else emptyList()
        val mediaEntities = if (includeWorkouts) exerciseDao.getAllMediaOnce() else emptyList()
        val templates = if (includeWorkouts) templateDao.getTemplatesOnce() else emptyList()
        val templateExercises = if (includeWorkouts) templateDao.getTemplateExercisesOnce() else emptyList()
        val sessions = if (includeWorkouts) sessionDao.getSessionsOnce() else emptyList()
        val sessionExercises = if (includeWorkouts) sessionDao.getSessionExercisesOnce() else emptyList()
        val sessionSets = if (includeWorkouts) sessionDao.getSessionSetsOnce() else emptyList()
        val measurements = if (includeBodyEvolution) bodyDao.getMeasurementsOnce() else emptyList()
        val progressPhotos = if (includeBodyEvolution) bodyDao.getProgressPhotosOnce() else emptyList()
        val pendingCheckins = if (includeCheckins) socialSyncDao.getPendingCheckinsOnce() else emptyList()

        val normalizedSessions = sessions.map { s ->
            val relCheckin = if (includeCheckins) normalizeCheckinRelativePath(s.checkinLocalPhotoPath) else null
            s.toBackupDto().copy(checkinLocalPhotoPath = relCheckin)
        }
        val normalizedPending = pendingCheckins.map { p ->
            p.toBackupDto().copy(localPhotoPath = normalizeCheckinRelativePath(p.localPhotoPath) ?: p.localPhotoPath)
        }

        val payload = BackupDataPayloadDto(
            schemaVersion = 1,
            preferences = BackupPreferencesDto(
                themeMode = prefs.themeMode.rawValue,
                defaultRestSec = prefs.defaultRestSec,
                autoStartRestTimer = prefs.autoStartRestTimer,
                restSoundEnabled = prefs.restSoundEnabled,
                restVibrationEnabled = prefs.restVibrationEnabled,
                showRpeColumnDefault = prefs.showRpeColumnDefault,
                includeVideosInCloudBackup = prefs.includeVideosInCloudBackup,
                autoBackupWifiEnabled = prefs.autoBackupWifiEnabled,
                backupWorkoutsEnabled = prefs.backupWorkoutsEnabled,
                backupCheckinsEnabled = prefs.backupCheckinsEnabled,
                backupBodyEvolutionEnabled = prefs.backupBodyEvolutionEnabled,
                weeklyWorkoutGoal = prefs.weeklyWorkoutGoal,
                keepScreenOnDuringWorkout = prefs.keepScreenOnDuringWorkout,
                quickWeightStepKg = prefs.quickWeightStepKg,
            ),
            exercises = exercises.map { it.toBackupDto() },
            exerciseMedia = mediaEntities.map { it.toBackupDto() },
            templates = templates.map { it.toBackupDto() },
            templateExercises = templateExercises.map { it.toBackupDto() },
            sessions = normalizedSessions,
            sessionExercises = sessionExercises.map { it.toBackupDto() },
            sessionSets = sessionSets.map { it.toBackupDto() },
            bodyMeasurements = measurements.map { it.toBackupDto() },
            progressPhotos = progressPhotos.map { it.toBackupDto() },
            pendingCheckins = normalizedPending,
        )

        val dataJsonBytes = json.encodeToString(BackupDataPayloadDto.serializer(), payload).toByteArray(Charsets.UTF_8)
        val dataJsonSha = LocalMediaStore.sha256HexBytes(dataJsonBytes)

        val allowedFolders = buildSet {
            if (includeWorkouts) add(LocalMediaStore.FOLDER_EXERCISE_MEDIA)
            if (includeCheckins) add(LocalMediaStore.FOLDER_CHECKINS)
            if (includeBodyEvolution) add(LocalMediaStore.FOLDER_PROGRESS)
        }

        val mediaPairs = mutableListOf<Pair<BackupMediaFileEntry, File>>()
        var skipped = 0
        var totalMediaBytes = 0L

        mediaStore.listAllBackupMediaFiles().forEach { (relPath, file) ->
            val folder = relPath.substringBefore('/')
            if (folder !in allowedFolders) {
                return@forEach
            }
            val mime = LocalMediaStore.mimeTypeForFileName(file.name)
            val isVideo = mime.startsWith("video/")
            if (!includeVideos && isVideo) {
                skipped += 1
                return@forEach
            }
            val size = file.length()
            if (maxCloudObjectBytes != null && size > maxCloudObjectBytes) {
                skipped += 1
                return@forEach
            }
            val sha = LocalMediaStore.sha256Hex(file)
            totalMediaBytes += size
            mediaPairs += BackupMediaFileEntry(
                relativePath = relPath,
                sha256 = sha,
                sizeBytes = size,
                contentType = mime,
            ) to file
        }

        val manifest = BackupManifestDto(
            schemaVersion = 1,
            exportedAtIso = nowIsoProvider(),
            appVersionName = appVersionName,
            sessionsCount = payload.sessions.count { it.finishedAtEpochMs != null },
            templatesCount = payload.templates.size,
            exercisesCount = payload.exercises.size,
            progressPhotosCount = mediaPairs.count { it.first.relativePath.startsWith("${LocalMediaStore.FOLDER_PROGRESS}/") },
            checkinPhotosCount = mediaPairs.count { it.first.relativePath.startsWith("${LocalMediaStore.FOLDER_CHECKINS}/") },
            dataJsonSha256 = dataJsonSha,
            totalMediaBytes = totalMediaBytes,
            mediaFiles = mediaPairs.map { it.first },
            includesWorkouts = includeWorkouts,
            includesCheckins = includeCheckins,
            includesBodyEvolution = includeBodyEvolution,
        )
        val manifestBytes = json.encodeToString(BackupManifestDto.serializer(), manifest).toByteArray(Charsets.UTF_8)
        val manifestSha = LocalMediaStore.sha256HexBytes(manifestBytes)

        BackupBuildSnapshot(
            manifest = manifest,
            manifestBytes = manifestBytes,
            manifestSha256 = manifestSha,
            dataPayload = payload,
            dataJsonBytes = dataJsonBytes,
            mediaFiles = mediaPairs,
            skippedMediaCount = skipped,
        )
    }

    suspend fun exportZipToStream(
        outputStream: OutputStream,
        includeWorkouts: Boolean = true,
        includeCheckins: Boolean = true,
        includeBodyEvolution: Boolean = true,
        includeVideos: Boolean = true,
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = buildBackupSnapshot(
                includeVideos = includeVideos,
                maxCloudObjectBytes = null,
                includeWorkouts = includeWorkouts,
                includeCheckins = includeCheckins,
                includeBodyEvolution = includeBodyEvolution,
            )
            ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
                writeBytesEntry(zip, "manifest.json", snapshot.manifestBytes)
                writeBytesEntry(zip, "data.json", snapshot.dataJsonBytes)
                val buf = ByteArray(16 * 1024)
                snapshot.mediaFiles.forEach { (entry, file) ->
                    zip.putNextEntry(ZipEntry(entry.relativePath))
                    file.inputStream().use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            if (read > 0) zip.write(buf, 0, read)
                        }
                    }
                    zip.closeEntry()
                }
            }
            BackupRestoreSummary(
                sessionsCount = snapshot.manifest.sessionsCount,
                templatesCount = snapshot.manifest.templatesCount,
                mediaFilesCount = snapshot.mediaFiles.size,
            )
        }
    }

    suspend fun restoreZipFromStream(inputStream: InputStream): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        val stagingDir = File(cacheRootDir, "zip_restore_${UUID.randomUUID()}").apply { mkdirs() }
        val stagingCanonical = stagingDir.canonicalFile
        try {
            var manifestBytes: ByteArray? = null
            var dataBytes: ByteArray? = null
            val extractedFiles = mutableMapOf<String, File>()

            ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val rawName = entry.name.replace('\\', '/').trimStart('/')
                    if (rawName.isBlank() || rawName.contains("..") || rawName.startsWith("/")) {
                        throw SecurityException("Entrada ZIP insegura bloqueada: $rawName")
                    }
                    if (!entry.isDirectory) {
                        when (rawName) {
                            "manifest.json" -> manifestBytes = zip.readBytes()
                            "data.json" -> dataBytes = zip.readBytes()
                            else -> {
                                val parts = rawName.split('/')
                                if (parts.size != 2 || parts[0] !in LocalMediaStore.ALLOWED_FOLDERS || parts[1].isBlank()) {
                                    zip.closeEntry()
                                    continue
                                }
                                val dest = File(stagingCanonical, rawName).canonicalFile
                                val destParent = dest.parentFile ?: throw SecurityException("Caminho inválido: $rawName")
                                if (destParent.parentFile != stagingCanonical) {
                                    throw SecurityException("Tentativa de Zip Slip bloqueada: $rawName")
                                }
                                destParent.mkdirs()
                                FileOutputStream(dest).use { out ->
                                    while (true) {
                                        val read = zip.read(buf)
                                        if (read == -1) break
                                        if (read > 0) out.write(buf, 0, read)
                                    }
                                }
                                extractedFiles[rawName] = dest
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }

            val mBytes = manifestBytes ?: return@withContext Result.failure(IllegalArgumentException("Backup inválido: manifest.json ausente."))
            val dBytes = dataBytes ?: return@withContext Result.failure(IllegalArgumentException("Backup inválido: data.json ausente."))
            val manifest = json.decodeFromString(BackupManifestDto.serializer(), mBytes.toString(Charsets.UTF_8))
            val actualDataSha = LocalMediaStore.sha256HexBytes(dBytes)
            if (!actualDataSha.equals(manifest.dataJsonSha256, ignoreCase = true)) {
                return@withContext Result.failure(IllegalStateException("Backup corrompido: checksum de data.json divergente."))
            }

            manifest.mediaFiles.forEach { entry ->
                val file = extractedFiles[entry.relativePath]
                    ?: return@withContext Result.failure(IllegalStateException("Arquivo ausente no backup: ${entry.relativePath}"))
                val sha = LocalMediaStore.sha256Hex(file)
                if (!sha.equals(entry.sha256, ignoreCase = true)) {
                    return@withContext Result.failure(IllegalStateException("Arquivo corrompido no backup: ${entry.relativePath}"))
                }
            }

            val payload = json.decodeFromString(BackupDataPayloadDto.serializer(), dBytes.toString(Charsets.UTF_8))
            applyValidatedRestore(
                payload = payload,
                stagingMediaRoot = stagingCanonical,
                restoreWorkouts = manifest.includesWorkouts,
                restoreCheckins = manifest.includesCheckins,
                restoreBodyEvolution = manifest.includesBodyEvolution,
            )

            Result.success(
                BackupRestoreSummary(
                    sessionsCount = payload.sessions.count { it.finishedAtEpochMs != null },
                    templatesCount = payload.templates.size,
                    mediaFilesCount = extractedFiles.size,
                ),
            )
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    suspend fun applyValidatedRestore(
        payload: BackupDataPayloadDto,
        stagingMediaRoot: File,
        restoreWorkouts: Boolean = true,
        restoreCheckins: Boolean = true,
        restoreBodyEvolution: Boolean = true,
    ) {
        val foldersToReplace = buildSet {
            if (restoreWorkouts) add(LocalMediaStore.FOLDER_EXERCISE_MEDIA)
            if (restoreCheckins) add(LocalMediaStore.FOLDER_CHECKINS)
            if (restoreBodyEvolution) add(LocalMediaStore.FOLDER_PROGRESS)
        }

        val existingSessions = sessionDao.getSessionsOnce()
        val existingSessionsById = existingSessions.associateBy { it.id }

        val finalExercises = if (restoreWorkouts) payload.exercises.map { it.toEntity() } else exerciseDao.getAllOnce()
        val finalExerciseMedia = if (restoreWorkouts) payload.exerciseMedia.map { it.toEntity() } else exerciseDao.getAllMediaOnce()
        val finalTemplates = if (restoreWorkouts) payload.templates.map { it.toEntity() } else templateDao.getTemplatesOnce()
        val finalTemplateExercises = if (restoreWorkouts) payload.templateExercises.map { it.toEntity() } else templateDao.getTemplateExercisesOnce()
        val finalSessions = if (restoreWorkouts) {
            payload.sessions.map { s ->
                if (restoreCheckins) {
                    val absCheckin = resolveRestoredCheckinAbsolutePath(s.checkinLocalPhotoPath)
                    s.toEntity(resolvedCheckinPhotoPath = absCheckin)
                } else {
                    val localMatch = existingSessionsById[s.id]
                    s.toEntity(resolvedCheckinPhotoPath = localMatch?.checkinLocalPhotoPath).copy(
                        linkedCheckinId = localMatch?.linkedCheckinId ?: s.linkedCheckinId,
                    )
                }
            }
        } else {
            existingSessions
        }
        val finalSessionExercises = if (restoreWorkouts) payload.sessionExercises.map { it.toEntity() } else sessionDao.getSessionExercisesOnce()
        val finalSessionSets = if (restoreWorkouts) payload.sessionSets.map { it.toEntity() } else sessionDao.getSessionSetsOnce()
        val finalMeasurements = if (restoreBodyEvolution) payload.bodyMeasurements.map { it.toEntity() } else bodyDao.getMeasurementsOnce()
        val finalProgressPhotos = if (restoreBodyEvolution) payload.progressPhotos.map { it.toEntity() } else bodyDao.getProgressPhotosOnce()
        val finalPendingCheckins = if (restoreCheckins) {
            payload.pendingCheckins.map { p ->
                val absCheckin = resolveRestoredCheckinAbsolutePath(p.localPhotoPath) ?: p.localPhotoPath
                p.toEntity(resolvedPhotoPath = absCheckin)
            }
        } else {
            socialSyncDao.getPendingCheckinsOnce()
        }

        mediaStore.replaceFoldersAtomicallyFromStaging(stagingMediaRoot, foldersToReplace)

        backupRestoreDao.replaceAllUserData(
            exercises = finalExercises,
            exerciseMedia = finalExerciseMedia,
            templates = finalTemplates,
            templateExercises = finalTemplateExercises,
            sessions = finalSessions,
            sessionExercises = finalSessionExercises,
            sessionSets = finalSessionSets,
            bodyMeasurements = finalMeasurements,
            progressPhotos = finalProgressPhotos,
            pendingCheckins = finalPendingCheckins,
        )

        val pref = payload.preferences
        preferencesStore.restoreBackupPreferences(
            defaultRestSec = pref.defaultRestSec,
            autoStartRestTimer = pref.autoStartRestTimer,
            restSoundEnabled = pref.restSoundEnabled,
            restVibrationEnabled = pref.restVibrationEnabled,
            showRpeColumnDefault = pref.showRpeColumnDefault,
            includeVideosInCloudBackup = pref.includeVideosInCloudBackup,
            themeMode = ThemeMode.fromRaw(pref.themeMode),
            autoBackupWifiEnabled = pref.autoBackupWifiEnabled,
            backupWorkoutsEnabled = pref.backupWorkoutsEnabled,
            backupCheckinsEnabled = pref.backupCheckinsEnabled,
            backupBodyEvolutionEnabled = pref.backupBodyEvolutionEnabled,
            weeklyWorkoutGoal = pref.weeklyWorkoutGoal,
            keepScreenOnDuringWorkout = pref.keepScreenOnDuringWorkout,
            quickWeightStepKg = pref.quickWeightStepKg,
        )
    }

    fun cleanupTempBackupCache() {
        cacheRootDir.listFiles()?.forEach { child ->
            if (child.isDirectory &&
                (child.name.startsWith("cloud_restore_") ||
                    child.name.startsWith("zip_restore_") ||
                    child.name == "shared_templates")
            ) {
                runCatching { child.deleteRecursively() }
            }
        }
    }

    suspend fun clearAllLocalUserData(reseedExercises: suspend () -> Unit = {}) = withContext(Dispatchers.IO) {
        mediaStore.clearAllMediaFolders()
        backupRestoreDao.replaceAllUserData(
            exercises = emptyList(),
            exerciseMedia = emptyList(),
            templates = emptyList(),
            templateExercises = emptyList(),
            sessions = emptyList(),
            sessionExercises = emptyList(),
            sessionSets = emptyList(),
            bodyMeasurements = emptyList(),
            progressPhotos = emptyList(),
            pendingCheckins = emptyList(),
        )
        preferencesStore.resetCloudBackupTracking(resetRevision = true)
        reseedExercises()
    }

    private fun resolveRestoredCheckinAbsolutePath(storedPath: String?): String? {
        val rel = normalizeCheckinRelativePath(storedPath) ?: return null
        return mediaStore.resolveSafeRelativeFile(rel)?.absolutePath
    }

    private fun normalizeCheckinRelativePath(rawPath: String?): String? {
        val clean = rawPath?.replace('\\', '/')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fileName = clean.substringAfterLast('/')
        if (fileName.isBlank() || fileName.contains("..")) return null
        return "${LocalMediaStore.FOLDER_CHECKINS}/$fileName"
    }

    private fun writeBytesEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }
}
