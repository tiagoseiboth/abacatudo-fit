package com.abacatudo.fit.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.abacatudo.fit.BuildConfig
import com.abacatudo.fit.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.fitDataStore: DataStore<Preferences> by preferencesDataStore(name = "abacatudo_fit_settings")

data class StoredSupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String,
    val displayName: String = "",
)

data class SupabaseRuntimeConfig(
    val url: String,
    val anonKey: String,
)

data class FitPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultRestSec: Int = 90,
    val autoStartRestTimer: Boolean = true,
    val restSoundEnabled: Boolean = true,
    val restVibrationEnabled: Boolean = true,
    val showRpeColumnDefault: Boolean = false,
    val keepScreenOnDuringWorkout: Boolean = true,
    val quickWeightStepKg: Double = 2.5,
    val includeVideosInCloudBackup: Boolean = true,
    val autoBackupWifiEnabled: Boolean = true,
    val backupWorkoutsEnabled: Boolean = true,
    val backupCheckinsEnabled: Boolean = true,
    val backupBodyEvolutionEnabled: Boolean = true,
    val localZipBackupEnabled: Boolean = false,
    val weeklyWorkoutGoal: Int = 4,
    val sessionNeedsReauth: Boolean = false,
    val localDataRevision: Long = 0L,
    val lastBackedUpRevision: Long = -1L,
    val lastBackedUpManifestSha256: String? = null,
    val lastBackedUpAtIso: String? = null,
    val lastBackedUpTotalBytes: Long = 0L,
    val lastBackedUpUserId: String? = null,
)

data class PersistedRestTimerState(
    val endEpochMs: Long = 0L,
    val totalSec: Int = 0,
    val exerciseName: String = "",
)

interface FitPreferencesStore {
    val preferencesFlow: Flow<FitPreferences>
    val sessionFlow: Flow<StoredSupabaseSession?>
    val timerFlow: Flow<PersistedRestTimerState>

    suspend fun getPreferences(): FitPreferences
    suspend fun getSession(): StoredSupabaseSession?
    suspend fun getRuntimeConfig(): SupabaseRuntimeConfig

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDefaultRestSec(seconds: Int)
    suspend fun setAutoStartRestTimer(enabled: Boolean)
    suspend fun setRestSoundEnabled(enabled: Boolean)
    suspend fun setRestVibrationEnabled(enabled: Boolean)
    suspend fun setShowRpeColumnDefault(show: Boolean)
    suspend fun setKeepScreenOnDuringWorkout(enabled: Boolean)
    suspend fun setQuickWeightStepKg(stepKg: Double)
    suspend fun setIncludeVideosInCloudBackup(include: Boolean)
    suspend fun setAutoBackupWifiEnabled(enabled: Boolean)
    suspend fun setBackupWorkoutsEnabled(enabled: Boolean)
    suspend fun setBackupCheckinsEnabled(enabled: Boolean)
    suspend fun setBackupBodyEvolutionEnabled(enabled: Boolean)
    suspend fun setLocalZipBackupEnabled(enabled: Boolean)
    suspend fun setWeeklyWorkoutGoal(daysPerWeek: Int)
    suspend fun setSessionNeedsReauth(needsReauth: Boolean)
    suspend fun resetCloudBackupTracking(resetRevision: Boolean = false)
    suspend fun bumpLocalDataRevision(): Long
    suspend fun markCloudBackupCompleted(
        revision: Long,
        manifestSha256: String,
        updatedAtIso: String,
        totalBytes: Long,
        userId: String,
    )
    suspend fun restoreBackupPreferences(
        defaultRestSec: Int,
        autoStartRestTimer: Boolean,
        restSoundEnabled: Boolean,
        restVibrationEnabled: Boolean,
        showRpeColumnDefault: Boolean,
        includeVideosInCloudBackup: Boolean,
        themeMode: ThemeMode,
        autoBackupWifiEnabled: Boolean = true,
        backupWorkoutsEnabled: Boolean = true,
        backupCheckinsEnabled: Boolean = true,
        backupBodyEvolutionEnabled: Boolean = true,
        weeklyWorkoutGoal: Int = 4,
        keepScreenOnDuringWorkout: Boolean = true,
        quickWeightStepKg: Double = 2.5,
    )
    suspend fun saveSession(session: StoredSupabaseSession)
    suspend fun clearSession()
    suspend fun saveTimerState(endEpochMs: Long, totalSec: Int, exerciseName: String)
    suspend fun clearTimerState()
}

