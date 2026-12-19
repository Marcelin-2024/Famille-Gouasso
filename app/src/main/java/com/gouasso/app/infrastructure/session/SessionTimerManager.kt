package com.gouasso.app.infrastructure.session

import android.content.Context
import androidx.core.content.ContextCompat
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.ActiveSessionSnapshot
import com.gouasso.app.domain.repository.ActiveSessionTracker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionTimerManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: SessionTimerStore
) : ActiveSessionTracker {

    override val activeSession: StateFlow<ActiveSessionSnapshot?> = store.activeSession

    override fun startTracking(session: SessionModel, startedAtEpochMs: Long) {
        val current = store.activeSession.value
        if (current != null && current.sessionId == session.id && SessionForegroundService.isRunning) {
            return
        }

        val heureLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(startedAtEpochMs))
        val snapshot = ActiveSessionSnapshot(
            sessionId = session.id,
            nomEnfant = session.nomEnfant,
            matiere = session.matiere,
            lieu = session.lieu,
            heureDebutLabel = heureLabel,
            startedAtEpochMs = startedAtEpochMs
        )
        store.save(snapshot)

        if (!SessionForegroundService.isRunning) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    SessionForegroundService.startIntent(context)
                )
            }
        }
    }

    override fun stopTracking() {
        store.clear()
        if (SessionForegroundService.isRunning) {
            runCatching {
                context.startService(SessionForegroundService.stopIntent(context))
            }
        }
    }
}
