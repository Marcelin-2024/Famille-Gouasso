package com.gouasso.app.domain.model

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.serialization.Serializable

@Serializable
data class UiError(
    val title: String,
    val message: String,
    val actionLabel: String,
    val severity: String = "error" // info | warning | error
)

object ErrorMapper {

    fun isDuplicateKeyError(throwable: Throwable?): Boolean {
        if (throwable == null) return false
        val firestoreEx = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreEx != null && firestoreEx.code == FirebaseFirestoreException.Code.ALREADY_EXISTS) {
            return true
        }
        val functionsEx = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseFunctionsException>()
            .firstOrNull()
        if (functionsEx != null && functionsEx.code == FirebaseFunctionsException.Code.ALREADY_EXISTS) {
            return true
        }
        val msg = throwable.message?.lowercase().orEmpty()
        return msg.contains("already exists") ||
            msg.contains("already_exists") ||
            msg.contains("déjà postulé") ||
            msg.contains("duplicate") ||
            msg.contains("unique_encadreur_offre")
    }

    fun map(throwable: Throwable?, defaultTitle: String = "Une erreur est survenue"): UiError {
        if (throwable == null) {
            return UiError(
                title = defaultTitle,
                message = "Une difficulté inattendue s'est produite. Veuillez réessayer.",
                actionLabel = "Réessayer",
                severity = "error"
            )
        }

        val firestoreException = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val functionsException = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseFunctionsException>()
            .firstOrNull()
        val authException = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseAuthException>()
            .firstOrNull()
        val networkException = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseNetworkException>()
            .firstOrNull()

        val firestoreCodeName = firestoreException?.let { it.code.name }
        val functionsCodeName = functionsException?.let { it.code.name }
        val authErrorCode = authException?.errorCode

        val rawMessage = (
            functionsException?.message
                ?: firestoreException?.message
                ?: authException?.message
                ?: throwable.message
            )?.trim().orEmpty()
        val msg = rawMessage.lowercase()

        if (networkException != null ||
            firestoreCodeName == "UNAVAILABLE" ||
            functionsCodeName == "UNAVAILABLE" ||
            msg.contains("unable to resolve host") ||
            msg.contains("connectexception") ||
            msg.contains("unknownhostexception") ||
            msg.contains("failed to connect") ||
            msg.contains("network") ||
            msg.contains("timeout")
        ) {
            return UiError(
                title = "Connexion réseau impossible",
                message = "Impossible de joindre les serveurs Firebase. Vérifiez votre connexion Internet et réessayez.",
                actionLabel = "Réessayer",
                severity = "warning"
            )
        }

        if (firestoreCodeName == "RESOURCE_EXHAUSTED" ||
            functionsCodeName == "RESOURCE_EXHAUSTED" ||
            msg.contains("rate limit") ||
            msg.contains("too many requests") ||
            msg.contains("429")
        ) {
            return UiError(
                title = "Trop de tentatives",
                message = "Vous avez effectué plusieurs demandes en peu de temps. Veuillez patienter avant de réessayer.",
                actionLabel = "Patienter",
                severity = "warning"
            )
        }

        if (authErrorCode == "ERROR_EMAIL_ALREADY_IN_USE" ||
            authErrorCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ||
            msg.contains("already registered") ||
            msg.contains("user_already_exists")
        ) {
            return UiError(
                title = "Compte déjà existant",
                message = "Un compte Gouasso est déjà associé à cette adresse e-mail. Veuillez vous connecter.",
                actionLabel = "Se connecter",
                severity = "info"
            )
        }

        if (authErrorCode == "ERROR_USER_DISABLED") {
            return UiError(
                title = "Compte désactivé",
                message = "Ce compte utilisateur a été désactivé. Contactez l'administration Gouasso.",
                actionLabel = "Compris",
                severity = "error"
            )
        }

        if (firestoreCodeName == "UNAUTHENTICATED" ||
            functionsCodeName == "UNAUTHENTICATED" ||
            msg.contains("utilisateur non authentifié") ||
            msg.contains("unauthenticated") ||
            msg.contains("must be signed in")
        ) {
            return UiError(
                title = "Session expirée",
                message = "Votre session d'authentification n'est plus valide. Veuillez vous reconnecter avec Google.",
                actionLabel = "Se reconnecter",
                severity = "warning"
            )
        }

        if (firestoreCodeName == "PERMISSION_DENIED" ||
            functionsCodeName == "PERMISSION_DENIED" ||
            msg.contains("permission_denied") ||
            msg.contains("permission denied") ||
            msg.contains("insufficient permissions")
        ) {
            return UiError(
                title = "Accès refusé",
                message = if (rawMessage.isNotBlank() && !msg.contains("missing or insufficient permissions")) {
                    rawMessage
                } else {
                    "Opération refusée par les règles de sécurité Firestore : $rawMessage"
                },
                actionLabel = "Réessayer",
                severity = "error"
            )
        }

        if (isDuplicateKeyError(throwable)) {
            return UiError(
                title = "Doublon détecté",
                message = if (msg.contains("unique_encadreur_offre") || msg.contains("déjà postulé")) {
                    "Vous avez déjà postulé à cette offre."
                } else {
                    "Cet enregistrement existe déjà."
                },
                actionLabel = "Compris",
                severity = "info"
            )
        }

        if (firestoreCodeName == "FAILED_PRECONDITION" ||
            functionsCodeName == "FAILED_PRECONDITION" ||
            functionsCodeName == "INVALID_ARGUMENT"
        ) {
            return UiError(
                title = defaultTitle,
                message = rawMessage.ifBlank { "Condition métier non remplie pour cette action." },
                actionLabel = "Corriger",
                severity = "warning"
            )
        }

        return if (rawMessage.isNotBlank()) {
            UiError(
                title = defaultTitle,
                message = rawMessage,
                actionLabel = "Réessayer",
                severity = "error"
            )
        } else {
            UiError(
                title = defaultTitle,
                message = "$defaultTitle (${throwable::class.simpleName})",
                actionLabel = "Réessayer",
                severity = "error"
            )
        }
    }
}
