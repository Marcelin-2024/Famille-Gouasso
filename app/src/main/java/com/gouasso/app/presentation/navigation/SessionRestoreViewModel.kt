package com.gouasso.app.presentation.navigation

import androidx.lifecycle.ViewModel
import com.gouasso.app.domain.model.FamilyProfileException
import com.gouasso.app.domain.model.StatutFamille
import com.gouasso.app.domain.repository.AuthRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import com.gouasso.app.domain.usecase.famille.CreateFamilyProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import javax.inject.Inject

sealed interface RoleCheckState {
    data object Loading : RoleCheckState
    data object Allowed : RoleCheckState
    data class Blocked(val message: String) : RoleCheckState
    data class ProfileIncomplete(
        val title: String,
        val message: String,
        val pendingProfile: OnboardingProfile? = null
    ) : RoleCheckState
}

@HiltViewModel
class SessionRestoreViewModel @Inject constructor(
    private val createFamilyProfileUseCase: CreateFamilyProfileUseCase,
    private val authRepository: AuthRepository
) : ViewModel() {

    suspend fun verifyFamilyRole(): RoleCheckState {
        // Attendre la fin effective de l'écriture onboarding initiée par AuthRepository
        // pour éviter toute condition de course entre Auth et SessionRestore.
        authRepository.isOnboardingWriteInProgress.first { !it }
        return ensureOrRetryProfile(authRepository.pendingOnboardingProfile.value)
    }

    suspend fun retryProfileCreation(onboarding: OnboardingProfile?): RoleCheckState {
        return ensureOrRetryProfile(onboarding ?: authRepository.pendingOnboardingProfile.value)
    }

    private suspend fun ensureOrRetryProfile(onboarding: OnboardingProfile?): RoleCheckState {
        val ensured = createFamilyProfileUseCase(onboarding)
        return if (ensured.isFailure) {
            when (val error = ensured.exceptionOrNull()) {
                is FamilyProfileException.RoleMismatchEncadreur -> {
                    authRepository.clearPendingOnboarding()
                    runCatching { authRepository.logout() }
                    RoleCheckState.Blocked(error.message)
                }
                is FamilyProfileException.AccountSuspended -> {
                    authRepository.clearPendingOnboarding()
                    runCatching { authRepository.logout() }
                    RoleCheckState.Blocked(error.message)
                }
                is FamilyProfileException.NetworkUnavailable -> {
                    RoleCheckState.ProfileIncomplete(
                        title = "Connexion Internet requise",
                        message = error.message,
                        pendingProfile = onboarding
                    )
                }
                is FamilyProfileException.PermissionDenied -> {
                    RoleCheckState.ProfileIncomplete(
                        title = "Permission Firestore refusée",
                        message = error.message,
                        pendingProfile = onboarding
                    )
                }
                is FamilyProfileException.AlreadyExists -> {
                    RoleCheckState.ProfileIncomplete(
                        title = "Profil déjà existant",
                        message = error.message,
                        pendingProfile = onboarding
                    )
                }
                else -> {
                    val message = error?.message
                        ?: "Impossible de finaliser l'enregistrement du profil famille dans Firestore."
                    RoleCheckState.ProfileIncomplete(
                        title = "Enregistrement du profil incomplet",
                        message = message,
                        pendingProfile = onboarding
                    )
                }
            }
        } else {
            val famille = ensured.getOrNull()
            if (famille == null) {
                RoleCheckState.ProfileIncomplete(
                    title = "Profil introuvable",
                    message = "Votre compte est authentifié mais le profil Firestore n'a pas encore pu être confirmé.",
                    pendingProfile = onboarding
                )
            } else if (famille.statut == StatutFamille.SUSPENDU) {
                authRepository.clearPendingOnboarding()
                runCatching { authRepository.logout() }
                RoleCheckState.Blocked("Votre compte famille est actuellement suspendu.")
            } else {
                authRepository.clearPendingOnboarding()
                RoleCheckState.Allowed
            }
        }
    }

    suspend fun logout() {
        runCatching { authRepository.logout() }
    }
}
