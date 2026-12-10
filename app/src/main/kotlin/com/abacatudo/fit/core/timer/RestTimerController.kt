package com.abacatudo.fit.core.timer

import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class RestTimerUiState(
    val isRunning: Boolean = false,
    val remainingSec: Int = 0,
    val totalSec: Int = 0,
    val endEpochMs: Long = 0L,
    val exerciseName: String = "",
)

interface RestTimerServiceBridge {
    fun startOrUpdate(endEpochMs: Long, totalSec: Int, exerciseName: String)
    fun stop()
}

class RestTimerController(
    private val preferencesStore: FitPreferencesStore,
    private val serviceBridge: RestTimerServiceBridge? = null,
    private val nowWallMs: () -> Long = { System.currentTimeMillis() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val _state = MutableStateFlow(RestTimerUiState())
    val state: StateFlow<RestTimerUiState> = _state.asStateFlow()

    private val _finishedEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val finishedEvents: SharedFlow<String> = _finishedEvents.asSharedFlow()

    private var tickerJob: Job? = null

    fun restoreIfRunning() {
        scope.launch {
            val persisted = preferencesStore.timerFlow.first()
            if (persisted.endEpochMs > nowWallMs() && !_state.value.isRunning) {
                val remaining = WorkoutCalculators.computeRemainingTimerSec(persisted.endEpochMs, nowWallMs())
                if (remaining > 0) {
                    applyRunningState(
                        endEpochMs = persisted.endEpochMs,
                        totalSec = persisted.totalSec.coerceAtLeast(remaining),
                        exerciseName = persisted.exerciseName,
                        notifyService = true,
                    )
                }
            } else if (persisted.endEpochMs in 1L..nowWallMs()) {
                preferencesStore.clearTimerState()
            }
        }
    }

    fun start(seconds: Int, exerciseName: String = "") {
        val safeSec = seconds.coerceIn(5, 900)
        val endMs = nowWallMs() + safeSec * 1000L
        scope.launch {
            preferencesStore.saveTimerState(endMs, safeSec, exerciseName)
        }
        applyRunningState(endMs, safeSec, exerciseName, notifyService = true)
    }

    fun adjust(deltaSec: Int) {
        val current = _state.value
        if (!current.isRunning) return
        val newEndMs = current.endEpochMs + deltaSec * 1000L
        val remaining = WorkoutCalculators.computeRemainingTimerSec(newEndMs, nowWallMs())
        if (remaining <= 0) {
            completeNow(emitAlert = false)
            return
        }
        val newTotal = current.totalSec.coerceAtLeast(remaining)
        scope.launch {
            preferencesStore.saveTimerState(newEndMs, newTotal, current.exerciseName)
        }
        applyRunningState(newEndMs, newTotal, current.exerciseName, notifyService = true)
    }

    fun skip() {
        completeNow(emitAlert = false)
    }

    fun completeNow(emitAlert: Boolean) {
        val finishedName = _state.value.exerciseName
        tickerJob?.cancel()
        tickerJob = null
        _state.value = RestTimerUiState()
        serviceBridge?.stop()
        scope.launch {
            preferencesStore.clearTimerState()
        }
        if (emitAlert) {
            _finishedEvents.tryEmit(finishedName)
        }
    }

    private fun applyRunningState(
        endEpochMs: Long,
        totalSec: Int,
        exerciseName: String,
        notifyService: Boolean,
    ) {
        val remaining = WorkoutCalculators.computeRemainingTimerSec(endEpochMs, nowWallMs())
        if (remaining <= 0) {
            completeNow(emitAlert = false)
            return
        }
        _state.value = RestTimerUiState(
            isRunning = true,
            remainingSec = remaining,
            totalSec = totalSec.coerceAtLeast(remaining),
            endEpochMs = endEpochMs,
            exerciseName = exerciseName,
        )
        if (notifyService) {
            serviceBridge?.startOrUpdate(endEpochMs, totalSec, exerciseName)
        }
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val rem = WorkoutCalculators.computeRemainingTimerSec(endEpochMs, nowWallMs())
                if (rem <= 0) {
                    completeNow(emitAlert = true)
                    break
                }
                _state.value = _state.value.copy(
                    isRunning = true,
                    remainingSec = rem,
                )
                delay(250L)
            }
        }
    }
}
