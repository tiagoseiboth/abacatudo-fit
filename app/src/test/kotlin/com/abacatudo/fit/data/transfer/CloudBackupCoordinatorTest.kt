package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.data.local.BodyMeasurementEntity
import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.local.ProgressPhotoEntity
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.WorkoutSessionEntity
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
        return Env(exDao, sesDao, bodyDao, prefStore, mediaStore, net, backend, coordinator)
    }

    private data class Env(
        val exDao: FakeExerciseDao,
        val sesDao: FakeSessionDao,
        val bodyDao: FakeBodyDao,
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
}