class FitSettingsDataStore(private val context: Context) : FitPreferencesStore {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_REST_SEC = intPreferencesKey("default_rest_sec")
        val AUTO_START_REST = booleanPreferencesKey("auto_start_rest")
        val REST_SOUND = booleanPreferencesKey("rest_sound")
        val REST_VIBRATION = booleanPreferencesKey("rest_vibration")
        val SHOW_RPE_DEFAULT = booleanPreferencesKey("show_rpe_default")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on_workout")
        val QUICK_WEIGHT_STEP_X10 = intPreferencesKey("quick_weight_step_x10")
        val INCLUDE_VIDEOS_BACKUP = booleanPreferencesKey("include_videos_cloud_backup")
        val AUTO_BACKUP_WIFI = booleanPreferencesKey("auto_backup_wifi")
        val BACKUP_WORKOUTS = booleanPreferencesKey("backup_workouts")
        val BACKUP_CHECKINS = booleanPreferencesKey("backup_checkins")
        val BACKUP_BODY_EVOLUTION = booleanPreferencesKey("backup_body_evolution")
        val LOCAL_ZIP_BACKUP_ENABLED = booleanPreferencesKey("local_zip_backup_enabled")
        val WEEKLY_WORKOUT_GOAL = intPreferencesKey("weekly_workout_goal")
        val SESSION_NEEDS_REAUTH = booleanPreferencesKey("sb_session_needs_reauth")
        val LOCAL_DATA_REVISION = longPreferencesKey("local_data_revision")
        val LAST_BACKED_UP_REVISION = longPreferencesKey("last_backed_up_revision")
        val LAST_BACKED_UP_SHA = stringPreferencesKey("last_backed_up_sha")
        val LAST_BACKED_UP_AT = stringPreferencesKey("last_backed_up_at")
        val LAST_BACKED_UP_BYTES = longPreferencesKey("last_backed_up_bytes")
        val LAST_BACKED_UP_USER = stringPreferencesKey("last_backed_up_user")

        val TIMER_END_MS = longPreferencesKey("timer_end_epoch_ms")
        val TIMER_TOTAL_SEC = intPreferencesKey("timer_total_sec")
        val TIMER_EXERCISE = stringPreferencesKey("timer_exercise_name")

