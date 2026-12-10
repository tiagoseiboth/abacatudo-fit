package com.abacatudo.fit.data.remote

import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.SupabaseRuntimeConfig
import com.abacatudo.fit.data.local.normalizeSupabaseProjectUrl
import com.abacatudo.fit.domain.model.AbacatudoGroup
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

data class CheckinUploadOutcome(
    val checkinId: String,
    val usedLegacyFallback: Boolean = false,
)

data class CloudBackupMetadataRemote(
    val userId: String,
    val schemaVersion: Int,
    val sessionsCount: Int,
    val mediaCount: Int,
    val totalBytes: Long,
    val manifestSha256: String,
    val updatedAtIso: String,
)

data class FitAuthOutcome(
    val session: StoredSupabaseSession,
    val requiresEmailConfirmation: Boolean,
)

interface FitBackendClient {
    suspend fun signUp(email: String, password: String, displayName: String): RemoteResult<FitAuthOutcome>
    suspend fun signIn(email: String, password: String): RemoteResult<StoredSupabaseSession>
    suspend fun refreshSessionIfNeeded(minRemainingSec: Long = 600L): Boolean = true
    suspend fun sendPasswordRecovery(email: String): RemoteResult<Unit> = RemoteResult.Success(Unit)
    suspend fun resendSignupConfirmation(email: String): RemoteResult<Unit> = RemoteResult.Success(Unit)
    suspend fun signOut(): RemoteResult<Unit>
    suspend fun fetchMyGroups(): RemoteResult<List<AbacatudoGroup>>
    suspend fun uploadCheckinPhoto(storagePath: String, jpegBytes: ByteArray): RemoteResult<String>
    suspend fun downloadCheckinPhoto(storagePath: String): RemoteResult<ByteArray>
    suspend fun createWorkoutCheckin(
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
    ): RemoteResult<CheckinUploadOutcome>

    suspend fun fetchBackupMetadata(): RemoteResult<CloudBackupMetadataRemote?>
    suspend fun upsertBackupMetadata(
        schemaVersion: Int,
        sessionsCount: Int,
        mediaCount: Int,
        totalBytes: Long,
        manifestSha256: String,
    ): RemoteResult<CloudBackupMetadataRemote>
    suspend fun uploadBackupObject(storagePath: String, bytes: ByteArray, contentType: String): RemoteResult<Unit>
    suspend fun downloadBackupObject(storagePath: String): RemoteResult<ByteArray>
}

