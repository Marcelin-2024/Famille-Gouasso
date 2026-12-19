package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.AuthResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class OnboardingProfile(
    val nom: String,
    val prenom: String,
    val telephone: String? = null,
    val localisation: String? = null,
    val adresse: String? = null,
    val matieres: List<String> = emptyList(),
    val niveaux: List<String> = emptyList(),
    val bio: String? = null
)

/**
 * Contrat d'interface du dépôt d'authentification Firebase (Google Sign-In via Credential Manager).
 */
interface AuthRepository {
    val currentUserId: String?
    val isAuthenticatedFlow: Flow<Boolean>

    /**
     * Vrai tant que l'écriture initiale du profil famille dans Firestore est en cours
     * afin d'éviter toute condition de course avec la restauration de session.
     */
    val isOnboardingWriteInProgress: StateFlow<Boolean>

    /**
     * Conserve les informations saisies par le parent si Firebase Authentication réussit
     * mais que l'enregistrement Firestore échoue, afin de permettre une reprise sans recréer le compte.
     */
    val pendingOnboardingProfile: StateFlow<OnboardingProfile?>

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        onboarding: OnboardingProfile? = null
    ): AuthResult<String>

    fun clearPendingOnboarding()

    suspend fun logout()
}
