package com.gouasso.app.presentation.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilySessionOtpUiState(
    val isLoading: Boolean = true,
    val isSendingOtp: Boolean = false,
    val isValidating: Boolean = false,
    val session: SessionModel? = null,
    val otpCode: String = "",
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val isValidated: Boolean = false
)

@HiltViewModel
class FamilySessionOtpViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val planningSessionRepository: FamilyPlanningSessionRepository
) : ViewModel() {

    private val sessionId: String = savedStateHandle["sessionId"] ?: ""

    private val _uiState = MutableStateFlow(FamilySessionOtpUiState())
    val uiState: StateFlow<FamilySessionOtpUiState> = _uiState.asStateFlow()

    init {
        loadSession()
    }

    fun onOtpChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(otpCode = digits, errorMessage = null) }
    }

    fun loadSession() {
        if (sessionId.isBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Identifiant de séance manquant.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = planningSessionRepository.getSessionById(sessionId)
            val session = result.getOrNull()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    session = session,
                    isValidated = session?.statut?.name == "VALIDEE",
                    errorMessage = result.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Chargement impossible").message
                    }
                )
            }
        }
    }

    fun sendOtpCode() {
        if (sessionId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingOtp = true, errorMessage = null, infoMessage = null) }
            val res = planningSessionRepository.sendSessionOtp(sessionId)
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        infoMessage = res.getOrNull() ?: "Un nouveau code OTP a été envoyé à votre adresse e-mail."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Envoi du code impossible").message
                    )
                }
            }
        }
    }

    fun validateOtp() {
        val code = _uiState.value.otpCode.trim()
        if (code.length != 6) {
            _uiState.update { it.copy(errorMessage = "Veuillez saisir le code OTP à 6 chiffres.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isValidating = true, errorMessage = null, infoMessage = null) }
            val res = planningSessionRepository.validateSessionOtp(sessionId, code)
            if (res.isSuccess) {
                val payload = res.getOrNull()
                if (payload?.success == true) {
                    _uiState.update {
                        it.copy(
                            isValidating = false,
                            isValidated = true,
                            infoMessage = payload.message.ifBlank { "Séance validée avec succès." }
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isValidating = false,
                            errorMessage = payload?.message ?: "Code OTP invalide ou expiré."
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        isValidating = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Validation OTP impossible").message
                    )
                }
            }
        }
    }
}
