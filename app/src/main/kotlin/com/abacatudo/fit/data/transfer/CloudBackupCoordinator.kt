package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.core.network.NetworkStatusProvider
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.remote.FitBackendClient
import com.abacatudo.fit.data.remote.RemoteErrorKind
import com.abacatudo.fit.data.remote.RemoteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

data class CloudBackupUiState(
    val isRunning: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastRemoteUpdatedAtIso: String? = null,
    val lastRemoteTotalBytes: Long = 0L,
    val lastRemoteSessionsCount: Int = 0,
    val lastRemoteMediaCount: Int = 0,
    val skippedLargeOrVideoCount: Int = 0,
    val remoteBackupAvailableToRestore: Boolean = false,
)

class CloudBackupCoordinator(
    private val zipBackupManager: ZipBackupManager,
    private val backendClient: FitBackendClient,
    private val preferencesStore: FitPreferencesStore,
    private val networkStatus: NetworkStatusProvider,
    private val cacheRootDir: File,
    private val onScheduleBackgroundSync: () -> Unit = {},
) {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val _uiState = MutableStateFlow(CloudBackupUiState())
    val uiState: StateFlow<CloudBackupUiState> = _uiState.asStateFlow()

    suspend fun triggerAutoBackupOnAppOpen() {
        runAutomaticIfEligible(reasonLabel = "automático ao abrir (Wi-Fi)", allowScheduleRetry = true)
    }

    suspend fun triggerAutoBackupAfterWorkout() {
        runAutomaticIfEligible(reasonLabel = "automático pós-treino (Wi-Fi)", allowScheduleRetry = true)
    }

    suspend fun triggerAutoBackupOnBodyUpdate() {
        runAutomaticIfEligible(reasonLabel = "automático evolução corporal (Wi-Fi)", allowScheduleRetry = true)
    }

    suspend fun triggerAutoBackupFromWorker(): Boolean {
        return runAutomaticIfEligible(reasonLabel = "automático em segundo plano (Wi-Fi)", allowScheduleRetry = false)
    }

    suspend fun onAccountAuthenticated(userId: String) {
        val session = preferencesStore.getSession() ?: return
        if (session.userId != userId) return
        val prefs = preferencesStore.getPreferences()
        if (networkStatus.isOnline()) {
            when (val res = backendClient.fetchBackupMetadata()) {
                is RemoteResult.Success -> {
                    val meta = res.data
                    if (meta != null) {
                        val isNewDeviceOrAccount = prefs.lastBackedUpUserId != userId
                        _uiState.update {
                            it.copy(
                                lastRemoteUpdatedAtIso = meta.updatedAtIso,
                                lastRemoteTotalBytes = meta.totalBytes,
                                lastRemoteSessionsCount = meta.sessionsCount,
                                lastRemoteMediaCount = meta.mediaCount,
                                remoteBackupAvailableToRestore = isNewDeviceOrAccount,
                            )
                        }
                        if (isNewDeviceOrAccount) return
                    }
                }
                is RemoteResult.Error -> return
            }
        }
        triggerAutoBackupOnAppOpen()
    }

    fun dismissRemoteRestorePrompt() {
        _uiState.update { it.copy(remoteBackupAvailableToRestore = false) }
    }

    fun resetUiState() {
        _uiState.value = CloudBackupUiState()
    }

    suspend fun refreshRemoteSummary() {
        if (preferencesStore.getSession() == null || !networkStatus.isOnline()) return
        when (val res = backendClient.fetchBackupMetadata()) {
            is RemoteResult.Success -> {
                val meta = res.data
                if (meta != null) {
                    _uiState.update {
                        it.copy(
                            lastRemoteUpdatedAtIso = meta.updatedAtIso,
                            lastRemoteTotalBytes = meta.totalBytes,
                            lastRemoteSessionsCount = meta.sessionsCount,
                            lastRemoteMediaCount = meta.mediaCount,
                        )
                    }
                }
            }
            is RemoteResult.Error -> Unit
        }
    }

    private suspend fun runAutomaticIfEligible(
        reasonLabel: String,
        allowScheduleRetry: Boolean = true,
    ): Boolean {
        val session = preferencesStore.getSession() ?: return true
        val prefs = preferencesStore.getPreferences()

        if (!networkStatus.isOnValidatedWifi()) {
            val hasPending = prefs.localDataRevision != prefs.lastBackedUpRevision ||
                prefs.lastBackedUpUserId != session.userId
            if (allowScheduleRetry && hasPending) {
                onScheduleBackgroundSync()
            }
            return true
        }

        // Proteção contra sobrescrita ao entrar em um aparelho novo ou trocar de conta
        if (prefs.lastBackedUpUserId != session.userId) {
            when (val remoteMetaRes = backendClient.fetchBackupMetadata()) {
                is RemoteResult.Error -> {
                    if (allowScheduleRetry) onScheduleBackgroundSync()
                    return false
                }
                is RemoteResult.Success -> {
                    val meta = remoteMetaRes.data
                    if (meta != null) {
                        _uiState.update {
                            it.copy(
                                lastRemoteUpdatedAtIso = meta.updatedAtIso,
                                lastRemoteTotalBytes = meta.totalBytes,
                                lastRemoteSessionsCount = meta.sessionsCount,
                                lastRemoteMediaCount = meta.mediaCount,
                                remoteBackupAvailableToRestore = true,
                            )
                        }
                        return true
                    }
                    if (prefs.localDataRevision == 0L) return true
                }
            }
        }

        val hasPendingChanges = prefs.localDataRevision != prefs.lastBackedUpRevision ||
            prefs.lastBackedUpUserId != session.userId
        if (!hasPendingChanges) return true
        val res = executeBackupInternal(requireWifiOnly = true, triggerLabel = reasonLabel)
        if (res.isFailure && allowScheduleRetry) {
            onScheduleBackgroundSync()
        }
        return res.isSuccess
    }

    suspend fun runManualBackup(): Result<BackupRestoreSummary> {
        return executeBackupInternal(requireWifiOnly = false, triggerLabel = "manual")
    }

    private suspend fun executeBackupInternal(
        requireWifiOnly: Boolean,
        triggerLabel: String,
    ): Result<BackupRestoreSummary> = mutex.withLock {
        val session = preferencesStore.getSession()
            ?: return Result.failure(IllegalStateException("Faça login na conta Abacatudo para usar o backup na nuvem."))

        if (!networkStatus.isOnline()) {
            val msg = "Sem conexão com a internet para backup."
            if (!requireWifiOnly) _uiState.update { it.copy(errorMessage = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        if (requireWifiOnly && !networkStatus.isOnValidatedWifi()) {
            return Result.failure(IllegalStateException("Wi-Fi não disponível para backup automático."))
        }

        val prefsBefore = preferencesStore.getPreferences()
        _uiState.update { it.copy(isRunning = true, errorMessage = null, statusMessage = "Preparando backup ($triggerLabel)...") }

        return try {
            val snapshot = zipBackupManager.buildBackupSnapshot(
                includeVideos = true,
                maxCloudObjectBytes = LocalMediaStore.MAX_CLOUD_MEDIA_BYTES,
                includeWorkouts = true,
                includeCheckins = true,
                includeBodyEvolution = true,
            )

            // Se não trocou de usuário e o hash completo do manifesto é idêntico ao último enviado, evita reupload
            if (prefsBefore.lastBackedUpUserId == session.userId &&
                prefsBefore.lastBackedUpManifestSha256 == snapshot.manifestSha256
            ) {
                preferencesStore.markCloudBackupCompleted(
                    revision = prefsBefore.localDataRevision,
                    manifestSha256 = snapshot.manifestSha256,
                    updatedAtIso = snapshot.manifest.exportedAtIso,
                    totalBytes = snapshot.manifest.totalMediaBytes + snapshot.dataJsonBytes.size,
                    userId = session.userId,
                )
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        statusMessage = "Backup na nuvem já está atualizado.",
                        skippedLargeOrVideoCount = snapshot.skippedMediaCount,
                        remoteBackupAvailableToRestore = false,
                    )
                }
                return Result.success(
                    BackupRestoreSummary(
                        sessionsCount = snapshot.manifest.sessionsCount,
                        templatesCount = snapshot.manifest.templatesCount,
                        mediaFilesCount = snapshot.mediaFiles.size,
                    ),
                )
            }

            val remoteOldHashes = fetchExistingRemoteMediaHashes(session.userId)
            val uid = session.userId

            // Upload incremental de mídias alteradas/novas
            snapshot.mediaFiles.forEach { (entry, file) ->
                val remoteSha = remoteOldHashes[entry.relativePath]
                if (remoteSha != null && remoteSha.equals(entry.sha256, ignoreCase = true)) {
                    return@forEach
                }
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                when (val up = backendClient.uploadBackupObject("$uid/${entry.relativePath}", bytes, entry.contentType)) {
                    is RemoteResult.Error -> {
                        _uiState.update { it.copy(isRunning = false, errorMessage = up.messagePtBr) }
                        return Result.failure(IllegalStateException(up.messagePtBr))
                    }
                    is RemoteResult.Success -> Unit
                }
            }

            when (val upData = backendClient.uploadBackupObject("$uid/data.json", snapshot.dataJsonBytes, "application/json")) {
                is RemoteResult.Error -> {
                    _uiState.update { it.copy(isRunning = false, errorMessage = upData.messagePtBr) }
                    return Result.failure(IllegalStateException(upData.messagePtBr))
                }
                is RemoteResult.Success -> Unit
            }

            when (val upManifest = backendClient.uploadBackupObject("$uid/manifest.json", snapshot.manifestBytes, "application/json")) {
                is RemoteResult.Error -> {
                    _uiState.update { it.copy(isRunning = false, errorMessage = upManifest.messagePtBr) }
                    return Result.failure(IllegalStateException(upManifest.messagePtBr))
                }
                is RemoteResult.Success -> Unit
            }

            val totalBytes = snapshot.manifest.totalMediaBytes + snapshot.dataJsonBytes.size + snapshot.manifestBytes.size
            val metaRes = backendClient.upsertBackupMetadata(
                schemaVersion = snapshot.manifest.schemaVersion,
                sessionsCount = snapshot.manifest.sessionsCount,
                mediaCount = snapshot.mediaFiles.size,
                totalBytes = totalBytes,
                manifestSha256 = snapshot.manifestSha256,
            )

            val updatedAt = (metaRes as? RemoteResult.Success)?.data?.updatedAtIso ?: snapshot.manifest.exportedAtIso
            preferencesStore.markCloudBackupCompleted(
                revision = prefsBefore.localDataRevision,
                manifestSha256 = snapshot.manifestSha256,
                updatedAtIso = updatedAt,
                totalBytes = totalBytes,
                userId = session.userId,
            )

            _uiState.update {
                it.copy(
                    isRunning = false,
                    statusMessage = "Backup na nuvem concluído!",
                    errorMessage = if (metaRes is RemoteResult.Error && metaRes.kind == RemoteErrorKind.NOT_FOUND) {
                        "Arquivos enviados; aplique a migration fit_user_backups para registrar histórico."
                    } else {
                        null
                    },
                    lastRemoteUpdatedAtIso = updatedAt,
                    lastRemoteTotalBytes = totalBytes,
                    lastRemoteSessionsCount = snapshot.manifest.sessionsCount,
                    lastRemoteMediaCount = snapshot.mediaFiles.size,
                    skippedLargeOrVideoCount = snapshot.skippedMediaCount,
                    remoteBackupAvailableToRestore = false,
                )
            }

            Result.success(
                BackupRestoreSummary(
                    sessionsCount = snapshot.manifest.sessionsCount,
                    templatesCount = snapshot.manifest.templatesCount,
                    mediaFilesCount = snapshot.mediaFiles.size,
                ),
            )
        } catch (t: Throwable) {
            val msg = t.message ?: "Erro ao enviar backup para a nuvem."
            _uiState.update { it.copy(isRunning = false, errorMessage = msg) }
            Result.failure(t)
        }
    }

    suspend fun restoreFromCloud(): Result<BackupRestoreSummary> = mutex.withLock {
        val session = preferencesStore.getSession()
            ?: return Result.failure(IllegalStateException("Faça login na conta Abacatudo para restaurar da nuvem."))
        if (!networkStatus.isOnline()) {
            val msg = "Sem internet para restaurar o backup."
            _uiState.update { it.copy(errorMessage = msg) }
            return Result.failure(IllegalStateException(msg))
        }

        _uiState.update { it.copy(isRunning = true, errorMessage = null, statusMessage = "Baixando backup da nuvem...") }
        val uid = session.userId
        val stagingDir = File(cacheRootDir, "cloud_restore_${UUID.randomUUID()}").apply { mkdirs() }
        val stagingCanonical = stagingDir.canonicalFile

        try {
            val manifestRes = backendClient.downloadBackupObject("$uid/manifest.json")
            if (manifestRes is RemoteResult.Error) {
                val msg = if (manifestRes.kind == RemoteErrorKind.NOT_FOUND) {
                    "Nenhum backup encontrado na nuvem para esta conta."
                } else {
                    manifestRes.messagePtBr
                }
                _uiState.update { it.copy(isRunning = false, errorMessage = msg) }
                return Result.failure(IllegalStateException(msg))
            }
            val manifestBytes = (manifestRes as RemoteResult.Success).data
            val manifest = json.decodeFromString(BackupManifestDto.serializer(), manifestBytes.toString(Charsets.UTF_8))

            val dataRes = backendClient.downloadBackupObject("$uid/data.json")
            if (dataRes is RemoteResult.Error) {
                _uiState.update { it.copy(isRunning = false, errorMessage = dataRes.messagePtBr) }
                return Result.failure(IllegalStateException(dataRes.messagePtBr))
            }
            val dataBytes = (dataRes as RemoteResult.Success).data
            val actualDataSha = LocalMediaStore.sha256HexBytes(dataBytes)
            if (!actualDataSha.equals(manifest.dataJsonSha256, ignoreCase = true)) {
                val msg = "Backup na nuvem corrompido: checksum de data.json inválido."
                _uiState.update { it.copy(isRunning = false, errorMessage = msg) }
                return Result.failure(IllegalStateException(msg))
            }

            manifest.mediaFiles.forEach { entry ->
                val cleanRel = entry.relativePath.replace('\\', '/').trimStart('/')
                val parts = cleanRel.split('/')
                if (parts.size != 2 || cleanRel.contains("..") || parts[0] !in LocalMediaStore.ALLOWED_FOLDERS) {
                    throw SecurityException("Caminho de mídia inválido no manifesto: $cleanRel")
                }

                var dlRes = backendClient.downloadBackupObject("$uid/$cleanRel")
                if (dlRes is RemoteResult.Error &&
                    dlRes.kind == RemoteErrorKind.NOT_FOUND &&
                    parts[0] == LocalMediaStore.FOLDER_CHECKINS
                ) {
                    // Fallback para bucket compartilhado checkin-photos/{userId}/{file}
                    dlRes = backendClient.downloadCheckinPhoto("$uid/${parts[1]}")
                }
                if (dlRes is RemoteResult.Error) {
                    _uiState.update { it.copy(isRunning = false, errorMessage = "Falha ao baixar ${parts[1]}: ${dlRes.messagePtBr}") }
                    return Result.failure(IllegalStateException(dlRes.messagePtBr))
                }
                val bytes = (dlRes as RemoteResult.Success).data
                val actualSha = LocalMediaStore.sha256HexBytes(bytes)
                if (!actualSha.equals(entry.sha256, ignoreCase = true)) {
                    val msg = "Integridade falhou para ${entry.relativePath}."
                    _uiState.update { it.copy(isRunning = false, errorMessage = msg) }
                    return Result.failure(IllegalStateException(msg))
                }

                val dest = File(stagingCanonical, cleanRel).canonicalFile
                if (dest.parentFile?.parentFile != stagingCanonical) {
                    throw SecurityException("Caminho fora do staging: $cleanRel")
                }
                dest.parentFile?.mkdirs()
                withContext(Dispatchers.IO) { dest.writeBytes(bytes) }
            }

            val payload = json.decodeFromString(BackupDataPayloadDto.serializer(), dataBytes.toString(Charsets.UTF_8))
            zipBackupManager.applyValidatedRestore(
                payload = payload,
                stagingMediaRoot = stagingCanonical,
                restoreWorkouts = manifest.includesWorkouts,
                restoreCheckins = manifest.includesCheckins,
                restoreBodyEvolution = manifest.includesBodyEvolution,
            )

            val latestPrefs = preferencesStore.getPreferences()
            val restoredTotalBytes = manifest.totalMediaBytes + dataBytes.size + manifestBytes.size
            preferencesStore.markCloudBackupCompleted(
                revision = latestPrefs.localDataRevision,
                manifestSha256 = LocalMediaStore.sha256HexBytes(manifestBytes),
                updatedAtIso = manifest.exportedAtIso,
                totalBytes = restoredTotalBytes,
                userId = uid,
            )

            _uiState.update {
                it.copy(
                    isRunning = false,
                    statusMessage = "Backup restaurado da nuvem com sucesso!",
                    errorMessage = null,
                    lastRemoteUpdatedAtIso = manifest.exportedAtIso,
                    lastRemoteTotalBytes = restoredTotalBytes,
                    lastRemoteSessionsCount = manifest.sessionsCount,
                    lastRemoteMediaCount = manifest.mediaFiles.size,
                    remoteBackupAvailableToRestore = false,
                )
            }
            Result.success(
                BackupRestoreSummary(
                    sessionsCount = payload.sessions.count { it.finishedAtEpochMs != null },
                    templatesCount = payload.templates.size,
                    mediaFilesCount = manifest.mediaFiles.size,
                ),
            )
        } catch (t: Throwable) {
            val msg = t.message ?: "Erro ao restaurar backup da nuvem."
            _uiState.update { it.copy(isRunning = false, errorMessage = msg) }
            Result.failure(t)
        } finally {
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private suspend fun fetchExistingRemoteMediaHashes(userId: String): Map<String, String> {
        val res = backendClient.downloadBackupObject("$userId/manifest.json")
        if (res !is RemoteResult.Success) return emptyMap()
        val oldManifest = runCatching {
            json.decodeFromString(BackupManifestDto.serializer(), res.data.toString(Charsets.UTF_8))
        }.getOrNull() ?: return emptyMap()
        return oldManifest.mediaFiles.associate { it.relativePath to it.sha256 }
    }
}
