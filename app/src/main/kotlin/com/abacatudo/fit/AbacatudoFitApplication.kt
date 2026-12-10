package com.abacatudo.fit

import android.app.Application
import com.abacatudo.fit.core.shortcut.FitShortcutManager
import com.abacatudo.fit.core.sync.CloudBackupScheduler
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.YearMonth

class AbacatudoFitApplication : Application() {
    lateinit var container: AbacatudoFitAppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AbacatudoFitAppContainer(this)
        container.appUpdateManager.cleanupInstalledUpdates()
        container.restTimerController.restoreIfRunning()
        CloudBackupScheduler.ensurePeriodicScheduled(this)

        appScope.launch {
            container.zipBackupManager.cleanupTempBackupCache()
            container.catalogSeeder.ensureSeeded()
            container.socialCheckinRepository.flushPendingCheckins()
        }

        appScope.launch {
            container.connectivityObserver.observeIsOnline()
                .drop(1)
                .collect { online ->
                    if (online) {
                        container.socialCheckinRepository.flushPendingCheckins()
                        container.cloudBackupCoordinator.triggerAutoBackupOnAppOpen()
                    }
                }
        }

        appScope.launch {
            combine(
                container.workoutRepository.sessionsFlow,
                container.workoutRepository.templatesFlow,
                container.settingsDataStore.preferencesFlow,
            ) { sessions, templates, prefs ->
                val summary = WorkoutCalculators.computeConsistencySummary(
                    sessions = sessions,
                    month = YearMonth.now(),
                    weeklyGoal = prefs.weeklyWorkoutGoal,
                )
                val active = sessions.firstOrNull { it.finishedAtEpochMs == null }
                val lastUsedTpl = sessions
                    .filter { it.finishedAtEpochMs != null && !it.templateId.isNullOrBlank() }
                    .maxByOrNull { it.finishedAtEpochMs ?: 0L }
                    ?.templateId
                    ?.let { tid -> templates.firstOrNull { it.id == tid } }
                    ?: templates.firstOrNull()

                FitShortcutManager.WidgetSnapshot(
                    workoutsThisWeek = summary.workoutsThisWeek,
                    weeklyGoal = summary.weeklyGoal,
                    hasActiveSession = active != null,
                    activeSessionTitle = active?.title,
                    lastTemplateId = lastUsedTpl?.id,
                    lastTemplateName = lastUsedTpl?.name,
                )
            }
                .distinctUntilChanged()
                .collect { snapshot ->
                    FitShortcutManager.refreshShortcutsAndWidgets(this@AbacatudoFitApplication, snapshot)
                }
        }
    }
}
