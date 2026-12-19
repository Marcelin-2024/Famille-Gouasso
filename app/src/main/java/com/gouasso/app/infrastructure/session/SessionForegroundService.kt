package com.gouasso.app.infrastructure.session

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.gouasso.app.domain.usecase.session.GetElapsedSessionTimeUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SessionForegroundService : Service() {

    @Inject lateinit var sessionTimerStore: SessionTimerStore
    @Inject lateinit var notificationManager: SessionNotificationManager
    @Inject lateinit var getElapsedSessionTimeUseCase: GetElapsedSessionTimeUseCase

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServiceCleanly()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val snapshot = sessionTimerStore.activeSession.value
                if (snapshot == null) {
                    stopServiceCleanly()
                    return START_NOT_STICKY
                }
                isRunning = true
                val elapsed = getElapsedSessionTimeUseCase(snapshot.startedAtEpochMs)
                val formatted = getElapsedSessionTimeUseCase.formatElapsed(elapsed)
                val notification = notificationManager.buildNotification(snapshot, formatted)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        SessionNotificationManager.NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(SessionNotificationManager.NOTIFICATION_ID, notification)
                }

                startTickerIfNeeded()
            }
        }
        return START_STICKY
    }

    private fun startTickerIfNeeded() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            while (isActive) {
                val snapshot = sessionTimerStore.activeSession.value
                if (snapshot == null) {
                    stopServiceCleanly()
                    break
                }
                val elapsedMs = getElapsedSessionTimeUseCase(snapshot.startedAtEpochMs)
                val formatted = getElapsedSessionTimeUseCase.formatElapsed(elapsedMs)
                notificationManager.updateNotification(snapshot, formatted)
                delay(1000L)
            }
        }
    }

    private fun stopServiceCleanly() {
        tickerJob?.cancel()
        tickerJob = null
        isRunning = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        isRunning = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.gouasso.app.action.START_SESSION_TIMER"
        const val ACTION_STOP = "com.gouasso.app.action.STOP_SESSION_TIMER"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun startIntent(context: Context): Intent =
            Intent(context, SessionForegroundService::class.java).apply {
                action = ACTION_START
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, SessionForegroundService::class.java).apply {
                action = ACTION_STOP
            }
    }
}
