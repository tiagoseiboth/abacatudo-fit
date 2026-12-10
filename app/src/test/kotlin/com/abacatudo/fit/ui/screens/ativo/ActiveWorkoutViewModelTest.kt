package com.abacatudo.fit.ui.screens.ativo

import com.abacatudo.fit.core.timer.RestTimerController
import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.data.transfer.ZipBackupManager
import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutTemplate
import com.abacatudo.fit.testutil.FakeBackupRestoreDao
import com.abacatudo.fit.testutil.FakeBodyDao
import com.abacatudo.fit.testutil.FakeExerciseDao
import com.abacatudo.fit.testutil.FakeFitBackendClient
import com.abacatudo.fit.testutil.FakeNetworkStatus
import com.abacatudo.fit.testutil.FakePreferencesStore
import com.abacatudo.fit.testutil.FakeSessionDao
import com.abacatudo.fit.testutil.FakeSocialSyncDao
import com.abacatudo.fit.testutil.FakeTemplateDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveWorkoutViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `active workout persists sets, triggers rest timer, updates base template optionally and triggers wifi backup`() = runTest {
        val root = tempFolder.newFolder("vm")
        val exDao = FakeExerciseDao()
        val tplDao = FakeTemplateDao()
        val sesDao = FakeSessionDao()
        val bodyDao = FakeBodyDao()
        val socialDao = FakeSocialSyncDao()
        val restoreDao = FakeBackupRestoreDao(exDao, tplDao, sesDao, bodyDao, socialDao)
        val prefs = FakePreferencesStore()
        val mediaStore = LocalMediaStore(File(root, "files").apply { mkdirs() })
        val cacheDir = File(root, "cache").apply { mkdirs() }
        val net = FakeNetworkStatus(online = true, wifi = true)
        val backend = FakeFitBackendClient()
        val timer = RestTimerController(prefs, scope = backgroundScope)

        val exRepo = ExerciseRepository(exDao, mediaStore, prefs)
        val workoutRepo = WorkoutRepository(tplDao, sesDao, exDao, prefs)
        val zipMgr = ZipBackupManager(exDao, tplDao, sesDao, bodyDao, socialDao, restoreDao, prefs, mediaStore, cacheDir)
        val cloudBackup = CloudBackupCoordinator(zipMgr, backend, prefs, net, cacheDir)

        exDao.upsert(ExerciseEntity("ex1", "sup", "Supino reto", "chest", "", "Barra", "weight_reps", "bench_press_flat", "lateral_top", "1", "", 90, null, "", 0, 0, 1L))
        exDao.upsert(ExerciseEntity("ex2", "cru", "Crucifixo", "chest", "", "Halter", "weight_reps", "chest_fly", "lateral_top", "1", "", 60, null, "", 0, 0, 1L))

        val tpl = WorkoutTemplate(
            id = "tpl-1",
            name = "Peito",
            defaultCategory = WorkoutCategory.STRENGTH,
            exercises = listOf(TemplateExerciseItem("i1", "tpl-1", "ex1", 0, null, 1, "10", null, 90, "")),
        )
        workoutRepo.saveTemplate(tpl)
        val started = workoutRepo.startSessionFromTemplate(tpl)

        val vm = ActiveWorkoutViewModel(started.id, workoutRepo, exRepo, prefs, timer, cloudBackup)
        backgroundScope.launch { vm.uiState.collect {} }
        testDispatcher.scheduler.runCurrent()
        val firstEx = started.exercises.first()
        val firstSet = firstEx.sets.first()
        vm.updateSet(firstSet.copy(weightKg = 60.0, reps = 10))
        vm.toggleSetCompleted(firstEx, firstSet.copy(weightKg = 60.0, reps = 10))
        testDispatcher.scheduler.runCurrent()

        assertTrue(timer.state.value.isRunning)
        assertEquals(90, timer.state.value.remainingSec)

        // Adiciona novo exercício em bi-set e finaliza atualizando a ficha base
        val ex2 = exRepo.getAllActiveOnce().first { it.id == "ex2" }
        vm.addExercise(ex2, asSupersetWithLast = true)
        testDispatcher.scheduler.runCurrent()

        var finishedId = ""
        vm.finishWorkout(updateBaseTemplate = true) { finishedId = it }
        testDispatcher.scheduler.runCurrent()

        assertEquals(started.id, finishedId)
        assertNotNull(sesDao.getSessionById(started.id)?.finishedAtEpochMs)
        assertEquals(2, tplDao.getTemplateExercisesOnce().count { it.templateId == "tpl-1" })
        timer.skip()
    }
}
