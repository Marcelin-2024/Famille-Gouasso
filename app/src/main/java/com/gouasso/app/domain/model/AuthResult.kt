package com.gouasso.app.domain.model

/**
 * Encapsule le résultat des opérations d'authentification Firebase.
 */
sealed class AuthResult<out T> {
    data class Success<out T>(val data: T) : AuthResult<T>()
    data class EmailConfirmationRequired(
        val email: String,
        val message: String = "Compte créé ! Veuillez confirmer votre adresse e-mail via le lien envoyé à $email avant de vous connecter."
    ) : AuthResult<Nothing>()
    data class EmailNotConfirmed(
        val email: String,
        val message: String = "Votre adresse e-mail n'est pas encore confirmée. Vérifiez votre boîte mail ou renvoyez le lien."
    ) : AuthResult<Nothing>()
    data class UserCollision(
        val message: String = "Un compte existe déjà avec cette adresse email."
    ) : AuthResult<Nothing>()
    data class Error(
        val message: String,
        val throwable: Throwable? = null
    ) : AuthResult<Nothing>()
}
