package com.abacatudo.fit.ui.screens.ativo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abacatudo.fit.core.timer.RestTimerController
import com.abacatudo.fit.core.timer.RestTimerUiState
import com.abacatudo.fit.data.local.FitPreferences
import com.abacatudo.fit.data.local.FitPreferencesStore
import com.abacatudo.fit.data.repository.ExerciseRepository
import com.abacatudo.fit.data.repository.WorkoutRepository
import com.abacatudo.fit.data.transfer.CloudBackupCoordinator
import com.abacatudo.fit.domain.calc.ProgressionSuggestion
import com.abacatudo.fit.domain.calc.QolCalculators
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.EffortType
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.ExerciseLastReference
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface ActiveWorkoutUndo {
    val message: String

    data class DeletedSet(val set: SessionSet) : ActiveWorkoutUndo {
        override val message: String = "Série removida."
    }

    data class DeletedExercise(val exercise: SessionExercise) : ActiveWorkoutUndo {
        override val message: String = "${exercise.exerciseNameSnapshot} removido."
    }
}

data class ActiveWorkoutUiState(
    val session: WorkoutSession? = null,
    val allExercises: List<Exercise> = emptyList(),
    val lastRefsByExerciseId: Map<String, ExerciseLastReference> = emptyMap(),
    val suggestionsByExerciseId: Map<String, ProgressionSuggestion> = emptyMap(),
    val timerState: RestTimerUiState = RestTimerUiState(),
    val preferences: FitPreferences = FitPreferences(),
    val elapsedSec: Int = 0,
    val hasStructuralDiffFromTemplate: Boolean = false,
    val livePrLabelsBySetId: Map<String, String> = emptyMap(),
    val pendingUndo: ActiveWorkoutUndo? = null,
    val feedbackMessage: String? = null,
)

