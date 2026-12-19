package com.gouasso.app.presentation.connexion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.AuthResult
import com.gouasso.app.domain.repository.AuthRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val nom: String = "",
    val prenom: String = "",
    val telephone: String = "",
    val localisation: String = "",
    val adresse: String = "",
    val selectedMatieres: Set<String> = emptySet(),
    val selectedNiveaux: Set<String> = emptySet(),
    val bio: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isSuccess: Boolean = false
)

sealed interface AuthUiEvent {
    data class OnNomChanged(val value: String) : AuthUiEvent
    data class OnPrenomChanged(val value: String) : AuthUiEvent
    data class OnTelephoneChanged(val value: String) : AuthUiEvent
    data class OnLocalisationChanged(val value: String) : AuthUiEvent
    data class OnAdresseChanged(val value: String) : AuthUiEvent
    data class OnToggleMatiere(val matiere: String) : AuthUiEvent
    data class OnToggleNiveau(val niveau: String) : AuthUiEvent
    data class OnBioChanged(val value: String) : AuthUiEvent
    data class OnValidateStep1(val onValid: () -> Unit) : AuthUiEvent
    data class OnGoogleSignInToken(val idToken: String, val onSuccess: () -> Unit) : AuthUiEvent
    data class OnCompleteRegistrationWithGoogleToken(val idToken: String, val onSuccess: () -> Unit) : AuthUiEvent
    data class OnAuthLoading(val loading: Boolean) : AuthUiEvent
    data class OnAuthError(val message: String) : AuthUiEvent
    data object OnClearMessages : AuthUiEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val isLoggedIn: Boolean
        get() = runCatching { authRepository.currentUserId != null }.getOrDefault(false)

    val isAuthenticated: StateFlow<Boolean> = authRepository.isAuthenticatedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = isLoggedIn
        )

    val currentUserIdFlow: StateFlow<String?> = authRepository.isAuthenticatedFlow
        .map { authenticated -> if (authenticated) authRepository.currentUserId else null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = authRepository.currentUserId
        )

    fun onEvent(event: AuthUiEvent) {
        when (event) {
            is AuthUiEvent.OnNomChanged -> onNomChanged(event.value)
            is AuthUiEvent.OnPrenomChanged -> onPrenomChanged(event.value)
            is AuthUiEvent.OnTelephoneChanged -> onTelephoneChanged(event.value)
            is AuthUiEvent.OnLocalisationChanged -> _uiState.update { it.copy(localisation = event.value, errorMessage = null) }
            is AuthUiEvent.OnAdresseChanged -> _uiState.update { it.copy(adresse = event.value, errorMessage = null) }
            is AuthUiEvent.OnToggleMatiere -> toggleMatiere(event.matiere)
            is AuthUiEvent.OnToggleNiveau -> toggleNiveau(event.niveau)
            is AuthUiEvent.OnBioChanged -> onBioChanged(event.value)
            is AuthUiEvent.OnValidateStep1 -> validateStep1(event.onValid)
            is AuthUiEvent.OnGoogleSignInToken -> signInWithGoogleToken(event.idToken, event.onSuccess)
            is AuthUiEvent.OnCompleteRegistrationWithGoogleToken -> completeRegistrationWithGoogleToken(event.idToken, event.onSuccess)
            is AuthUiEvent.OnAuthLoading -> _uiState.update { it.copy(isLoading = event.loading) }
            is AuthUiEvent.OnAuthError -> _uiState.update { it.copy(isLoading = false, errorMessage = event.message) }
            AuthUiEvent.OnClearMessages -> clearError()
        }
    }

    fun onNomChanged(nom: String) {
        _uiState.update { it.copy(nom = nom, errorMessage = null) }
    }

    fun onPrenomChanged(prenom: String) {
        _uiState.update { it.copy(prenom = prenom, errorMessage = null) }
    }

    fun onTelephoneChanged(telephone: String) {
        _uiState.update { it.copy(telephone = telephone, errorMessage = null) }
    }

    fun toggleMatiere(matiere: String) {
        _uiState.update { state ->
            val updated = if (state.selectedMatieres.contains(matiere)) {
                state.selectedMatieres - matiere
            } else {
                state.selectedMatieres + matiere
            }
            state.copy(selectedMatieres = updated, errorMessage = null)
        }
    }

    fun toggleNiveau(niveau: String) {
        _uiState.update { state ->
            val updated = if (state.selectedNiveaux.contains(niveau)) {
                state.selectedNiveaux - niveau
            } else {
                state.selectedNiveaux + niveau
            }
            state.copy(selectedNiveaux = updated, errorMessage = null)
        }
    }

    fun onBioChanged(bio: String) {
        _uiState.update { it.copy(bio = bio, errorMessage = null) }
    }

    fun validateStep1(onValid: () -> Unit) {
        val state = _uiState.value
        if (state.nom.isBlank() || state.prenom.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Veuillez renseigner au moins votre nom et prénom.") }
            return
        }
        _uiState.update { it.copy(errorMessage = null) }
        onValid()
    }

    fun signInWithGoogleToken(idToken: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val result = authRepository.signInWithGoogleIdToken(idToken = idToken, onboarding = null)) {
                is AuthResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                    onSuccess()
                }
                is AuthResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun completeRegistrationWithGoogleToken(idToken: String, onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.nom.isBlank() || state.prenom.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Veuillez renseigner au moins votre nom et prénom à l'étape 1.") }
            return
        }

        val onboarding = OnboardingProfile(
            nom = state.nom.trim(),
            prenom = state.prenom.trim(),
            telephone = state.telephone.trim().ifBlank { null },
            localisation = state.localisation.trim().ifBlank { state.bio.trim().ifBlank { null } },
            adresse = state.adresse.trim().ifBlank { null },
            matieres = state.selectedMatieres.toList(),
            niveaux = state.selectedNiveaux.toList(),
            bio = state.bio.trim().ifBlank { null }
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val result = authRepository.signInWithGoogleIdToken(idToken = idToken, onboarding = onboarding)) {
                is AuthResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                    onSuccess()
                }
                is AuthResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            runCatching { authRepository.logout() }
            _uiState.update { AuthUiState() }
            onComplete()
        }
    }
}
