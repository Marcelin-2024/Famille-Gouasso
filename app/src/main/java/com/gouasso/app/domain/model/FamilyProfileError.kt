package com.gouasso.app.domain.model

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException

/**
 * Erreurs typées liées au profil familial Firestore afin de distinguer clairement
 * les erreurs métier (rôle encadreur, compte suspendu) des erreurs techniques récupérables
 * (réseau, permission Firestore, doublon, etc.) sans jamais perdre la session Auth.
 */
sealed class FamilyProfileException(
    override val message: String,
    override val cause: Throwable? = null
) : Exception(message, cause) {
    class RoleMismatchEncadreur(
        message: String = "Ce compte Google est associé à l'espace Encadreur. Utilisez l'application Gouasso Encadreur ou connectez-vous avec un compte Famille."
    ) : FamilyProfileException(message)

    class AccountSuspended(
        message: String = "Votre compte famille est actuellement suspendu."
    ) : FamilyProfileException(message)

    class NetworkUnavailable(
        message: String = "Connexion Internet indisponible. Votre compte est conservé : vérifiez votre réseau et relancez l'enregistrement du profil.",
        cause: Throwable? = null
    ) : FamilyProfileException(message, cause)

    class PermissionDenied(
        message: String = "Enregistrement refusé par les règles de sécurité Firestore (PERMISSION_DENIED). Vérifiez que les règles Firestore à jour sont déployées pour la base ai-studio-android-gouasso-90fc5c6e-01bc-4388-ac1a-7efef19d1d96.",
        cause: Throwable? = null
    ) : FamilyProfileException(message, cause)

    class AlreadyExists(
        message: String = "Un profil famille existe déjà pour ce compte.",
        cause: Throwable? = null
    ) : FamilyProfileException(message, cause)

    class MissingProfile(
        message: String = "Votre compte est authentifié, mais votre profil famille n'a pas encore été créé dans Firestore."
    ) : FamilyProfileException(message)

    class Unknown(
        message: String,
        cause: Throwable? = null
    ) : FamilyProfileException(message, cause)
}

object FamilyProfileErrorClassifier {
    fun classify(throwable: Throwable): FamilyProfileException {
        if (throwable is FamilyProfileException) return throwable

        val firestoreEx = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val networkEx = generateSequence(throwable) { it.cause }
            .filterIsInstance<FirebaseNetworkException>()
            .firstOrNull()

        val msg = throwable.message?.lowercase().orEmpty()

        return when {
            networkEx != null ||
                firestoreEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                msg.contains("unable to resolve host") ||
                msg.contains("network") ||
                msg.contains("timeout") -> {
                FamilyProfileException.NetworkUnavailable(cause = throwable)
            }
            firestoreEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                msg.contains("permission_denied") ||
                msg.contains("missing or insufficient permissions") -> {
                FamilyProfileException.PermissionDenied(cause = throwable)
            }
            firestoreEx?.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ||
                msg.contains("already_exists") ||
                msg.contains("already exists") -> {
                FamilyProfileException.AlreadyExists(cause = throwable)
            }
            else -> {
                FamilyProfileException.Unknown(
                    message = ErrorMapper.map(throwable, "Échec d'enregistrement du profil famille").message,
                    cause = throwable
                )
            }
        }
    }
}
