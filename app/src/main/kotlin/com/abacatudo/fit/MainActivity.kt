package com.abacatudo.fit

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.abacatudo.fit.core.shortcut.FitShortcutManager
import com.abacatudo.fit.ui.AbacatudoFitApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

sealed interface FitLaunchAction {
    data object StartFreeWorkout : FitLaunchAction
    data class StartTemplate(val templateId: String?) : FitLaunchAction
}

class MainActivity : ComponentActivity() {

    private var askedNotificationOnce = false
    private val pendingLaunchAction = MutableStateFlow<FitLaunchAction?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcutIntent(intent)
        val container = (application as AbacatudoFitApplication).container

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    container.appUpdateManager.checkOnAppOpen()
                    lifecycleScope.launch {
                        container.supabaseClient.refreshSessionIfNeeded()
                        val session = container.settingsDataStore.getSession()
                        if (session != null && session.accessToken.isNotBlank()) {
                            val config = container.settingsDataStore.getRuntimeConfig()
                            container.supabaseRealtimeClient.connect(config, session.accessToken)
                            container.socialHubRepository.refreshAll()
                        }
                        container.socialCheckinRepository.flushPendingCheckins()
                        container.cloudBackupCoordinator.triggerAutoBackupOnAppOpen()
                    }
                } else if (event == Lifecycle.Event.ON_STOP) {
                    container.supabaseRealtimeClient.disconnect()
                }
            },
        )

        setContent {
            AbacatudoFitApp(
                container = container,
                onRequestNotificationPermissionIfNeeded = ::requestNotificationPermissionIfNeeded,
                pendingLaunchActionFlow = pendingLaunchAction,
                onConsumeLaunchAction = { pendingLaunchAction.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        when (intent?.action) {
            FitShortcutManager.ACTION_START_FREE_WORKOUT -> {
                pendingLaunchAction.value = FitLaunchAction.StartFreeWorkout
                intent.action = null
            }
            FitShortcutManager.ACTION_START_LAST_TEMPLATE -> {
                val tid = intent.getStringExtra(FitShortcutManager.EXTRA_TEMPLATE_ID)
                pendingLaunchAction.value = FitLaunchAction.StartTemplate(tid)
                intent.action = null
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (askedNotificationOnce || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            askedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
