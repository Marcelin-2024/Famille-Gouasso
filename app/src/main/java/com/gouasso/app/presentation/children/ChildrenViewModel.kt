package com.gouasso.app.presentation.children

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.EnfantRepository
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChildrenUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val enfants: List<Enfant> = emptyList(),
    val sessions: List<SessionModel> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class ChildrenViewModel @Inject constructor(
    private val enfantRepository: EnfantRepository,
    private val planningSessionRepository: FamilyPlanningSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChildrenUiState())
    val uiState: StateFlow<ChildrenUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val enfantsDeferred = async { enfantRepository.getEnfants() }
            val sessionsDeferred = async { planningSessionRepository.getFamilySessions() }

            val enfantsRes = enfantsDeferred.await()
            val sessions = sessionsDeferred.await().getOrDefault(emptyList())

            _uiState.update {
                it.copy(
                    isLoading = false,
                    enfants = enfantsRes.getOrDefault(emptyList()),
                    sessions = sessions,
                    errorMessage = enfantsRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Chargement des enfants impossible").message
                    }
                )
            }
        }
    }

    fun saveEnfant(
        editingId: String?,
        nom: String,
        prenom: String,
        classe: String,
        etablissement: String?,
        matieres: List<String>,
        besoins: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val res = if (editingId == null) {
                enfantRepository.createEnfant(
                    nom = nom.trim(),
                    prenom = prenom.trim(),
                    classe = classe.trim(),
                    etablissement = etablissement?.trim()?.ifBlank { null },
                    matieres = matieres,
                    besoins = besoins?.trim()?.ifBlank { null }
                )
            } else {
                enfantRepository.updateEnfant(
                    enfantId = editingId,
                    nom = nom.trim(),
                    prenom = prenom.trim(),
                    classe = classe.trim(),
                    etablissement = etablissement?.trim()?.ifBlank { null },
                    matieres = matieres,
                    besoins = besoins?.trim()?.ifBlank { null }
                )
            }
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = if (editingId == null) "Enfant ajouté." else "Profil de l'enfant mis à jour."
                    )
                }
                loadData()
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Enregistrement impossible").message
                    )
                }
            }
        }
    }

    fun archiveEnfant(enfantId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val res = enfantRepository.archiveEnfant(enfantId)
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "Profil archivé (l'historique des séances est conservé)."
                    )
                }
                loadData()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Archivage impossible").message
                    )
                }
            }
        }
    }

    fun sessionsForChild(enfant: Enfant): List<SessionModel> {
        val fullName = enfant.nomComplet.lowercase()
        return _uiState.value.sessions.filter {
            it.nomEnfant.trim().equals(fullName, ignoreCase = true) ||
                it.nomEnfant.trim().equals(enfant.prenom.trim(), ignoreCase = true)
        }
    }
}
