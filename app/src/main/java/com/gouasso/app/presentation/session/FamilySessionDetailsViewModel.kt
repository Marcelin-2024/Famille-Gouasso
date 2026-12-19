package com.gouasso.app.presentation.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilySessionDetailsUiState(
    val isLoading: Boolean = true,
    val session: SessionModel? = null,
    val encadreurName: String = "Encadreur",
    val errorMessage: String? = null
)

@HiltViewModel
class FamilySessionDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val planningSessionRepository: FamilyPlanningSessionRepository,
    private val familleRepository: FamilleRepository
) : ViewModel() {

    private val sessionId: String = savedStateHandle["sessionId"] ?: ""

    private val _uiState = MutableStateFlow(FamilySessionDetailsUiState())
    val uiState: StateFlow<FamilySessionDetailsUiState> = _uiState.asStateFlow()

    init {
        loadSession()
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
            if (session != null) {
                val encName = familleRepository.getEncadreurById(session.encadreurId)
                    .getOrNull()?.nomComplet ?: "Encadreur"
                _uiState.update {
                    it.copy(isLoading = false, session = session, encadreurName = encName)
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ErrorMapper.map(result.exceptionOrNull(), "Séance introuvable").message
                    )
                }
            }
        }
    }
}
