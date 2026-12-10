package com.abacatudo.fit

import android.Manifest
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
import com.abacatudo.fit.ui.AbacatudoFitApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var askedNotificationOnce = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AbacatudoFitApplication).container

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    container.appUpdateManager.checkOnAppOpen()
                    lifecycleScope.launch {
                        container.supabaseClient.refreshSessionIfNeeded()
                        container.socialCheckinRepository.flushPendingCheckins()
                        container.cloudBackupCoordinator.triggerAutoBackupOnAppOpen()
                    }
                }
            },
        )

        setContent {
            AbacatudoFitApp(
                container = container,
                onRequestNotificationPermissionIfNeeded = ::requestNotificationPermissionIfNeeded,
            )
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