        val SB_ACCESS_TOKEN = stringPreferencesKey("sb_access_token")
        val SB_REFRESH_TOKEN = stringPreferencesKey("sb_refresh_token")
        val SB_EXPIRES_AT = longPreferencesKey("sb_expires_at")
        val SB_USER_ID = stringPreferencesKey("sb_user_id")
        val SB_EMAIL = stringPreferencesKey("sb_email")
        val SB_DISPLAY_NAME = stringPreferencesKey("sb_display_name")
    }

    override val preferencesFlow: Flow<FitPreferences> = context.fitDataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    override val sessionFlow: Flow<StoredSupabaseSession?> = context.fitDataStore.data.map { prefs ->
        mapSession(prefs)
    }

    override val timerFlow: Flow<PersistedRestTimerState> = context.fitDataStore.data.map { prefs ->
        PersistedRestTimerState(
            endEpochMs = prefs[Keys.TIMER_END_MS] ?: 0L,
            totalSec = prefs[Keys.TIMER_TOTAL_SEC] ?: 0,
            exerciseName = prefs[Keys.TIMER_EXERCISE].orEmpty(),
        )
    }

    override suspend fun getPreferences(): FitPreferences =
        mapPreferences(context.fitDataStore.data.first())

    override suspend fun getSession(): StoredSupabaseSession? =
        mapSession(context.fitDataStore.data.first())

    override suspend fun getRuntimeConfig(): SupabaseRuntimeConfig =
        SupabaseRuntimeConfig(
            url = normalizeSupabaseProjectUrl(BuildConfig.SUPABASE_URL),
            anonKey = BuildConfig.SUPABASE_ANON_KEY.trim(),
        )

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.fitDataStore.edit { it[Keys.THEME_MODE] = mode.rawValue }
    }

    override suspend fun setDefaultRestSec(seconds: Int) {
        context.fitDataStore.edit {
            it[Keys.DEFAULT_REST_SEC] = seconds.coerceIn(10, 600)
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setAutoStartRestTimer(enabled: Boolean) {
        context.fitDataStore.edit { it[Keys.AUTO_START_REST] = enabled }
    }

    override suspend fun setRestSoundEnabled(enabled: Boolean) {
        context.fitDataStore.edit { it[Keys.REST_SOUND] = enabled }
    }

    override suspend fun setRestVibrationEnabled(enabled: Boolean) {
        context.fitDataStore.edit { it[Keys.REST_VIBRATION] = enabled }
    }

    override suspend fun setShowRpeColumnDefault(show: Boolean) {
        context.fitDataStore.edit { it[Keys.SHOW_RPE_DEFAULT] = show }
    }

    override suspend fun setKeepScreenOnDuringWorkout(enabled: Boolean) {
        context.fitDataStore.edit {
            it[Keys.KEEP_SCREEN_ON] = enabled
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setQuickWeightStepKg(stepKg: Double) {
        val safeX10 = (stepKg.coerceIn(0.5, 10.0) * 10.0).toInt()
        context.fitDataStore.edit {
            it[Keys.QUICK_WEIGHT_STEP_X10] = safeX10
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setIncludeVideosInCloudBackup(include: Boolean) {
        context.fitDataStore.edit {
            it[Keys.INCLUDE_VIDEOS_BACKUP] = include
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setAutoBackupWifiEnabled(enabled: Boolean) {
        context.fitDataStore.edit { it[Keys.AUTO_BACKUP_WIFI] = enabled }
    }

    override suspend fun setBackupWorkoutsEnabled(enabled: Boolean) {
        context.fitDataStore.edit {
            it[Keys.BACKUP_WORKOUTS] = enabled
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setBackupCheckinsEnabled(enabled: Boolean) {
        context.fitDataStore.edit {
            it[Keys.BACKUP_CHECKINS] = enabled
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setBackupBodyEvolutionEnabled(enabled: Boolean) {
        context.fitDataStore.edit {
            it[Keys.BACKUP_BODY_EVOLUTION] = enabled
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setLocalZipBackupEnabled(enabled: Boolean) {
        context.fitDataStore.edit { it[Keys.LOCAL_ZIP_BACKUP_ENABLED] = enabled }
    }

    override suspend fun setWeeklyWorkoutGoal(daysPerWeek: Int) {
        context.fitDataStore.edit {
            it[Keys.WEEKLY_WORKOUT_GOAL] = daysPerWeek.coerceIn(1, 7)
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun setSessionNeedsReauth(needsReauth: Boolean) {
        context.fitDataStore.edit { it[Keys.SESSION_NEEDS_REAUTH] = needsReauth }
    }

    override suspend fun resetCloudBackupTracking(resetRevision: Boolean) {
        context.fitDataStore.edit {
            it.remove(Keys.LAST_BACKED_UP_REVISION)
            it.remove(Keys.LAST_BACKED_UP_SHA)
            it.remove(Keys.LAST_BACKED_UP_AT)
            it.remove(Keys.LAST_BACKED_UP_BYTES)
            it.remove(Keys.LAST_BACKED_UP_USER)
            if (resetRevision) {
                it[Keys.LOCAL_DATA_REVISION] = 0L
            }
        }
    }

    override suspend fun bumpLocalDataRevision(): Long {
        var next = 0L
        context.fitDataStore.edit {
            next = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
            it[Keys.LOCAL_DATA_REVISION] = next
        }
        return next
    }

    override suspend fun markCloudBackupCompleted(
        revision: Long,
        manifestSha256: String,
        updatedAtIso: String,
        totalBytes: Long,
        userId: String,
    ) {
        context.fitDataStore.edit {
            it[Keys.LAST_BACKED_UP_REVISION] = revision
            it[Keys.LAST_BACKED_UP_SHA] = manifestSha256
            it[Keys.LAST_BACKED_UP_AT] = updatedAtIso
            it[Keys.LAST_BACKED_UP_BYTES] = totalBytes
            it[Keys.LAST_BACKED_UP_USER] = userId
        }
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
        context.fitDataStore.edit {
            it[Keys.DEFAULT_REST_SEC] = defaultRestSec.coerceIn(10, 600)
            it[Keys.AUTO_START_REST] = autoStartRestTimer
            it[Keys.REST_SOUND] = restSoundEnabled
            it[Keys.REST_VIBRATION] = restVibrationEnabled
            it[Keys.SHOW_RPE_DEFAULT] = showRpeColumnDefault
            it[Keys.INCLUDE_VIDEOS_BACKUP] = includeVideosInCloudBackup
            it[Keys.THEME_MODE] = themeMode.rawValue
            it[Keys.AUTO_BACKUP_WIFI] = autoBackupWifiEnabled
            it[Keys.BACKUP_WORKOUTS] = backupWorkoutsEnabled
            it[Keys.BACKUP_CHECKINS] = backupCheckinsEnabled
            it[Keys.BACKUP_BODY_EVOLUTION] = backupBodyEvolutionEnabled
            it[Keys.WEEKLY_WORKOUT_GOAL] = weeklyWorkoutGoal.coerceIn(1, 7)
            it[Keys.KEEP_SCREEN_ON] = keepScreenOnDuringWorkout
            it[Keys.QUICK_WEIGHT_STEP_X10] = (quickWeightStepKg.coerceIn(0.5, 10.0) * 10.0).toInt()
            it[Keys.LOCAL_DATA_REVISION] = (it[Keys.LOCAL_DATA_REVISION] ?: 0L) + 1L
        }
    }

    override suspend fun saveSession(session: StoredSupabaseSession) {
        context.fitDataStore.edit {
            it[Keys.SB_ACCESS_TOKEN] = session.accessToken
            it[Keys.SB_REFRESH_TOKEN] = session.refreshToken
            it[Keys.SB_EXPIRES_AT] = session.expiresAtEpochSec
            it[Keys.SB_USER_ID] = session.userId
            it[Keys.SB_EMAIL] = session.email
            it[Keys.SB_DISPLAY_NAME] = session.displayName.trim()
            it[Keys.SESSION_NEEDS_REAUTH] = false
        }
    }

    override suspend fun clearSession() {
        context.fitDataStore.edit {
            it.remove(Keys.SB_ACCESS_TOKEN)
            it.remove(Keys.SB_REFRESH_TOKEN)
            it.remove(Keys.SB_EXPIRES_AT)
            it.remove(Keys.SB_USER_ID)
            it.remove(Keys.SB_EMAIL)
            it.remove(Keys.SB_DISPLAY_NAME)
            it.remove(Keys.SESSION_NEEDS_REAUTH)
        }
    }

    override suspend fun saveTimerState(endEpochMs: Long, totalSec: Int, exerciseName: String) {
        context.fitDataStore.edit {
            it[Keys.TIMER_END_MS] = endEpochMs
            it[Keys.TIMER_TOTAL_SEC] = totalSec
            it[Keys.TIMER_EXERCISE] = exerciseName
        }
    }

    override suspend fun clearTimerState() {
        context.fitDataStore.edit {
            it.remove(Keys.TIMER_END_MS)
            it.remove(Keys.TIMER_TOTAL_SEC)
            it.remove(Keys.TIMER_EXERCISE)
        }
    }

    private fun mapPreferences(prefs: Preferences) = FitPreferences(
        themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
        defaultRestSec = (prefs[Keys.DEFAULT_REST_SEC] ?: 90).coerceIn(10, 600),
        autoStartRestTimer = prefs[Keys.AUTO_START_REST] ?: true,
        restSoundEnabled = prefs[Keys.REST_SOUND] ?: true,
        restVibrationEnabled = prefs[Keys.REST_VIBRATION] ?: true,
        showRpeColumnDefault = prefs[Keys.SHOW_RPE_DEFAULT] ?: false,
        keepScreenOnDuringWorkout = prefs[Keys.KEEP_SCREEN_ON] ?: true,
        quickWeightStepKg = ((prefs[Keys.QUICK_WEIGHT_STEP_X10] ?: 25).coerceIn(5, 100)) / 10.0,
        includeVideosInCloudBackup = prefs[Keys.INCLUDE_VIDEOS_BACKUP] ?: true,
        autoBackupWifiEnabled = true,
        backupWorkoutsEnabled = prefs[Keys.BACKUP_WORKOUTS] ?: true,
        backupCheckinsEnabled = prefs[Keys.BACKUP_CHECKINS] ?: true,
        backupBodyEvolutionEnabled = prefs[Keys.BACKUP_BODY_EVOLUTION] ?: true,
        localZipBackupEnabled = prefs[Keys.LOCAL_ZIP_BACKUP_ENABLED] ?: false,
        weeklyWorkoutGoal = (prefs[Keys.WEEKLY_WORKOUT_GOAL] ?: 4).coerceIn(1, 7),
        sessionNeedsReauth = prefs[Keys.SESSION_NEEDS_REAUTH] ?: false,
        localDataRevision = prefs[Keys.LOCAL_DATA_REVISION] ?: 0L,
        lastBackedUpRevision = prefs[Keys.LAST_BACKED_UP_REVISION] ?: -1L,
        lastBackedUpManifestSha256 = prefs[Keys.LAST_BACKED_UP_SHA],
        lastBackedUpAtIso = prefs[Keys.LAST_BACKED_UP_AT],
        lastBackedUpTotalBytes = prefs[Keys.LAST_BACKED_UP_BYTES] ?: 0L,
        lastBackedUpUserId = prefs[Keys.LAST_BACKED_UP_USER],
    )

    private fun mapSession(prefs: Preferences): StoredSupabaseSession? {
        val access = prefs[Keys.SB_ACCESS_TOKEN]?.trim().orEmpty()
        val refresh = prefs[Keys.SB_REFRESH_TOKEN]?.trim().orEmpty()
        val userId = prefs[Keys.SB_USER_ID]?.trim().orEmpty()
        if (access.isEmpty() || refresh.isEmpty() || userId.isEmpty()) return null
        return StoredSupabaseSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = prefs[Keys.SB_EXPIRES_AT] ?: 0L,
            userId = userId,
            email = prefs[Keys.SB_EMAIL].orEmpty(),
            displayName = prefs[Keys.SB_DISPLAY_NAME].orEmpty(),
        )
    }
}

fun normalizeSupabaseProjectUrl(raw: String): String {
    return raw.trim()
        .trimEnd('/')
        .replace(Regex("(?i)/(rest|auth|storage|realtime|functions)/v1$"), "")
}
