package com.gouasso.app.presentation.planning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.DemandePlanning
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.TypeDemandePlanning
import com.gouasso.app.domain.repository.EnfantRepository
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.FamilyDemandeRepository
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import com.gouasso.app.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilyPlanningUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val selectedTab: Int = 0, // 0 = Planning, 1 = Suivi séances
    val selectedSessionFilter: String = "Toutes",
    val plannings: List<Planning> = emptyList(),
    val demandesPlanning: List<DemandePlanning> = emptyList(),
    val sessions: List<SessionModel> = emptyList(),
    val enfants: List<Enfant> = emptyList(),
    val associatedEncadreurs: List<Encadreur> = emptyList(),
    val encadreurNamesById: Map<String, String> = emptyMap(),
    val unreadNotificationsCount: Int = 0,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class FamilyPlanningViewModel @Inject constructor(
    private val planningSessionRepository: FamilyPlanningSessionRepository,
    private val familleRepository: FamilleRepository,
    private val demandeRepository: FamilyDemandeRepository,
    private val enfantRepository: EnfantRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FamilyPlanningUiState())
    val uiState: StateFlow<FamilyPlanningUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectSessionFilter(filter: String) {
        _uiState.update { it.copy(selectedSessionFilter = filter) }
    }

    fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val planningsDeferred = async { planningSessionRepository.getFamilyPlannings() }
            val demandesPlanDeferred = async { planningSessionRepository.getFamilyDemandesPlanning() }
            val sessionsDeferred = async { planningSessionRepository.getFamilySessions() }
            val enfantsDeferred = async { enfantRepository.getEnfants() }
            val encadreursDeferred = async { familleRepository.getActiveEncadreurs() }
            val demandesDeferred = async { demandeRepository.getMesDemandes() }
            val candidaturesDeferred = async { demandeRepository.getCandidaturesRecues() }
            val notifDeferred = async { notificationRepository.getNotifications() }

            val planningsRes = planningsDeferred.await()
            val demandesPlan = demandesPlanDeferred.await().getOrDefault(emptyList())
            val sessions = sessionsDeferred.await().getOrDefault(emptyList())
            val enfants = enfantsDeferred.await().getOrDefault(emptyList())
            val allEncadreurs = encadreursDeferred.await().getOrDefault(emptyList())
            val demandes = demandesDeferred.await().getOrDefault(emptyList())
            val candidatures = candidaturesDeferred.await().getOrDefault(emptyList())
            val notifications = notifDeferred.await().getOrDefault(emptyList())

            val assocIds = buildSet {
                demandes.filter { it.statut == StatutDemande.ACCEPTEE }.forEach { add(it.encadreurId) }
                candidatures.filter { it.statut == StatutCandidature.ACCEPTEE }.forEach { add(it.encadreurId) }
                planningsRes.getOrDefault(emptyList()).forEach { add(it.encadreurId) }
            }
            val assocEnc = allEncadreurs.filter { assocIds.contains(it.id) }
            val names = allEncadreurs.associate { it.id to it.nomComplet }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    plannings = planningsRes.getOrDefault(emptyList()),
                    demandesPlanning = demandesPlan,
                    sessions = sessions,
                    enfants = enfants,
                    associatedEncadreurs = assocEnc,
                    encadreurNamesById = names,
                    unreadNotificationsCount = notifications.count { n -> !n.estLue },
                    errorMessage = planningsRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Erreur de chargement du planning").message
                    }
                )
            }
        }
    }

    fun submitPlanningProposal(
        encadreurId: String,
        planningId: String?,
        enfantId: String?,
        nomEnfant: String,
        matiere: String,
        type: TypeDemandePlanning,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String,
        motif: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val res = planningSessionRepository.createDemandePlanning(
                encadreurId = encadreurId,
                planningId = planningId,
                enfantId = enfantId,
                nomEnfant = nomEnfant,
                matiere = matiere,
                type = type,
                jourSemaine = jourSemaine,
                heureDebut = heureDebut,
                heureFin = heureFin,
                lieu = lieu,
                motif = motif
            )
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "Proposition envoyée à l'encadreur pour validation."
                    )
                }
                loadAll()
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Envoi impossible").message
                    )
                }
            }
        }
    }

    fun cancelPlanningProposal(requestId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val res = planningSessionRepository.cancelDemandePlanning(requestId)
            if (res.isSuccess) {
                _uiState.update { it.copy(isSubmitting = false, successMessage = "Proposition annulée.") }
                loadAll()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Annulation impossible").message
                    )
                }
            }
        }
    }
}
