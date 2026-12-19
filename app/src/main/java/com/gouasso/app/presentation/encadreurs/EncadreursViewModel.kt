package com.gouasso.app.presentation.encadreurs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.EncadreurAssocie
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.model.Tarif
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

data class EncadreursUiState(
    val isLoading: Boolean = true,
    val selectedTab: Int = 0, // 0 = Découvrir, 1 = Mes encadreurs
    val searchQuery: String = "",
    val selectedNiveau: String = "Tous",
    val encadreurs: List<Encadreur> = emptyList(),
    val tarifsByEncadreur: Map<String, List<Tarif>> = emptyMap(),
    val mesEncadreurs: List<EncadreurAssocie> = emptyList(),
    val selectedEncadreur: Encadreur? = null,
    val selectedEncadreurTarifs: List<Tarif> = emptyList(),
    val isSelectedAssocie: Boolean = false,
    val isDetailLoading: Boolean = false,
    val unreadNotificationsCount: Int = 0,
    val errorMessage: String? = null
)

@HiltViewModel
class EncadreursViewModel @Inject constructor(
    private val familleRepository: FamilleRepository,
    private val demandeRepository: FamilyDemandeRepository,
    private val planningSessionRepository: FamilyPlanningSessionRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EncadreursUiState())
    val uiState: StateFlow<EncadreursUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onNiveauSelected(niveau: String) {
        _uiState.update { it.copy(selectedNiveau = niveau) }
    }

    fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val encDeferred = async { familleRepository.getActiveEncadreurs() }
            val tarifsDeferred = async { familleRepository.getActiveTarifs() }
            val demandesDeferred = async { demandeRepository.getMesDemandes() }
            val candidaturesDeferred = async { demandeRepository.getCandidaturesRecues() }
            val sessionsDeferred = async { planningSessionRepository.getFamilySessions() }
            val planningsDeferred = async { planningSessionRepository.getFamilyPlannings() }
            val notifDeferred = async { notificationRepository.getNotifications() }

            val encRes = encDeferred.await()
            val encadreurs = encRes.getOrDefault(emptyList())
            val tarifs = tarifsDeferred.await().getOrDefault(emptyList())
            val demandes = demandesDeferred.await().getOrDefault(emptyList())
            val candidatures = candidaturesDeferred.await().getOrDefault(emptyList())
            val sessions = sessionsDeferred.await().getOrDefault(emptyList())
            val plannings = planningsDeferred.await().getOrDefault(emptyList())
            val notifications = notifDeferred.await().getOrDefault(emptyList())

            val tarifsMap = tarifs.groupBy { it.encadreurId }
            val encMap = encadreurs.associateBy { it.id }

            val associatedMap = linkedMapOf<String, String>()
            candidatures.filter { it.statut == StatutCandidature.ACCEPTEE }.forEach { c ->
                associatedMap[c.encadreurId] = "Candidature acceptée"
            }
            demandes.filter { it.statut == StatutDemande.ACCEPTEE }.forEach { d ->
                associatedMap.putIfAbsent(d.encadreurId, "Demande acceptée")
            }

            val mesEnc = associatedMap.mapNotNull { (encId, source) ->
                val enc = encMap[encId] ?: return@mapNotNull null
                val nextSession = sessions
                    .filter {
                        it.encadreurId == encId &&
                            (it.statut == StatutSession.A_VENIR || it.statut == StatutSession.EN_COURS)
                    }
                    .minByOrNull { "${it.dateSession} ${it.heureDebut}" }
                val nextPlanning = plannings
                    .filter { it.encadreurId == encId && it.estActif }
                    .minByOrNull { "${it.jourSemaine} ${it.heureDebut}" }

                EncadreurAssocie(
                    encadreur = enc,
                    source = source,
                    prochaineSeance = nextSession,
                    prochainPlanning = nextPlanning
                )
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    encadreurs = encadreurs,
                    tarifsByEncadreur = tarifsMap,
                    mesEncadreurs = mesEnc,
                    unreadNotificationsCount = notifications.count { n -> !n.estLue },
                    errorMessage = encRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Impossible de charger les encadreurs").message
                    }
                )
            }
        }
    }

    fun loadEncadreurDetail(encadreurId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDetailLoading = true, errorMessage = null) }
            val encRes = familleRepository.getEncadreurById(encadreurId)
            val tarifsRes = familleRepository.getTarifsForEncadreur(encadreurId)
            val isAssoc = _uiState.value.mesEncadreurs.any { it.encadreur.id == encadreurId }

            _uiState.update {
                it.copy(
                    isDetailLoading = false,
                    selectedEncadreur = encRes.getOrNull(),
                    selectedEncadreurTarifs = tarifsRes.getOrDefault(emptyList()),
                    isSelectedAssocie = isAssoc,
                    errorMessage = encRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Encadreur introuvable").message
                    }
                )
            }
        }
    }
}
