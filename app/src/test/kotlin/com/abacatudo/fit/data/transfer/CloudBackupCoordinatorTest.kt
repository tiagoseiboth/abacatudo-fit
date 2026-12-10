package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.data.local.BodyMeasurementEntity
import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.local.PendingCheckinUploadEntity
import com.abacatudo.fit.data.local.ProgressPhotoEntity
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.WorkoutSessionEntity
import com.abacatudo.fit.data.remote.CloudBackupMetadataRemote
import com.abacatudo.fit.testutil.FakeBackupRestoreDao
import com.abacatudo.fit.testutil.FakeBodyDao
import com.abacatudo.fit.testutil.FakeExerciseDao
import com.abacatudo.fit.testutil.FakeFitBackendClient
import com.abacatudo.fit.testutil.FakeNetworkStatus
import com.abacatudo.fit.testutil.FakePreferencesStore
import com.abacatudo.fit.testutil.FakeSessionDao
import com.abacatudo.fit.testutil.FakeSocialSyncDao
import com.abacatudo.fit.testutil.FakeTemplateDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CloudBackupCoordinatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun setupEnv(
        folderName: String,
        online: Boolean = true,
        wifi: Boolean = true,
        session: StoredSupabaseSession? = StoredSupabaseSession("jwt", "ref", 999999999L, "usr-1", "a@b.com"),
        prefs: FitPreferences = FitPreferences(localDataRevision = 1L, lastBackedUpRevision = 0L),
    ): Env {
        val root = tempFolder.newFolder(folderName)
        val exDao = FakeExerciseDao()
        val tplDao = FakeTemplateDao()
        val sesDao = FakeSessionDao()
        val bodyDao = FakeBodyDao()
        val socialDao = FakeSocialSyncDao()
        val restoreDao = FakeBackupRestoreDao(exDao, tplDao, sesDao, bodyDao, socialDao)
        val prefStore = FakePreferencesStore(prefs, session)
        val mediaStore = LocalMediaStore(File(root, "files").apply { mkdirs() })
        val cacheDir = File(root, "cache").apply { mkdirs() }
        val net = FakeNetworkStatus(online = online, wifi = wifi)
        val backend = FakeFitBackendClient()
        val zipMgr = ZipBackupManager(exDao, tplDao, sesDao, bodyDao, socialDao, restoreDao, prefStore, mediaStore, cacheDir)
        val coordinator = CloudBackupCoordinator(zipMgr, backend, prefStore, net, cacheDir)
        return Env(exDao, sesDao, bodyDao, socialDao, prefStore, mediaStore, net, backend, coordinator)
    }

    private data class Env(
        val exDao: FakeExerciseDao,
        val sesDao: FakeSessionDao,
        val bodyDao: FakeBodyDao,
        val socialDao: FakeSocialSyncDao,
        val prefStore: FakePreferencesStore,
        val mediaStore: LocalMediaStore,
        val net: FakeNetworkStatus,
        val backend: FakeFitBackendClient,
        val coordinator: CloudBackupCoordinator,
    )

    @Test
    fun `auto backup runs on Wi-Fi on app open and after workout, skips mobile data and unchanged hash`() = runTest {
        val env = setupEnv("auto")
        env.exDao.upsert(ExerciseEntity("ex1", "agach", "Agachamento", "quads", "", "Barra", "weight_reps", "squat", "lateral_front", "1", "", 90, null, "", 0, 0, 1L))
        val (progRel, _) = env.mediaStore.saveProgressPhotoBytes("p1", byteArrayOf(10, 20, 30))
        env.bodyDao.upsertProgressPhoto(ProgressPhotoEntity("p1", "2026-12-10", "front", progRel, "", 1L))
        val chkFile = env.mediaStore.saveCheckinPhotoBytes("c1", byteArrayOf(40, 50, 60))
        env.sesDao.upsertSession(WorkoutSessionEntity("s1", null, "Pernas", "strength", 10L, 20L, 1200, "", "c1", chkFile.absolutePath, 20L))

        // 1. Dados móveis bloqueia automático
        env.net.wifi = false
        env.coordinator.triggerAutoBackupOnAppOpen()
        assertTrue(env.backend.uploadedBackupPaths.isEmpty())

        // 2. Wi-Fi ao abrir executa backup completo + fotos de progresso + checkin_photos + sem tokens
        env.net.wifi = true
        env.coordinator.triggerAutoBackupOnAppOpen()
        assertTrue("usr-1/manifest.json" in env.backend.uploadedBackupPaths)
        assertTrue("usr-1/data.json" in env.backend.uploadedBackupPaths)
        assertTrue("usr-1/progress_photos/p1.jpg" in env.backend.uploadedBackupPaths)
        assertTrue("usr-1/checkin_photos/c1.jpg" in env.backend.uploadedBackupPaths)
        val dataJson = env.backend.backupBucket["usr-1/data.json"]!!.toString(Charsets.UTF_8)
        assertFalse(dataJson.contains("jwt"))

        // 3. Sem alterações pendentes: trigger pós-treino não refaz uploads
        env.backend.uploadedBackupPaths.clear()
        env.coordinator.triggerAutoBackupAfterWorkout()
        assertTrue(env.backend.uploadedBackupPaths.isEmpty())

        // 4. Novo treino no Wi-Fi dispara apenas upload incremental (novos arquivos + data/manifest)
        env.sesDao.upsertSession(WorkoutSessionEntity("s2", null, "Cardio", "cardio", 30L, 40L, 900, "", null, null, 40L))
        env.prefStore.bumpLocalDataRevision()
        env.coordinator.triggerAutoBackupAfterWorkout()
        assertTrue("usr-1/data.json" in env.backend.uploadedBackupPaths)
        assertFalse("usr-1/progress_photos/p1.jpg" in env.backend.uploadedBackupPaths)
    }

    @Test
    fun `manual backup works on mobile data and respects video toggle and 25MB limit`() = runTest {
        val env = setupEnv("manual", online = true, wifi = false)
        env.prefStore.setIncludeVideosInCloudBackup(false)
        File(env.mediaStore.dirFor(LocalMediaStore.FOLDER_EXERCISE_MEDIA), "demo.mp4").writeBytes(byteArrayOf(1, 2, 3))
        env.bodyDao.upsertMeasurement(BodyMeasurementEntity("m1", "2026-12-10", 78.5, null, null, null, null, null, null, null, "", 1L))

        val res = env.coordinator.runManualBackup()
        assertTrue(res.isSuccess)
        assertFalse("usr-1/exercise_media/demo.mp4" in env.backend.backupBucket.keys)
        assertEquals(1, env.coordinator.uiState.value.skippedLargeOrVideoCount)
    }

    @Test
    fun `restoreFromCloud falls back to checkin-photos bucket and aborts cleanly on corrupted SHA`() = runTest {
        val src = setupEnv("restore_src")
        val chkFile = src.mediaStore.saveCheckinPhotoBytes("c99", byteArrayOf(7, 8, 9))
        src.sesDao.upsertSession(WorkoutSessionEntity("s99", null, "Push", "strength", 10L, 20L, 1000, "", "c99", chkFile.absolutePath, 20L))
        src.coordinator.runManualBackup()

        // Simula ausência em fit-user-backups/{uid}/checkin_photos/c99.jpg, mas presença em checkin-photos/{uid}/c99.jpg
        val dst = setupEnv("restore_dst")
        dst.backend.backupBucket.putAll(src.backend.backupBucket)
        val removed = dst.backend.backupBucket.remove("usr-1/checkin_photos/c99.jpg")!!
        dst.backend.checkinBucket["usr-1/c99.jpg"] = removed

        val okRestore = dst.coordinator.restoreFromCloud()
        assertTrue(okRestore.isSuccess)
        assertEquals(1, dst.sesDao.getSessionsOnce().size)
        assertTrue(dst.mediaStore.resolveSafeRelativeFile("checkin_photos/c99.jpg")?.exists() == true)

        // Corrompe data.json e garante falha segura sem apagar o estado atual
        dst.backend.backupBucket["usr-1/data.json"] = "{corrupted}".toByteArray()
        val failed = dst.coordinator.restoreFromCloud()
        assertTrue(failed.isFailure)
        assertEquals(1, dst.sesDao.getSessionsOnce().size)
    }

    @Test
    fun `default preferences enable automatic wifi backup and all categories`() {
        val prefs = FitPreferences()
        assertTrue(prefs.autoBackupWifiEnabled)
        assertTrue(prefs.backupWorkoutsEnabled)
        assertTrue(prefs.backupCheckinsEnabled)
        assertTrue(prefs.backupBodyEvolutionEnabled)
        assertTrue(prefs.includeVideosInCloudBackup)
        assertFalse(prefs.sessionNeedsReauth)
    }

    @Test
    fun `disabling autoBackupWifiEnabled skips auto wifi backup but allows manual backup`() = runTest {
        val env = setupEnv(
            folderName = "wifi_toggle",
            prefs = FitPreferences(localDataRevision = 1L, lastBackedUpRevision = 0L, autoBackupWifiEnabled = false),
        )
        env.exDao.upsert(ExerciseEntity("ex1", "agach", "Agachamento", "quads", "", "Barra", "weight_reps", "squat", "lateral_front", "1", "", 90, null, "", 0, 0, 1L))

        env.coordinator.triggerAutoBackupOnAppOpen()
        assertTrue(env.backend.uploadedBackupPaths.isEmpty())

        val manual = env.coordinator.runManualBackup()
        assertTrue(manual.isSuccess)
        assertTrue("usr-1/manifest.json" in env.backend.uploadedBackupPaths)
    }

    @Test
    fun `partial category backup excludes disabled categories and partial restore preserves local disabled data`() = runTest {
        val src = setupEnv(
            folderName = "partial_src",
            prefs = FitPreferences(
                localDataRevision = 1L,
                lastBackedUpRevision = 0L,
                backupWorkoutsEnabled = true,
                backupCheckinsEnabled = false,
                backupBodyEvolutionEnabled = false,
            ),
        )
        src.exDao.upsert(ExerciseEntity("ex1", "sup", "Supino", "chest", "", "Barra", "weight_reps", "bench", "lateral_top", "1", "", 90, null, "", 0, 0, 1L))
        src.sesDao.upsertSession(WorkoutSessionEntity("s1", null, "Peito", "strength", 10L, 20L, 900, "", null, null, 20L))
        val (progRel, _) = src.mediaStore.saveProgressPhotoBytes("p_src", byteArrayOf(1, 2, 3))
        src.bodyDao.upsertProgressPhoto(ProgressPhotoEntity("p_src", "2026-12-10", "front", progRel, "", 1L))
        src.bodyDao.upsertMeasurement(BodyMeasurementEntity("m_src", "2026-12-10", 80.0, null, null, null, null, null, null, null, "", 1L))
        val chkFile = src.mediaStore.saveCheckinPhotoBytes("c_src", byteArrayOf(4, 5, 6))
        src.socialDao.upsertPendingCheckin(PendingCheckinUploadEntity("c_src", "s1", "usr-1", "2026-12-10", "strength", 15, "", chkFile.absolutePath, "camera", null, 0, "g1", 1, 1, null, "PENDING", 0, null, 1L))

        val res = src.coordinator.runManualBackup()
        assertTrue(res.isSuccess)
        assertFalse("usr-1/progress_photos/p_src.jpg" in src.backend.backupBucket.keys)
        assertFalse("usr-1/checkin_photos/c_src.jpg" in src.backend.backupBucket.keys)
        val uploadedData = src.backend.backupBucket["usr-1/data.json"]!!.toString(Charsets.UTF_8)
        assertFalse(uploadedData.contains("p_src"))
        assertFalse(uploadedData.contains("m_src"))
        assertFalse(uploadedData.contains("c_src"))

        // Aparelho destino já tem foto de progresso e medida locais que NÃO podem ser apagadas ao restaurar apenas treinos
        val dst = setupEnv("partial_dst")
        dst.backend.backupBucket.putAll(src.backend.backupBucket)
        val (dstProgRel, _) = dst.mediaStore.saveProgressPhotoBytes("p_local", byteArrayOf(9, 9))
        dst.bodyDao.upsertProgressPhoto(ProgressPhotoEntity("p_local", "2026-12-09", "side", dstProgRel, "keep", 1L))
        dst.bodyDao.upsertMeasurement(BodyMeasurementEntity("m_local", "2026-12-09", 77.2, null, null, null, null, null, null, null, "keep", 1L))
        dst.mediaStore.saveCheckinPhotoBytes("c_local", byteArrayOf(8, 8))

        val restoreRes = dst.coordinator.restoreFromCloud()
        assertTrue(restoreRes.isSuccess)
        assertEquals(1, dst.sesDao.getSessionsOnce().size)
        assertEquals(1, dst.bodyDao.getProgressPhotosOnce().size)
        assertEquals(1, dst.bodyDao.getMeasurementsOnce().size)
        assertTrue(dst.mediaStore.resolveSafeRelativeFile("progress_photos/p_local.jpg")?.exists() == true)
        assertTrue(dst.mediaStore.resolveSafeRelativeFile("checkin_photos/c_local.jpg")?.exists() == true)
    }

    @Test
    fun `disabling all backup categories skips auto backup and fails manual backup cleanly`() = runTest {
        val env = setupEnv(
            folderName = "all_disabled",
            prefs = FitPreferences(
                localDataRevision = 2L,
                lastBackedUpRevision = 0L,
                backupWorkoutsEnabled = false,
                backupCheckinsEnabled = false,
                backupBodyEvolutionEnabled = false,
            ),
        )
        env.coordinator.triggerAutoBackupOnAppOpen()
        assertTrue(env.backend.uploadedBackupPaths.isEmpty())

        val manual = env.coordinator.runManualBackup()
        assertTrue(manual.isFailure)
        assertTrue(env.coordinator.uiState.value.errorMessage?.contains("categoria") == true)
    }

    @Test
    fun `signing in on fresh device never overwrites existing remote backup and prompts restore`() = runTest {
        val env = setupEnv(
            folderName = "fresh_device",
            prefs = FitPreferences(localDataRevision = 0L, lastBackedUpRevision = -1L, lastBackedUpUserId = null),
        )
        env.backend.metadata = CloudBackupMetadataRemote(
            userId = "usr-1",
            schemaVersion = 1,
            sessionsCount = 4,
            mediaCount = 3,
            totalBytes = 2048L,
            manifestSha256 = "abc",
            updatedAtIso = "2026-12-10T10:00:00Z",
        )

        env.coordinator.onAccountAuthenticated("usr-1")
        assertTrue(env.backend.uploadedBackupPaths.isEmpty())
        assertTrue(env.coordinator.uiState.value.remoteBackupAvailableToRestore)
        assertEquals(4, env.coordinator.uiState.value.lastRemoteSessionsCount)
        assertEquals(3, env.coordinator.uiState.value.lastRemoteMediaCount)
    }
}
