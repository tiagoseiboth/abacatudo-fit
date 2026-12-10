package com.abacatudo.fit

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class AbacatudoFitApplication : Application() {
    lateinit var container: AbacatudoFitAppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AbacatudoFitAppContainer(this)
        container.appUpdateManager.cleanupInstalledUpdates()
        container.restTimerController.restoreIfRunning()

        appScope.launch {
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
    }
}
