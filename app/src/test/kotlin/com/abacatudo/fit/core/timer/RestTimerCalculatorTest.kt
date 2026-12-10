package com.abacatudo.fit.core.timer

import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.testutil.FakePreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestTimerCalculatorTest {

    @Test
    fun `start, adjust -15s, +30s and skip update timer state cleanly`() {
        var fakeNow = 10_000L
        val prefs = FakePreferencesStore()
        var bridgeStarted = 0
        var bridgeStopped = 0
        val bridge = object : RestTimerServiceBridge {
            override fun startOrUpdate(endEpochMs: Long, totalSec: Int, exerciseName: String) {
                bridgeStarted += 1
            }
            override fun stop() {
                bridgeStopped += 1
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = RestTimerController(prefs, bridge, nowWallMs = { fakeNow }, scope = scope)

        controller.start(90, "Supino reto")
        assertTrue(controller.state.value.isRunning)
        assertEquals(90, controller.state.value.remainingSec)
        assertEquals(1, bridgeStarted)

        controller.adjust(30)
        assertEquals(120, controller.state.value.remainingSec)

        controller.adjust(-15)
        assertEquals(105, controller.state.value.remainingSec)

        fakeNow += 45_000L
        assertEquals(60, WorkoutCalculators.computeRemainingTimerSec(controller.state.value.endEpochMs, fakeNow))

        controller.skip()
        assertFalse(controller.state.value.isRunning)
        assertEquals(1, bridgeStopped)
        scope.cancel()
    }
}
