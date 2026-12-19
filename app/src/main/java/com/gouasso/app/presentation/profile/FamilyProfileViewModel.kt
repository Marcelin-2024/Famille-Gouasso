package com.gouasso.app.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.repository.AuthRepository
import com.gouasso.app.domain.repository.EnfantRepository
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilyProfileUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val famille: Famille? = null,
    val enfantsCount: Int = 0,
    val unreadNotificationsCount: Int = 0,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class FamilyProfileViewModel @Inject constructor(
    private val familleRepository: FamilleRepository,
    private val enfantRepository: EnfantRepository,
    private val notificationRepository: NotificationRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FamilyProfileUiState())
    val uiState: StateFlow<FamilyProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val profileDeferred = async { familleRepository.getProfile() }
            val enfantsDeferred = async { enfantRepository.getEnfants() }
            val notifDeferred = async { notificationRepository.getNotifications() }

            val profileRes = profileDeferred.await()
            val enfantsCount = enfantsDeferred.await().getOrDefault(emptyList()).size
            val unreadCount = notifDeferred.await().getOrDefault(emptyList()).count { !it.estLue }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    famille = profileRes.getOrNull(),
                    enfantsCount = enfantsCount,
                    unreadNotificationsCount = unreadCount,
                    errorMessage = profileRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Chargement du profil impossible").message
                    }
                )
            }
        }
    }

    fun updateProfile(
        nom: String,
        prenom: String,
        telephone: String?,
        localisation: String?,
        adresse: String?,
        infosComplementaires: String?,
        notifEnabled: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            val res = familleRepository.updateProfile(
                nom = nom.trim(),
                prenom = prenom.trim(),
                telephone = telephone?.trim()?.ifBlank { null },
                localisation = localisation?.trim()?.ifBlank { null },
                adresse = adresse?.trim()?.ifBlank { null },
                infosComplementaires = infosComplementaires?.trim()?.ifBlank { null },
                notifEnabled = notifEnabled
            )
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        famille = res.getOrNull(),
                        successMessage = "Profil mis à jour."
                    )
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Mise à jour impossible").message
                    )
                }
            }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        val current = _uiState.value.famille ?: return
        updateProfile(
            nom = current.nom,
            prenom = current.prenom,
            telephone = current.telephone,
            localisation = current.localisation,
            adresse = current.adresse,
            infosComplementaires = current.infosComplementaires,
            notifEnabled = enabled
        )
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            runCatching { authRepository.logout() }
            onComplete()
        }
    }
}
