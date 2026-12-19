package com.gouasso.app.infrastructure.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.gouasso.app.MainActivity
import com.gouasso.app.R
import com.gouasso.app.domain.repository.ActiveSessionSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionNotificationManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val manager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Séances en cours",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notification persistante affichée pendant le déroulement d'un cours"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun buildNotification(snapshot: ActiveSessionSnapshot, formattedElapsed: String): Notification {
        ensureChannel()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Séance en cours • ${snapshot.matiere}")
            .setContentText("Élève : ${snapshot.nomEnfant} • $formattedElapsed")
            .setSubText("Démarrée à ${snapshot.heureDebutLabel}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun updateNotification(snapshot: ActiveSessionSnapshot, formattedElapsed: String) {
        manager.notify(NOTIFICATION_ID, buildNotification(snapshot, formattedElapsed))
    }

    companion object {
        const val CHANNEL_ID = "gouasso_active_session_channel"
        const val NOTIFICATION_ID = 4201
    }
}
