package com.abacatudo.fit

import android.content.Context
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.core.network.ConnectivityObserver
import com.abacatudo.fit.core.sync.CloudBackupScheduler
import com.abacatudo.fit.core.timer.RestTimerController
import com.abacatudo.fit.core.timer.RestTimerService
import com.abacatudo.fit.core.update.AppUpdateManager
import com.abacatudo.fit.data.local.ExerciseCatalogSeeder
import com.abacatudo.fit.data.local.FitDatabase
import com.abacatudo.fit.data.local.FitSettingsDataStore
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.remote.AiWorkoutClient
import com.abacatudo.fit.data.remote.AppUpdateClient
import com.abacatudo.fit.data.remote.SupabaseFitClient
import com.abacatudo.fit.data.remote.SupabaseRealtimeClient
import com.abacatudo.fit.data.remote.SupabaseSocialHubClient
import com.abacatudo.fit.data.repository.BodyRepository
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.SocialCheckinRepository
import com.abacatudo.fit.data.repository.SocialHubRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.data.transfer.ZipBackupManager
import java.io.File

class AbacatudoFitAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database = FitDatabase.create(appContext)
    val settingsDataStore = FitSettingsDataStore(appContext)
    val mediaStore = LocalMediaStore(appContext.filesDir)
    val imageCompressor = ImageCompressor()
    val connectivityObserver = ConnectivityObserver(appContext)

    val catalogSeeder = ExerciseCatalogSeeder(database.exerciseDao())

    val restTimerController = RestTimerController(
        preferencesStore = settingsDataStore,
        serviceBridge = RestTimerService.createBridge(appContext),
    )

    val supabaseRealtimeClient = SupabaseRealtimeClient()

    val supabaseClient = SupabaseFitClient(
        configProvider = settingsDataStore::getRuntimeConfig,
        sessionProvider = settingsDataStore::getSession,
        onSessionUpdated = {
            settingsDataStore.saveSession(it)
            supabaseRealtimeClient.updateAccessToken(it.accessToken)
        },
        onSessionExpired = { settingsDataStore.setSessionNeedsReauth(true) },
        isOnline = connectivityObserver::isOnline,
    )

    val socialHubClient = SupabaseSocialHubClient(transport = supabaseClient)

    val socialHubRepository = SocialHubRepository(
        backend = socialHubClient,
        preferencesStore = settingsDataStore,
        socialSyncDao = database.socialSyncDao(),
        mediaStore = mediaStore,
        cacheRootDir = File(appContext.filesDir, "social_cache"),
        avatarCacheDir = File(appContext.cacheDir, "social_avatars"),
        checkinPhotoCacheDir = File(appContext.cacheDir, "social_checkin_photos"),
        networkStatus = connectivityObserver,
    )

    val exerciseRepository = ExerciseRepository(
        exerciseDao = database.exerciseDao(),
        mediaStore = mediaStore,
        preferencesStore = settingsDataStore,
    )

    val workoutRepository = WorkoutRepository(
        templateDao = database.templateDao(),
        sessionDao = database.sessionDao(),
        exerciseDao = database.exerciseDao(),
        preferencesStore = settingsDataStore,
    )

    val bodyRepository = BodyRepository(
        bodyDao = database.bodyDao(),
        mediaStore = mediaStore,
        preferencesStore = settingsDataStore,
    )

    val socialCheckinRepository = SocialCheckinRepository(
        socialSyncDao = database.socialSyncDao(),
        workoutRepository = workoutRepository,
        backendClient = supabaseClient,
        preferencesStore = settingsDataStore,
        mediaStore = mediaStore,
        networkStatus = connectivityObserver,
    )

    val zipBackupManager = ZipBackupManager(
        exerciseDao = database.exerciseDao(),
        templateDao = database.templateDao(),
        sessionDao = database.sessionDao(),
        bodyDao = database.bodyDao(),
        socialSyncDao = database.socialSyncDao(),
        backupRestoreDao = database.backupRestoreDao(),
        preferencesStore = settingsDataStore,
        mediaStore = mediaStore,
        cacheRootDir = appContext.cacheDir,
    )

    val cloudBackupCoordinator = CloudBackupCoordinator(
        zipBackupManager = zipBackupManager,
        backendClient = supabaseClient,
        preferencesStore = settingsDataStore,
        networkStatus = connectivityObserver,
        cacheRootDir = appContext.cacheDir,
        onScheduleBackgroundSync = { CloudBackupScheduler.enqueuePendingWifiSync(appContext) },
    )

    val appUpdateClient = AppUpdateClient(isOnline = connectivityObserver::isOnline)
    val aiWorkoutClient = AiWorkoutClient(isOnline = connectivityObserver::isOnline)

    val appUpdateManager = AppUpdateManager(
        client = appUpdateClient,
        updatesDir = File(appContext.cacheDir, "apk_updates"),
        currentVersionCode = BuildConfig.VERSION_CODE,
        currentVersionName = BuildConfig.VERSION_NAME,
    )
}