class SupabaseFitClient(
    private val configProvider: suspend () -> SupabaseRuntimeConfig,
    private val sessionProvider: suspend () -> StoredSupabaseSession?,
    private val onSessionUpdated: suspend (StoredSupabaseSession) -> Unit = {},
    private val onSessionExpired: suspend () -> Unit = {},
    private val isOnline: () -> Boolean = { true },
    private val okHttpClient: OkHttpClient = defaultClient(),
    private val json: Json = defaultJson(),
    private val requireHttps: Boolean = true,
    private val nowEpochSecProvider: () -> Long = { System.currentTimeMillis() / 1000L },
) : FitBackendClient {

    private val refreshMutex = Mutex()

    override suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): RemoteResult<FitAuthOutcome> {
        val config = validateConfig() ?: return notConfiguredError()
        if (!isOnline()) return offlineError()

        val cleanEmail = email.trim().lowercase()
        val cleanName = displayName.trim()
        val payload = buildJsonObject {
            put("email", cleanEmail)
            put("password", password)
            put("data", buildJsonObject { put("display_name", cleanName) })
        }.toString()

        val raw = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/signup")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .build()
            executeRaw(req)
        }
        return when (val r = raw.toResult()) {
            is RemoteResult.Error -> r
            is RemoteResult.Success -> {
                val root = runCatching { json.decodeFromString<JsonObject>(r.data) }.getOrNull()
                    ?: return parseError()

                val accessToken = (root["access_token"] as? JsonPrimitive)?.content.orEmpty()
                val refreshToken = (root["refresh_token"] as? JsonPrimitive)?.content.orEmpty()
                val expiresIn = (root["expires_in"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 3600L
                val expiresAt = (root["expires_at"] as? JsonPrimitive)?.content?.toLongOrNull()
                    ?: (nowEpochSecProvider() + expiresIn)

                val userObj = (root["user"] as? JsonObject) ?: root
                val userId = (userObj["id"] as? JsonPrimitive)?.content.orEmpty()
                val userEmail = (userObj["email"] as? JsonPrimitive)?.content.orEmpty().ifBlank { cleanEmail }
                val metaObj = userObj["user_metadata"] as? JsonObject
                val metaName = (metaObj?.get("display_name") as? JsonPrimitive)?.content.orEmpty()
                val resolvedName = metaName.ifBlank { cleanName }

                if (accessToken.isNotBlank() && userId.isNotBlank()) {
                    val sess = StoredSupabaseSession(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAtEpochSec = expiresAt,
                        userId = userId,
                        email = userEmail,
                        displayName = resolvedName,
                    )
                    onSessionUpdated(sess)
                    if (cleanName.isNotBlank()) {
                        val profileBody = buildJsonObject { put("p_display_name", cleanName) }.toString()
                        withContext(Dispatchers.IO) {
                            val req = Request.Builder()
                                .url("${config.url}/rest/v1/rpc/ensure_my_profile")
                                .post(profileBody.toRequestBody(JSON_MEDIA_TYPE))
                                .header("apikey", config.anonKey)
                                .header("Authorization", "Bearer $accessToken")
                                .header("Content-Type", "application/json")
                                .build()
                            runCatching { okHttpClient.newCall(req).execute().close() }
                        }
                    }
                    RemoteResult.Success(FitAuthOutcome(sess, requiresEmailConfirmation = false))
                } else if (userId.isNotBlank()) {
                    RemoteResult.Success(
                        FitAuthOutcome(
                            session = StoredSupabaseSession(
                                accessToken = "",
                                refreshToken = "",
                                expiresAtEpochSec = 0L,
                                userId = userId,
                                email = userEmail,
                                displayName = resolvedName,
                            ),
                            requiresEmailConfirmation = true,
                        ),
                    )
                } else {
                    parseError()
                }
            }
        }
    }

    override suspend fun signIn(email: String, password: String): RemoteResult<StoredSupabaseSession> {
        val config = validateConfig() ?: return notConfiguredError()
        if (!isOnline()) return offlineError()

        val cleanEmail = email.trim().lowercase()
        val payload = buildJsonObject {
            put("email", cleanEmail)
            put("password", password)
        }.toString()

        val raw = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/token?grant_type=password")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .build()
            executeRaw(req)
        }
        return when (val r = raw.toResult()) {
            is RemoteResult.Error -> r
            is RemoteResult.Success -> {
                val dto = decodeDto<SupabaseAuthTokenDto>(r.data) ?: return parseError()
                val access = dto.accessToken?.takeIf { it.isNotBlank() } ?: return parseError()
                val refresh = dto.refreshToken?.takeIf { it.isNotBlank() } ?: return parseError()
                val uid = dto.user?.id?.takeIf { it.isNotBlank() } ?: return parseError()
                val metaName = (dto.user.userMetadata?.get("display_name") as? JsonPrimitive)?.content.orEmpty()
                val sess = StoredSupabaseSession(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtEpochSec = dto.expiresAt ?: (nowEpochSecProvider() + (dto.expiresIn ?: 3600L)),
                    userId = uid,
                    email = dto.user.email.orEmpty().ifBlank { cleanEmail },
                    displayName = metaName,
                )
                onSessionUpdated(sess)
                RemoteResult.Success(sess)
            }
        }
    }

    override suspend fun refreshSessionIfNeeded(minRemainingSec: Long): Boolean {
        val config = validateConfig() ?: return false
        val session = sessionProvider() ?: return false
        if (!isOnline()) return false
        if (session.expiresAtEpochSec - nowEpochSecProvider() > minRemainingSec) {
            return true
        }
        return refreshSession(config, session.accessToken) != null
    }

    override suspend fun sendPasswordRecovery(email: String): RemoteResult<Unit> {
        val config = validateConfig() ?: return notConfiguredError()
        if (!isOnline()) return offlineError()

        val payload = buildJsonObject {
            put("email", email.trim().lowercase())
        }.toString()

        val raw = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/recover")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .build()
            executeRaw(req)
        }
        return when (val r = raw.toResult()) {
            is RemoteResult.Error -> r
            is RemoteResult.Success -> RemoteResult.Success(Unit)
        }
    }

    override suspend fun resendSignupConfirmation(email: String): RemoteResult<Unit> {
        val config = validateConfig() ?: return notConfiguredError()
        if (!isOnline()) return offlineError()

        val payload = buildJsonObject {
            put("type", "signup")
            put("email", email.trim().lowercase())
        }.toString()

        val raw = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/resend")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .build()
            executeRaw(req)
        }
        return when (val r = raw.toResult()) {
            is RemoteResult.Error -> r
            is RemoteResult.Success -> RemoteResult.Success(Unit)
        }
    }

    override suspend fun signOut(): RemoteResult<Unit> {
        val config = validateConfig() ?: return RemoteResult.Success(Unit)
        val session = sessionProvider() ?: return RemoteResult.Success(Unit)
        if (!isOnline()) return RemoteResult.Success(Unit)

        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/logout")
                .post(ByteArray(0).toRequestBody(null))
                .header("apikey", config.anonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .build()
            runCatching { okHttpClient.newCall(req).execute().close() }
        }
        return RemoteResult.Success(Unit)
    }

    override suspend fun fetchMyGroups(): RemoteResult<List<AbacatudoGroup>> {
        val groupsRes = executeAuthenticatedGet("/rest/v1/groups?select=id,name,icon_key&order=name.asc")
        if (groupsRes is RemoteResult.Error) return groupsRes
        val membersRes = executeAuthenticatedGet("/rest/v1/group_members?select=group_id")
        val memberCounts = if (membersRes is RemoteResult.Success) {
            decodeDto<List<GroupMemberMiniDto>>(membersRes.data)
                ?.groupingBy { it.groupId }
                ?.eachCount()
                .orEmpty()
        } else {
            emptyMap()
        }
        val rows = decodeDto<List<GroupRowDto>>((groupsRes as RemoteResult.Success).data) ?: return parseError()
        return RemoteResult.Success(
            rows.map { g ->
                AbacatudoGroup(
                    id = g.id,
                    name = g.name,
                    iconKey = g.iconKey,
                    memberCount = (memberCounts[g.id] ?: 1).coerceAtLeast(1),
                )
            },
        )
    }

    override suspend fun uploadCheckinPhoto(storagePath: String, jpegBytes: ByteArray): RemoteResult<String> {
        val clean = storagePath.trimStart('/')
        val res = executeAuthenticatedBinary(
            method = "POST",
            path = "/storage/v1/object/checkin-photos/$clean",
            bytes = jpegBytes,
            contentType = "image/jpeg",
            extraHeaders = mapOf("x-upsert" to "true"),
        )
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> RemoteResult.Success(clean)
        }
    }

    override suspend fun downloadCheckinPhoto(storagePath: String): RemoteResult<ByteArray> {
        val clean = storagePath.trimStart('/')
        return executeAuthenticatedGetBytes("/storage/v1/object/checkin-photos/$clean")
    }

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
    ): RemoteResult<CheckinUploadOutcome> {
        val detailsJsonElem = workoutDetails?.let {
            json.encodeToJsonElement(SharedWorkoutDetails.serializer(), it)
        } ?: JsonNull

        val body11 = buildJsonObject {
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
                buildJsonArray { groupIds.distinct().forEach { add(JsonPrimitive(it)) } },
            )
            put("p_workout_details", detailsJsonElem)
        }.toString()

        val res = executeAuthenticatedPost("/rest/v1/rpc/create_workout_checkin", body11)
        if (res is RemoteResult.Success) {
            return RemoteResult.Success(CheckinUploadOutcome(checkinId = id, usedLegacyFallback = false))
        }
        val err = res as RemoteResult.Error
        if (err.kind == RemoteErrorKind.NOT_FOUND) {
            // Fallback caso a migration 20261210120000 ainda não esteja aplicada no Supabase
            val body10 = buildJsonObject {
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
                    buildJsonArray { groupIds.distinct().forEach { add(JsonPrimitive(it)) } },
                )
            }.toString()
            val legacyRes = executeAuthenticatedPost("/rest/v1/rpc/create_workout_checkin", body10)
            if (legacyRes is RemoteResult.Success) {
                return RemoteResult.Success(CheckinUploadOutcome(checkinId = id, usedLegacyFallback = true))
            }
            return legacyRes as RemoteResult.Error
        }
        return err
    }

    override suspend fun fetchBackupMetadata(): RemoteResult<CloudBackupMetadataRemote?> {
        val session = sessionProvider() ?: return unauthorizedError()
        val res = executeAuthenticatedGet("/rest/v1/fit_user_backups?user_id=eq.${session.userId}&select=*")
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> {
                val list = decodeDto<List<FitUserBackupRowDto>>(res.data) ?: return parseError()
                RemoteResult.Success(list.firstOrNull()?.toDomain())
            }
        }
    }

    override suspend fun upsertBackupMetadata(
        schemaVersion: Int,
        sessionsCount: Int,
        mediaCount: Int,
        totalBytes: Long,
        manifestSha256: String,
    ): RemoteResult<CloudBackupMetadataRemote> {
        val body = buildJsonObject {
            put("p_schema_version", schemaVersion)
            put("p_sessions_count", sessionsCount)
            put("p_media_count", mediaCount)
            put("p_total_bytes", totalBytes)
            put("p_manifest_sha256", manifestSha256)
        }.toString()
        val res = executeAuthenticatedPost("/rest/v1/rpc/upsert_fit_user_backup_manifest", body)
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> {
                val dto = decodeDto<FitUserBackupRowDto>(res.data) ?: return parseError()
                RemoteResult.Success(dto.toDomain())
            }
        }
    }

    override suspend fun uploadBackupObject(
        storagePath: String,
        bytes: ByteArray,
        contentType: String,
    ): RemoteResult<Unit> {
        val clean = storagePath.trimStart('/')
        val res = executeAuthenticatedBinary(
            method = "POST",
            path = "/storage/v1/object/fit-user-backups/$clean",
            bytes = bytes,
            contentType = contentType,
            extraHeaders = mapOf("x-upsert" to "true"),
        )
        return when (res) {
            is RemoteResult.Error -> res
            is RemoteResult.Success -> RemoteResult.Success(Unit)
        }
    }

    override suspend fun downloadBackupObject(storagePath: String): RemoteResult<ByteArray> {
        val clean = storagePath.trimStart('/')
        return executeAuthenticatedGetBytes("/storage/v1/object/fit-user-backups/$clean")
    }

    internal suspend fun authenticatedGetRaw(path: String): RawHttpResponse =
        executeAuthenticatedRaw { config, token ->
            Request.Builder()
                .url("${config.url}$path")
                .get()
                .header("apikey", config.anonKey)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
        }

    internal suspend fun authenticatedPostRaw(path: String, bodyJson: String): RawHttpResponse =
        executeAuthenticatedRaw { config, token ->
            Request.Builder()
                .url("${config.url}$path")
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .build()
        }

    internal suspend fun authenticatedDeleteRaw(path: String): RawHttpResponse =
        executeAuthenticatedRaw { config, token ->
            Request.Builder()
                .url("${config.url}$path")
                .delete()
                .header("apikey", config.anonKey)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
        }

    internal suspend fun authenticatedBinary(
        method: String,
        path: String,
        bytes: ByteArray,
        contentType: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): RemoteResult<String> = executeAuthenticatedBinary(method, path, bytes, contentType, extraHeaders)

    internal suspend fun authenticatedGetBytes(path: String): RemoteResult<ByteArray> =
        executeAuthenticatedGetBytes(path)

    private suspend fun executeAuthenticatedGet(path: String): RemoteResult<String> =
        authenticatedGetRaw(path).toResult()

    private suspend fun executeAuthenticatedPost(path: String, bodyJson: String): RemoteResult<String> =
        authenticatedPostRaw(path, bodyJson).toResult()

    private suspend fun executeAuthenticatedBinary(
        method: String,
        path: String,
        bytes: ByteArray,
        contentType: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): RemoteResult<String> = executeAuthenticatedWithRefresh { config, token ->
        val builder = Request.Builder()
            .url("${config.url}$path")
            .header("apikey", config.anonKey)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", contentType)
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        val body = bytes.toRequestBody(contentType.toMediaType())
        if (method == "PUT") builder.put(body) else builder.post(body)
        builder.build()
    }

    private suspend fun executeAuthenticatedGetBytes(path: String): RemoteResult<ByteArray> {
        val config = validateConfig() ?: return notConfiguredError()
        val session = sessionProvider() ?: return unauthorizedError()
        if (!isOnline()) return offlineError()

        fun buildReq(token: String) = Request.Builder()
            .url("${config.url}$path")
            .get()
            .header("apikey", config.anonKey)
            .header("Authorization", "Bearer $token")
            .build()

        val first = withContext(Dispatchers.IO) { executeRawBytes(buildReq(session.accessToken)) }
        return when (first) {
            is BytesOutcome.Success -> RemoteResult.Success(first.bytes)
            is BytesOutcome.Error -> first.error
            is BytesOutcome.Unauthorized -> {
                val refreshed = refreshSession(config, session.accessToken)
                    ?: return unauthorizedError()
                when (val retry = withContext(Dispatchers.IO) { executeRawBytes(buildReq(refreshed.accessToken)) }) {
                    is BytesOutcome.Success -> RemoteResult.Success(retry.bytes)
                    is BytesOutcome.Error -> retry.error
                    is BytesOutcome.Unauthorized -> {
                        onSessionExpired()
                        unauthorizedError()
                    }
                }
            }
        }
    }

    private suspend fun executeAuthenticatedWithRefresh(
        buildRequest: (SupabaseRuntimeConfig, String) -> Request,
    ): RemoteResult<String> = executeAuthenticatedRaw(buildRequest).toResult()

    private suspend fun executeAuthenticatedRaw(
        buildRequest: (SupabaseRuntimeConfig, String) -> Request,
    ): RawHttpResponse {
        val config = validateConfig() ?: return RawHttpResponse(0, "", notConfiguredError())
        val session = sessionProvider() ?: return RawHttpResponse(0, "", unauthorizedError())
        if (!isOnline()) return RawHttpResponse(0, "", offlineError())

        val first = withContext(Dispatchers.IO) { executeRaw(buildRequest(config, session.accessToken)) }
        if (first.error != null || first.httpCode != 401) return first

        val refreshed = refreshSession(config, session.accessToken) ?: return RawHttpResponse(401, first.body, unauthorizedError())
        val retry = withContext(Dispatchers.IO) { executeRaw(buildRequest(config, refreshed.accessToken)) }
        if (retry.error == null && retry.httpCode == 401) {
            onSessionExpired()
            return RawHttpResponse(401, retry.body, unauthorizedError())
        }
        return retry
    }

    private suspend fun refreshSession(
        config: SupabaseRuntimeConfig,
        failedToken: String,
    ): StoredSupabaseSession? = refreshMutex.withLock {
        val latest = sessionProvider() ?: return null
        if (latest.accessToken != failedToken && latest.accessToken.isNotBlank()) {
            return latest
        }
        val payload = buildJsonObject { put("refresh_token", latest.refreshToken) }.toString()
        val raw = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/token?grant_type=refresh_token")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .build()
            executeRaw(req)
        }
        val result = raw.toResult()
        if (result !is RemoteResult.Success) {
            if (raw.httpCode in 400..401) onSessionExpired()
            return null
        }
        val dto = decodeDto<SupabaseAuthTokenDto>(result.data) ?: return null
        val access = dto.accessToken?.takeIf { it.isNotBlank() } ?: return null
        val refresh = dto.refreshToken?.takeIf { it.isNotBlank() } ?: latest.refreshToken
        val metaName = (dto.user?.userMetadata?.get("display_name") as? JsonPrimitive)?.content.orEmpty()
        val updated = StoredSupabaseSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = dto.expiresAt ?: (nowEpochSecProvider() + (dto.expiresIn ?: 3600L)),
            userId = dto.user?.id ?: latest.userId,
            email = dto.user?.email ?: latest.email,
            displayName = metaName.ifBlank { latest.displayName },
        )
        onSessionUpdated(updated)
        return updated
    }

    private suspend fun validateConfig(): SupabaseRuntimeConfig? {
        val cfg = configProvider()
        val normalizedUrl = normalizeSupabaseProjectUrl(cfg.url)
        val parsed = normalizedUrl.toHttpUrlOrNull() ?: return null
        if (requireHttps && !parsed.isHttps) return null
        if (cfg.anonKey.isBlank()) return null
        return SupabaseRuntimeConfig(normalizedUrl, cfg.anonKey.trim())
    }

    private fun executeRaw(request: Request): RawHttpResponse {
        return try {
            okHttpClient.newCall(request).execute().use { resp ->
                RawHttpResponse(resp.code, resp.body.string(), null)
            }
        } catch (_: SocketTimeoutException) {
            RawHttpResponse(0, "", RemoteResult.Error(RemoteErrorKind.TIMEOUT, "Tempo esgotado na conexão com o Supabase."))
        } catch (_: InterruptedIOException) {
            RawHttpResponse(0, "", RemoteResult.Error(RemoteErrorKind.TIMEOUT, "Conexão interrompida por tempo esgotado."))
        } catch (_: IOException) {
            RawHttpResponse(0, "", RemoteResult.Error(RemoteErrorKind.NETWORK_ERROR, "Falha de rede ao comunicar com o servidor."))
        }
    }

    private fun executeRawBytes(request: Request): BytesOutcome {
        return try {
            okHttpClient.newCall(request).execute().use { resp ->
                when {
                    resp.code == 401 -> BytesOutcome.Unauthorized
                    resp.isSuccessful -> BytesOutcome.Success(resp.body.bytes())
                    else -> BytesOutcome.Error(mapHttpError(resp.code, runCatching { resp.body.string() }.getOrDefault("")))
                }
            }
        } catch (_: SocketTimeoutException) {
            BytesOutcome.Error(RemoteResult.Error(RemoteErrorKind.TIMEOUT, "Tempo esgotado ao baixar arquivo."))
        } catch (_: InterruptedIOException) {
            BytesOutcome.Error(RemoteResult.Error(RemoteErrorKind.TIMEOUT, "Download interrompido por tempo esgotado."))
        } catch (_: IOException) {
            BytesOutcome.Error(RemoteResult.Error(RemoteErrorKind.NETWORK_ERROR, "Falha de rede durante o download."))
        }
    }

    private fun mapHttpError(code: Int, body: String): RemoteResult.Error {
        val upper = body.uppercase()
        return when {
            upper.contains("USER_ALREADY_REGISTERED") || upper.contains("EMAIL_EXISTS") ->
                RemoteResult.Error(RemoteErrorKind.FORBIDDEN, "Este e-mail já está cadastrado. Toque em Entrar para acessar sua conta.")
            upper.contains("EMAIL_NOT_CONFIRMED") ->
                RemoteResult.Error(RemoteErrorKind.UNAUTHORIZED, "Confirme seu e-mail pelo link enviado antes de entrar.")
            upper.contains("WEAK_PASSWORD") || upper.contains("PASSWORD_SHOULD_BE") ->
                RemoteResult.Error(RemoteErrorKind.PARSE_ERROR, "A senha precisa ter pelo menos 6 caracteres.")
            upper.contains("INVALID_EMAIL") || upper.contains("UNABLE_TO_VALIDATE_EMAIL") ->
                RemoteResult.Error(RemoteErrorKind.PARSE_ERROR, "Informe um endereço de e-mail válido.")
            upper.contains("SIGNUP_DISABLED") ->
                RemoteResult.Error(RemoteErrorKind.FORBIDDEN, "O cadastro de novas contas está desativado no servidor.")
            code == 429 || upper.contains("OVER_EMAIL_SEND_RATE_LIMIT") || upper.contains("RATE_LIMIT") ->
                RemoteResult.Error(RemoteErrorKind.NETWORK_ERROR, "Muitas tentativas seguidas. Aguarde alguns instantes e tente novamente.")
            code == 401 -> unauthorizedError()
            code == 403 -> RemoteResult.Error(RemoteErrorKind.FORBIDDEN, "Acesso negado para esta operação.")
            code == 404 || upper.contains("PGRST202") || upper.contains("PGRST205") || upper.contains("OBJECT_NOT_FOUND") ->
                RemoteResult.Error(RemoteErrorKind.NOT_FOUND, "Recurso ou migration ainda não disponível no servidor.")
            upper.contains("INVALID_LOGIN_CREDENTIALS") ->
                RemoteResult.Error(RemoteErrorKind.UNAUTHORIZED, "E-mail ou senha inválidos.")
            code in 500..599 -> RemoteResult.Error(RemoteErrorKind.SERVER_ERROR, "Erro interno no servidor (HTTP $code).")
            else -> RemoteResult.Error(RemoteErrorKind.NETWORK_ERROR, "Erro na requisição (HTTP $code).")
        }
    }

    private inline fun <reified T> decodeDto(raw: String): T? =
        runCatching { json.decodeFromString<T>(raw) }.getOrNull()

    private fun notConfiguredError() = RemoteResult.Error(RemoteErrorKind.PARSE_ERROR, "Supabase não configurado.")
    private fun unauthorizedError() = RemoteResult.Error(RemoteErrorKind.UNAUTHORIZED, "Faça login novamente na conta Abacatudo.")
    private fun offlineError() = RemoteResult.Error(RemoteErrorKind.OFFLINE, "Sem internet no momento.")
    private fun parseError() = RemoteResult.Error(RemoteErrorKind.PARSE_ERROR, "Resposta inesperada do servidor.")

    internal data class RawHttpResponse(val httpCode: Int, val body: String, val error: RemoteResult.Error?)

    private fun RawHttpResponse.toResult(): RemoteResult<String> {
        if (error != null) return error
        return if (httpCode in 200..299) RemoteResult.Success(body) else mapHttpError(httpCode, body)
    }

    private sealed interface BytesOutcome {
        data class Success(val bytes: ByteArray) : BytesOutcome
        data class Error(val error: RemoteResult.Error) : BytesOutcome
        data object Unauthorized : BytesOutcome
    }

    @Serializable
    private data class SupabaseAuthTokenDto(
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Long? = null,
        @SerialName("expires_at") val expiresAt: Long? = null,
        val user: SupabaseAuthUserDto? = null,
    )

    @Serializable
    private data class SupabaseAuthUserDto(
        val id: String? = null,
        val email: String? = null,
        @SerialName("user_metadata") val userMetadata: JsonObject? = null,
    )

    @Serializable
    private data class GroupRowDto(
        val id: String,
        val name: String,
        @SerialName("icon_key") val iconKey: String = "fitness",
    )

    @Serializable
    private data class GroupMemberMiniDto(
        @SerialName("group_id") val groupId: String,
    )

    @Serializable
    private data class FitUserBackupRowDto(
        @SerialName("user_id") val userId: String,
        @SerialName("schema_version") val schemaVersion: Int = 1,
        @SerialName("sessions_count") val sessionsCount: Int = 0,
        @SerialName("media_count") val mediaCount: Int = 0,
        @SerialName("total_bytes") val totalBytes: Long = 0L,
        @SerialName("manifest_sha256") val manifestSha256: String,
        @SerialName("updated_at") val updatedAt: String = "",
    ) {
        fun toDomain() = CloudBackupMetadataRemote(
            userId = userId,
            schemaVersion = schemaVersion,
            sessionsCount = sessionsCount,
            mediaCount = mediaCount,
            totalBytes = totalBytes,
            manifestSha256 = manifestSha256,
            updatedAtIso = updatedAt,
        )
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }
}
