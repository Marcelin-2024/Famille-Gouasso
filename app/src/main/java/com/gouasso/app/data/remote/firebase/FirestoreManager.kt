package com.gouasso.app.data.remote.firebase

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    GET,
    LIST,
    WRITE
}

@Serializable
data class FirebaseProviderSnapshot(
    val providerId: String,
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null
)

@Serializable
data class FirebaseAuthContextSnapshot(
    val userId: String? = null,
    val email: String? = null,
    val emailVerified: Boolean? = null,
    val isAnonymous: Boolean? = null,
    val tenantId: String? = null,
    val providerInfo: List<FirebaseProviderSnapshot> = emptyList()
)

@Serializable
data class FirestoreErrorPayload(
    val error: String,
    val operationType: String,
    val path: String?,
    val authInfo: FirebaseAuthContextSnapshot
)

@Singleton
class FirestoreManager @Inject constructor(
    val db: FirebaseFirestore,
    val auth: FirebaseAuth,
    val functions: FirebaseFunctions
) {
    private val json = Json { encodeDefaults = true }

    val currentUserId: String?
        get() = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    val currentUserEmail: String?
        get() = auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() }

    fun requireUserId(): String =
        currentUserId ?: throw IllegalStateException("Utilisateur non authentifié. Connectez-vous avec Google.")

    fun logFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String?
    ) {
        val user = auth.currentUser
        val providers = user?.providerData?.map { profile ->
            FirebaseProviderSnapshot(
                providerId = profile.providerId,
                displayName = profile.displayName,
                email = profile.email,
                photoUrl = profile.photoUrl?.toString()
            )
        }.orEmpty()

        val payload = FirestoreErrorPayload(
            error = error.message ?: error::class.simpleName.orEmpty(),
            operationType = operationType.name.lowercase(),
            path = path,
            authInfo = FirebaseAuthContextSnapshot(
                userId = user?.uid,
                email = user?.email,
                emailVerified = user?.isEmailVerified,
                isAnonymous = user?.isAnonymous,
                tenantId = user?.tenantId,
                providerInfo = providers
            )
        )
        val encoded = runCatching { json.encodeToString(payload) }
            .getOrElse { "${operationType.name} on $path failed: ${error.message}" }
        Log.e(TAG, "Firestore Error: $encoded", error)
    }

    companion object {
        private const val TAG = "FirestoreManager"

        const val COLLECTION_ENCADREURS = "encadreurs"
        const val COLLECTION_FAMILLES = "familles"
        const val COLLECTION_ENFANTS = "enfants"
        const val COLLECTION_OFFRES = "offres_familles"
        const val COLLECTION_CANDIDATURES = "candidatures"
        const val COLLECTION_DEMANDES_ENCADREMENT = "demandes_encadrement"
        const val COLLECTION_DEMANDES_PLANNING = "demandes_planning"
        const val COLLECTION_PLANNINGS = "plannings"
        const val COLLECTION_SESSIONS = "sessions"
        const val COLLECTION_SESSION_OTPS = "session_otps"
        const val COLLECTION_NOTIFICATIONS = "notifications"
        const val COLLECTION_TARIFS = "tarifs"
        const val COLLECTION_TRANSACTIONS = "transactions"
        const val COLLECTION_RETRAITS = "retraits"
        const val COLLECTION_WALLET_LEDGER_EVENTS = "wallet_ledger_events"

        fun formatTimestampIso(ts: Timestamp?): String {
            if (ts == null) return ""
            return DateTimeFormatter.ISO_INSTANT.format(
                Instant.ofEpochSecond(ts.seconds, ts.nanoseconds.toLong())
            )
        }

        fun formatTimestampOrEmpty(raw: Any?): String = when (raw) {
            is Timestamp -> formatTimestampIso(raw)
            is String -> raw
            else -> ""
        }

        fun currentDateIso(): String =
            DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC).format(Instant.now())
    }
}
