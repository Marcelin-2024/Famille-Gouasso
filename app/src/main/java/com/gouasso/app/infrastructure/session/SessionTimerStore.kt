package com.gouasso.app.infrastructure.session

import android.content.Context
import android.content.SharedPreferences
import com.gouasso.app.domain.repository.ActiveSessionSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionTimerStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeSession = MutableStateFlow(readFromPrefs())
    val activeSession: StateFlow<ActiveSessionSnapshot?> = _activeSession.asStateFlow()

    fun save(snapshot: ActiveSessionSnapshot) {
        prefs.edit()
            .putString(KEY_SESSION_ID, snapshot.sessionId)
            .putString(KEY_NOM_ENFANT, snapshot.nomEnfant)
            .putString(KEY_MATIERE, snapshot.matiere)
            .putString(KEY_LIEU, snapshot.lieu)
            .putString(KEY_HEURE_DEBUT, snapshot.heureDebutLabel)
            .putLong(KEY_STARTED_AT_MS, snapshot.startedAtEpochMs)
            .apply()
        _activeSession.value = snapshot
    }

    fun clear() {
        prefs.edit().clear().apply()
        _activeSession.value = null
    }

    private fun readFromPrefs(): ActiveSessionSnapshot? {
        val sessionId = prefs.getString(KEY_SESSION_ID, null) ?: return null
        val startedAt = prefs.getLong(KEY_STARTED_AT_MS, 0L)
        if (sessionId.isBlank() || startedAt <= 0L) return null
        return ActiveSessionSnapshot(
            sessionId = sessionId,
            nomEnfant = prefs.getString(KEY_NOM_ENFANT, "") ?: "",
            matiere = prefs.getString(KEY_MATIERE, "") ?: "",
            lieu = prefs.getString(KEY_LIEU, "Domicile famille") ?: "Domicile famille",
            heureDebutLabel = prefs.getString(KEY_HEURE_DEBUT, "") ?: "",
            startedAtEpochMs = startedAt
        )
    }

    companion object {
        private const val PREFS_NAME = "gouasso_active_session_prefs"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_NOM_ENFANT = "nom_enfant"
        private const val KEY_MATIERE = "matiere"
        private const val KEY_LIEU = "lieu"
        private const val KEY_HEURE_DEBUT = "heure_debut"
        private const val KEY_STARTED_AT_MS = "started_at_ms"
    }
}
