package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.SessionModel
import kotlinx.coroutines.flow.StateFlow

data class ActiveSessionSnapshot(
    val sessionId: String,
    val nomEnfant: String,
    val matiere: String,
    val lieu: String,
    val heureDebutLabel: String,
    val startedAtEpochMs: Long
)

interface ActiveSessionTracker {
    val activeSession: StateFlow<ActiveSessionSnapshot?>
    fun startTracking(session: SessionModel, startedAtEpochMs: Long)
    fun stopTracking()
}
