package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.local.ProgressPhotoEntity
import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.WorkoutSessionEntity
import com.abacatudo.fit.testutil.FakeBackupRestoreDao
import com.abacatudo.fit.testutil.FakeBodyDao
import com.abacatudo.fit.testutil.FakeExerciseDao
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ZipBackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createEnv(root: File): Triple<ZipBackupManager, LocalMediaStore, FakeSessionDao> {
        val exDao = FakeExerciseDao()
        val tplDao = FakeTemplateDao()
        val sesDao = FakeSessionDao()
        val bodyDao = FakeBodyDao()
        val socialDao = FakeSocialSyncDao()
        val restoreDao = FakeBackupRestoreDao(exDao, tplDao, sesDao, bodyDao, socialDao)
        val prefs = FakePreferencesStore(
            initialSession = StoredSupabaseSession("SECRET_ACCESS_TOKEN", "SECRET_REFRESH", 999999999L, "usr-1", "a@b.com"),
        )
        val mediaStore = LocalMediaStore(File(root, "files").apply { mkdirs() })
        val cacheDir = File(root, "cache").apply { mkdirs() }
        val mgr = ZipBackupManager(
            exerciseDao = exDao,
            templateDao = tplDao,
            sessionDao = sesDao,
            bodyDao = bodyDao,
            socialSyncDao = socialDao,
            backupRestoreDao = restoreDao,
            preferencesStore = prefs,
            mediaStore = mediaStore,
            cacheRootDir = cacheDir,
            appVersionName = "1.0.0",
        )
        return Triple(mgr, mediaStore, sesDao)
    }

    @Test
    fun `zip backup includes progress, exercise media and checkin photos, excludes tokens, and restores cleanly`() = runTest {
        val root = tempFolder.newFolder("src")
        val exDao = FakeExerciseDao()
        val tplDao = FakeTemplateDao()
        val sesDao = FakeSessionDao()
        val bodyDao = FakeBodyDao()
        val socialDao = FakeSocialSyncDao()
        val restoreDao = FakeBackupRestoreDao(exDao, tplDao, sesDao, bodyDao, socialDao)
        val prefs = FakePreferencesStore(
            initialSession = StoredSupabaseSession("SECRET_ACCESS_TOKEN", "SECRET_REFRESH", 999999999L, "usr-1", "a@b.com"),
        )
        val mediaStore = LocalMediaStore(File(root, "files").apply { mkdirs() })
        val mgr = ZipBackupManager(exDao, tplDao, sesDao, bodyDao, socialDao, restoreDao, prefs, mediaStore, File(root, "cache").apply { mkdirs() })

        exDao.upsert(ExerciseEntity("ex-1", "sup", "Supino", "chest", "", "Barra", "weight_reps", "bench_press_flat", "lateral_top", "1", "", 90, null, "", 0, 0, 1L))
        val (progRel, _) = mediaStore.saveProgressPhotoBytes("pp-1", byteArrayOf(1, 2, 3))
        bodyDao.upsertProgressPhoto(ProgressPhotoEntity("pp-1", "2026-12-10", "front", progRel, "ok", 10L))
        val chkFile = mediaStore.saveCheckinPhotoBytes("chk-1", byteArrayOf(4, 5, 6))
        sesDao.upsertSession(WorkoutSessionEntity("ses-1", null, "Peito", "strength", 100L, 200L, 1800, "", "chk-1", chkFile.absolutePath, 200L))
        File(mediaStore.dirFor(LocalMediaStore.FOLDER_EXERCISE_MEDIA), "vid.mp4").writeBytes(byteArrayOf(7, 8, 9))

        val baos = ByteArrayOutputStream()
        val expRes = mgr.exportZipToStream(baos)
        assertTrue(expRes.isSuccess)
        val zipBytes = baos.toByteArray()

        // Garante ausência de tokens no JSON do ZIP
        val entryNames = mutableListOf<String>()
        var dataJsonStr = ""
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                entryNames += e.name
                if (e.name == "data.json") dataJsonStr = zin.readBytes().toString(Charsets.UTF_8)
                zin.closeEntry()
            }
        }
        assertTrue("manifest.json" in entryNames)
        assertTrue("data.json" in entryNames)
        assertTrue("progress_photos/pp-1.jpg" in entryNames)
        assertTrue("checkin_photos/chk-1.jpg" in entryNames)
        assertTrue("exercise_media/vid.mp4" in entryNames)
        assertFalse(dataJsonStr.contains("SECRET_ACCESS_TOKEN"))
        assertFalse(dataJsonStr.contains("SECRET_REFRESH"))

        // Restaura em um ambiente novo e vazio
        val dstRoot = tempFolder.newFolder("dst")
        val (dstMgr, dstMedia, dstSesDao) = createEnv(dstRoot)
        val restRes = dstMgr.restoreZipFromStream(ByteArrayInputStream(zipBytes))
        assertTrue(restRes.isSuccess)
        assertEquals(1, dstSesDao.getSessionsOnce().size)
        assertTrue(dstMedia.resolveSafeRelativeFile("progress_photos/pp-1.jpg")?.exists() == true)
        assertTrue(dstMedia.resolveSafeRelativeFile("checkin_photos/chk-1.jpg")?.exists() == true)
        assertTrue(dstMedia.resolveSafeRelativeFile("exercise_media/vid.mp4")?.exists() == true)
    }

    @Test
    fun `restoreZipFromStream blocks Zip Slip path traversal entries`() = runTest {
        val root = tempFolder.newFolder("slip")
        val (mgr, _, _) = createEnv(root)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
        }
        val res = mgr.restoreZipFromStream(ByteArrayInputStream(baos.toByteArray()))
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull() is SecurityException)
    }
}
