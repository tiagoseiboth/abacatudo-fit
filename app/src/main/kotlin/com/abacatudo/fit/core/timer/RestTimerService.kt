package com.abacatudo.fit.core.timer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.abacatudo.fit.AbacatudoFitApplication
import com.abacatudo.fit.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RestTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var finishWatchJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        val app = application as? AbacatudoFitApplication
        val controller = app?.container?.restTimerController

        when (intent?.action) {
            ACTION_MINUS_15 -> {
                controller?.adjust(-15)
                val st = controller?.state?.value
                if (st == null || !st.isRunning) {
                    stopForegroundAndSelf()
                } else {
                    promoteForeground(st.endEpochMs, st.exerciseName)
                }
                return START_NOT_STICKY
            }
            ACTION_PLUS_30 -> {
                controller?.adjust(30)
                val st = controller?.state?.value
                if (st != null && st.isRunning) {
                    promoteForeground(st.endEpochMs, st.exerciseName)
                }
                return START_NOT_STICKY
            }
            ACTION_SKIP -> {
                controller?.skip()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                val endEpochMs = intent?.getLongExtra(EXTRA_END_EPOCH_MS, 0L) ?: 0L
                val exerciseName = intent?.getStringExtra(EXTRA_EXERCISE_NAME).orEmpty()
                if (endEpochMs <= System.currentTimeMillis()) {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
                promoteForeground(endEpochMs, exerciseName)
                scheduleFinishAlert(endEpochMs, exerciseName)
                return START_NOT_STICKY
            }
        }
    }

    private fun promoteForeground(endEpochMs: Long, exerciseName: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val minusIntent = actionPendingIntent(ACTION_MINUS_15, 1)
        val plusIntent = actionPendingIntent(ACTION_PLUS_30, 2)
        val skipIntent = actionPendingIntent(ACTION_SKIP, 3)

        val title = if (exerciseName.isBlank()) "Descanso entre séries" else "Descanso • $exerciseName"
        val notification = NotificationCompat.Builder(this, CHANNEL_TIMER_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText("Toque para voltar ao treino")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(endEpochMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .addAction(0, "-15s", minusIntent)
            .addAction(0, "+30s", plusIntent)
            .addAction(0, "Pular", skipIntent)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID_RUNNING, notification, fgsType)
        }
    }

    private fun scheduleFinishAlert(endEpochMs: Long, exerciseName: String) {
        finishWatchJob?.cancel()
        finishWatchJob = serviceScope.launch {
            val waitMs = (endEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
            if (waitMs > 0L) delay(waitMs)
            val app = application as? AbacatudoFitApplication
            val prefs = app?.container?.settingsDataStore?.getPreferences()
            fireCompletionNotificationAndFeedback(
                exerciseName = exerciseName,
                soundEnabled = prefs?.restSoundEnabled ?: true,
                vibrationEnabled = prefs?.restVibrationEnabled ?: true,
            )
            app?.container?.restTimerController?.completeNow(emitAlert = true)
            stopForegroundAndSelf()
        }
    }

    private fun fireCompletionNotificationAndFeedback(
        exerciseName: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
    ) {
        if (soundEnabled) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(applicationContext, uri)
                ringtone?.play()
            }
        }
        if (vibrationEnabled) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.vibrate(VibrationEffect.createOneShot(450L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = if (exerciseName.isBlank()) {
            "Hora da próxima série!"
        } else {
            "Descanso concluído para $exerciseName."
        }
        val doneNotif = NotificationCompat.Builder(this, CHANNEL_DONE_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Descanso finalizado")
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID_DONE, doneNotif) }
    }

    private fun actionPendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, RestTimerService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopForegroundAndSelf() {
        finishWatchJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannels() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val timerChannel = NotificationChannel(
            CHANNEL_TIMER_ID,
            "Timer de descanso ativo",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Contagem regressiva de descanso entre séries na tela bloqueada"
            setShowBadge(false)
        }
        val doneChannel = NotificationChannel(
            CHANNEL_DONE_ID,
            "Fim do descanso",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Aviso quando o descanso entre séries termina"
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
        }
        manager.createNotificationChannel(timerChannel)
        manager.createNotificationChannel(doneChannel)
    }

    override fun onDestroy() {
        finishWatchJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_TIMER_ID = "fit_rest_timer_running"
        private const val CHANNEL_DONE_ID = "fit_rest_timer_done"
        private const val NOTIFICATION_ID_RUNNING = 4101
        private const val NOTIFICATION_ID_DONE = 4102

        const val EXTRA_END_EPOCH_MS = "extra_end_epoch_ms"
        const val EXTRA_EXERCISE_NAME = "extra_exercise_name"
        const val ACTION_MINUS_15 = "com.abacatudo.fit.action.TIMER_MINUS_15"
        const val ACTION_PLUS_30 = "com.abacatudo.fit.action.TIMER_PLUS_30"
        const val ACTION_SKIP = "com.abacatudo.fit.action.TIMER_SKIP"
        const val ACTION_STOP = "com.abacatudo.fit.action.TIMER_STOP"

        fun createBridge(context: Context): RestTimerServiceBridge = object : RestTimerServiceBridge {
            override fun startOrUpdate(endEpochMs: Long, totalSec: Int, exerciseName: String) {
                val intent = Intent(context, RestTimerService::class.java).apply {
                    putExtra(EXTRA_END_EPOCH_MS, endEpochMs)
                    putExtra(EXTRA_EXERCISE_NAME, exerciseName)
                }
                runCatching { context.startForegroundService(intent) }
            }

            override fun stop() {
                val intent = Intent(context, RestTimerService::class.java).apply {
                    action = ACTION_STOP
                }
                runCatching { context.stopService(intent) }
            }
        }
    }
}
