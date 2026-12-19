package com.gouasso.app.data.repository

import com.gouasso.app.data.remote.firebase.FamilyFirestoreDataSource
import com.gouasso.app.data.remote.firebase.FirebaseAuthManager
import com.gouasso.app.domain.model.AuthResult
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.FamilyProfileErrorClassifier
import com.gouasso.app.domain.model.FamilyProfileException
import com.gouasso.app.domain.repository.AuthRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepositoryImpl @Inject constructor(
    private val authManager: FirebaseAuthManager,
    private val familyFirestoreDataSource: FamilyFirestoreDataSource
) : AuthRepository {

    private val _isOnboardingWriteInProgress = MutableStateFlow(false)
    override val isOnboardingWriteInProgress: StateFlow<Boolean> =
        _isOnboardingWriteInProgress.asStateFlow()

    private val _pendingOnboardingProfile = MutableStateFlow<OnboardingProfile?>(null)
    override val pendingOnboardingProfile: StateFlow<OnboardingProfile?> =
        _pendingOnboardingProfile.asStateFlow()

    override val currentUserId: String?
        get() = authManager.currentUserId

    override val isAuthenticatedFlow: Flow<Boolean> =
        authManager.authUserFlow.map { user -> user != null }

    override suspend fun signInWithGoogleIdToken(
        idToken: String,
        onboarding: OnboardingProfile?
    ): AuthResult<String> {
        // 1. Conserver les données du formulaire avant la bascule authUserFlow
        _pendingOnboardingProfile.value = onboarding
        _isOnboardingWriteInProgress.value = true
        return try {
            // Étape 1 : Authentification Firebase
            val firebaseUser = authManager.signInWithGoogleIdToken(idToken)
            val uid = firebaseUser.uid
            val email = firebaseUser.email?.trim().orEmpty()
            if (email.isBlank()) {
                _pendingOnboardingProfile.value = null
                authManager.signOut()
                return AuthResult.Error("Adresse e-mail Google introuvable pour ce compte.")
            }

            // Étapes 2-4 : Vérifier rôle, créer/mettre à jour familles/{uid}, relire pour confirmer
            familyFirestoreDataSource.createOrUpdateOnboardingProfile(
                uid = uid,
                email = email,
                defaultDisplayName = firebaseUser.displayName,
                defaultPhone = firebaseUser.phoneNumber,
                photoUrl = firebaseUser.photoUrl?.toString(),
                onboarding = onboarding
            )

            // Confirmation effective : on peut libérer les données temporaires d'onboarding
            _pendingOnboardingProfile.value = null
            AuthResult.Success(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FamilyProfileException.RoleMismatchEncadreur) {
            _pendingOnboardingProfile.value = null
            runCatching { authManager.signOut() }
            AuthResult.Error(e.message, e)
        } catch (e: FamilyProfileException.AccountSuspended) {
            _pendingOnboardingProfile.value = null
            runCatching { authManager.signOut() }
            AuthResult.Error(e.message, e)
        } catch (e: Exception) {
            val classified = FamilyProfileErrorClassifier.classify(e)
            if (authManager.currentUserId != null) {
                // Firebase Auth a réussi mais Firestore a échoué :
                // NE PAS déconnecter et NE PAS perdre les infos saisies -> reprise dans l'écran ProfileIncomplete
                AuthResult.Error(
                    message = classified.message,
                    throwable = classified
                )
            } else {
                // Échec pur d'authentification Google/Firebase Auth
                AuthResult.Error(
                    message = ErrorMapper.map(e, "Échec de la connexion Google").message,
                    throwable = e
                )
            }
        } finally {
            _isOnboardingWriteInProgress.value = false
        }
    }

    override fun clearPendingOnboarding() {
        _pendingOnboardingProfile.value = null
    }

    override suspend fun logout() {
        _pendingOnboardingProfile.value = null
        _isOnboardingWriteInProgress.value = false
        authManager.signOut()
    }
}