class ActiveWorkoutViewModel(
    private val sessionId: String,
    private val workoutRepository: WorkoutRepository,
    exerciseRepository: ExerciseRepository,
    private val preferencesStore: FitPreferencesStore,
    private val restTimerController: RestTimerController,
    private val cloudBackupCoordinator: CloudBackupCoordinator,
) : ViewModel() {

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    private val livePrLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    private val pendingUndo = MutableStateFlow<ActiveWorkoutUndo?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private var latestSessions: List<WorkoutSession> = emptyList()

    val uiState: StateFlow<ActiveWorkoutUiState> = combine(
        workoutRepository.sessionsFlow,
        workoutRepository.templatesFlow,
        exerciseRepository.exercisesFlow,
        restTimerController.state,
        preferencesStore.preferencesFlow,
        tickerFlow,
        livePrLabels,
        pendingUndo,
        feedbackMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val sessions = values[0] as List<WorkoutSession>
        latestSessions = sessions
        @Suppress("UNCHECKED_CAST")
        val templates = values[1] as List<com.abacatudo.fit.domain.model.WorkoutTemplate>
        @Suppress("UNCHECKED_CAST")
        val exercises = values[2] as List<Exercise>
        val timer = values[3] as RestTimerUiState
        val prefs = values[4] as FitPreferences
        val nowMs = values[5] as Long
        @Suppress("UNCHECKED_CAST")
        val prLabels = values[6] as Map<String, String>
        val undoItem = values[7] as ActiveWorkoutUndo?
        val feedback = values[8] as String?

        val current = sessions.firstOrNull { it.id == sessionId }
        val refs = current?.exercises?.mapNotNull { ex ->
            val id = ex.exerciseId ?: return@mapNotNull null
            WorkoutCalculators.computeLastReferenceForExercise(sessions, id)?.let { id to it }
        }?.toMap().orEmpty()

        val baseTpl = current?.templateId?.let { tid -> templates.firstOrNull { it.id == tid } }
        val targetRepsByExId = baseTpl?.exercises?.associate { it.exerciseId to it.targetRepsLabel }.orEmpty()
        val suggestions = current?.exercises?.mapNotNull { ex ->
            val id = ex.exerciseId ?: return@mapNotNull null
            WorkoutCalculators.computeProgressionSuggestion(
                sessions = sessions,
                exerciseId = id,
                trackingType = ex.trackingTypeSnapshot,
                targetRepsLabel = targetRepsByExId[id],
            )?.let { id to it }
        }?.toMap().orEmpty()
        val diff = if (current != null && baseTpl != null) {
            val curPairs = current.exercises.mapNotNull { se ->
                val eid = se.exerciseId ?: return@mapNotNull null
                eid to se.sets.count { it.setType != SetType.WARMUP }.coerceAtLeast(1)
            }
            val tplPairs = baseTpl.exercises.map { it.exerciseId to it.targetSetsCount.coerceAtLeast(1) }
            curPairs != tplPairs
        } else {
            false
        }

        val elapsed = current?.let { ((nowMs - it.startedAtEpochMs) / 1000L).toInt().coerceAtLeast(0) } ?: 0
        ActiveWorkoutUiState(
            session = current,
            allExercises = exercises,
            lastRefsByExerciseId = refs,
            suggestionsByExerciseId = suggestions,
            timerState = timer,
            preferences = prefs,
            elapsedSec = elapsed,
            hasStructuralDiffFromTemplate = diff,
            livePrLabelsBySetId = prLabels,
            pendingUndo = undoItem,
            feedbackMessage = feedback,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveWorkoutUiState())

    fun updateSessionMeta(title: String, notes: String, category: WorkoutCategory) {
        viewModelScope.launch {
            workoutRepository.updateSessionMeta(sessionId, title, notes, category)
        }
    }

    fun addExercise(exercise: Exercise, asSupersetWithLast: Boolean = false) {
        val current = uiState.value.session ?: return
        viewModelScope.launch {
            var ssGroup: String? = null
            if (asSupersetWithLast && current.exercises.isNotEmpty()) {
                val prev = current.exercises.last()
                ssGroup = prev.supersetGroupId ?: "ss_${UUID.randomUUID().toString().take(6)}".also { gid ->
                    workoutRepository.updateSessionExercise(prev.copy(supersetGroupId = gid))
                }
            }
            workoutRepository.addExerciseToSession(
                sessionId = sessionId,
                exercise = exercise,
                nextOrderIndex = current.exercises.size,
                supersetGroupId = ssGroup,
            )
        }
    }

    fun swapExercise(target: SessionExercise, replacement: Exercise) {
        viewModelScope.launch {
            workoutRepository.updateSessionExercise(
                target.copy(
                    exerciseId = replacement.id,
                    exerciseNameSnapshot = replacement.name,
                    trackingTypeSnapshot = replacement.trackingType,
                    muscleGroupSnapshot = replacement.primaryMuscle,
                ),
            )
            feedbackMessage.value = "Trocado por ${replacement.name}."
        }
    }

    fun addWarmupSets(ex: SessionExercise) {
        val prefs = uiState.value.preferences
        val seedWeight = ex.sets.firstOrNull { (it.weightKg ?: 0.0) > 0.0 }?.weightKg
            ?: ex.exerciseId?.let { uiState.value.lastRefsByExerciseId[it]?.weightKg }
            ?: 0.0
        val targets = QolCalculators.generateWarmupSets(seedWeight, prefs.quickWeightStepKg)
        viewModelScope.launch {
            ex.sets.sortedBy { it.orderIndex }.forEachIndexed { idx, existing ->
                workoutRepository.saveSet(existing.copy(orderIndex = idx + targets.size))
            }
            targets.forEachIndexed { idx, target ->
                workoutRepository.saveSet(
                    SessionSet(
                        id = "set_${UUID.randomUUID()}",
                        sessionExerciseId = ex.id,
                        orderIndex = idx,
                        setType = SetType.WARMUP,
                        weightKg = target.weightKg.takeIf { it > 0.0 },
                        reps = target.reps,
                        isCompleted = false,
                    ),
                )
            }
            feedbackMessage.value = "${targets.size} série(s) de aquecimento adicionada(s)."
        }
    }

    fun copyWeightToNextSets(ex: SessionExercise, sourceSet: SessionSet) {
        val weight = sourceSet.weightKg ?: return
        val targets = ex.sets.filter { it.orderIndex > sourceSet.orderIndex && !it.isCompleted }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            targets.forEach { target ->
                workoutRepository.saveSet(target.copy(weightKg = weight))
            }
            feedbackMessage.value = "Carga copiada para ${targets.size} série(s)."
        }
    }

    fun updateExerciseNotesAndRest(ex: SessionExercise, notes: String, restSec: Int) {
        viewModelScope.launch {
            workoutRepository.updateSessionExercise(ex.copy(notes = notes, restSec = restSec.coerceIn(10, 600)))
        }
    }

    fun removeExercise(sessionExerciseId: String) {
        val ex = uiState.value.session?.exercises?.firstOrNull { it.id == sessionExerciseId }
        viewModelScope.launch {
            workoutRepository.removeSessionExercise(sessionExerciseId)
            if (ex != null) {
                pendingUndo.value = ActiveWorkoutUndo.DeletedExercise(ex)
            }
        }
    }

    fun addSet(ex: SessionExercise) {
        viewModelScope.launch {
            workoutRepository.addSet(ex.id, ex.sets.size, ex.sets.lastOrNull())
        }
    }

    fun deleteSet(setId: String) {
        val target = uiState.value.session?.exercises?.flatMap { it.sets }?.firstOrNull { it.id == setId }
        viewModelScope.launch {
            workoutRepository.deleteSet(setId)
            livePrLabels.value = livePrLabels.value - setId
            if (target != null) {
                pendingUndo.value = ActiveWorkoutUndo.DeletedSet(target)
            }
        }
    }

    fun performUndo(action: ActiveWorkoutUndo) {
        pendingUndo.value = null
        viewModelScope.launch {
            when (action) {
                is ActiveWorkoutUndo.DeletedSet -> workoutRepository.saveSet(action.set)
                is ActiveWorkoutUndo.DeletedExercise -> {
                    workoutRepository.updateSessionExercise(action.exercise)
                    action.exercise.sets.forEach { workoutRepository.saveSet(it) }
                }
            }
        }
    }

    fun clearPendingUndo() {
        pendingUndo.value = null
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }

    fun updateSet(set: SessionSet) {
        viewModelScope.launch {
            workoutRepository.saveSet(set)
        }
    }

    fun applySuggestionToPendingSets(ex: SessionExercise, suggestion: ProgressionSuggestion) {
        val pendingWorking = ex.sets.filter { !it.isCompleted && it.setType == SetType.WORKING }
        val targets = pendingWorking.ifEmpty { listOfNotNull(ex.sets.firstOrNull { !it.isCompleted }) }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            targets.forEach { target ->
                workoutRepository.saveSet(
                    target.copy(
                        weightKg = suggestion.suggestedWeightKg ?: target.weightKg,
                        reps = suggestion.suggestedReps ?: target.reps,
                    ),
                )
            }
        }
    }

    fun applyWeightToPendingSets(ex: SessionExercise, weightKg: Double) {
        val pendingWorking = ex.sets.filter { !it.isCompleted && it.setType == SetType.WORKING }
        val targets = pendingWorking.ifEmpty { listOfNotNull(ex.sets.firstOrNull { !it.isCompleted }) }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            targets.forEach { target ->
                workoutRepository.saveSet(target.copy(weightKg = weightKg))
            }
        }
    }

    fun toggleSetCompleted(ex: SessionExercise, set: SessionSet) {
        val nextDone = !set.isCompleted
        val prefs = uiState.value.preferences
        val updated = set.copy(
            isCompleted = nextDone,
            completedAtEpochMs = if (nextDone) System.currentTimeMillis() else null,
        )
        viewModelScope.launch {
            workoutRepository.saveSet(updated)
            if (nextDone) {
                val prCheck = QolCalculators.detectLivePr(latestSessions, ex.exerciseId, updated)
                if (prCheck.isAnyPr) {
                    livePrLabels.value = livePrLabels.value + (set.id to prCheck.labelPtBr)
                    feedbackMessage.value = "${ex.exerciseNameSnapshot}: ${prCheck.labelPtBr}"
                }
                if (prefs.autoStartRestTimer) {
                    val sec = ex.restSec.takeIf { it > 0 } ?: prefs.defaultRestSec
                    restTimerController.start(sec, ex.exerciseNameSnapshot)
                }
            } else {
                livePrLabels.value = livePrLabels.value - set.id
            }
        }
    }

    fun cycleSetType(set: SessionSet) {
        updateSet(set.copy(setType = set.setType.next()))
    }

    fun updateEffort(set: SessionSet, type: EffortType?, value: Double?) {
        updateSet(set.copy(effortType = type, effortValue = value))
    }

    fun startTimer(seconds: Int, exerciseName: String) {
        restTimerController.start(seconds, exerciseName)
    }

    fun adjustTimer(deltaSec: Int) {
        restTimerController.adjust(deltaSec)
    }

    fun skipTimer() {
        restTimerController.skip()
    }

    fun finishWorkout(updateBaseTemplate: Boolean, onFinished: (String) -> Unit) {
        restTimerController.skip()
        viewModelScope.launch {
            workoutRepository.finishSession(sessionId, updateBaseTemplate)
            launch { cloudBackupCoordinator.triggerAutoBackupAfterWorkout() }
            onFinished(sessionId)
        }
    }

    fun discardWorkout(onDiscarded: () -> Unit) {
        restTimerController.skip()
        viewModelScope.launch {
            workoutRepository.discardSession(sessionId)
            onDiscarded()
        }
    }
}
