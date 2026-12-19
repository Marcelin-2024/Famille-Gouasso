package com.gouasso.app.presentation.demandes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.CandidatureFamilleItem
import com.gouasso.app.domain.model.DemandeEncadrement
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.OffreFamille
import com.gouasso.app.domain.repository.EnfantRepository
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.FamilyDemandeRepository
import com.gouasso.app.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DemandesUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val selectedTab: Int = 0, // 0 = Mes demandes, 1 = Offres & candidatures
    val demandes: List<DemandeEncadrement> = emptyList(),
    val offres: List<OffreFamille> = emptyList(),
    val candidatures: List<CandidatureFamilleItem> = emptyList(),
    val enfants: List<Enfant> = emptyList(),
    val encadreurs: List<Encadreur> = emptyList(),
    val defaultLocalisation: String = "",
    val unreadNotificationsCount: Int = 0,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class DemandesViewModel @Inject constructor(
    private val demandeRepository: FamilyDemandeRepository,
    private val enfantRepository: EnfantRepository,
    private val familleRepository: FamilleRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DemandesUiState())
    val uiState: StateFlow<DemandesUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val demandesDeferred = async { demandeRepository.getMesDemandes() }
            val offresDeferred = async { demandeRepository.getMesOffres() }
            val candidaturesDeferred = async { demandeRepository.getCandidaturesRecues() }
            val enfantsDeferred = async { enfantRepository.getEnfants() }
            val encadreursDeferred = async { familleRepository.getActiveEncadreurs() }
            val profileDeferred = async { familleRepository.getProfile() }
            val notifDeferred = async { notificationRepository.getNotifications() }

            val demandesRes = demandesDeferred.await()
            val offresRes = offresDeferred.await()
            val candidaturesRes = candidaturesDeferred.await()
            val enfants = enfantsDeferred.await().getOrDefault(emptyList())
            val encadreurs = encadreursDeferred.await().getOrDefault(emptyList())
            val profile = profileDeferred.await().getOrNull()
            val notifications = notifDeferred.await().getOrDefault(emptyList())

            _uiState.update {
                it.copy(
                    isLoading = false,
                    demandes = demandesRes.getOrDefault(emptyList()),
                    offres = offresRes.getOrDefault(emptyList()),
                    candidatures = candidaturesRes.getOrDefault(emptyList()),
                    enfants = enfants,
                    encadreurs = encadreurs,
                    defaultLocalisation = profile?.localisation.orEmpty(),
                    unreadNotificationsCount = notifications.count { n -> !n.estLue },
                    errorMessage = demandesRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Erreur de chargement des demandes").message
                    }
                )
            }
        }
    }

    fun createDemande(
        encadreurId: String,
        enfantId: String,
        matiere: String,
        niveauScolaire: String,
        besoins: String,
        frequence: String,
        disponibilites: String,
        localisation: String,
        infosComplementaires: String?,
        onSuccess: () -> Unit
    ) {
        val enfant = _uiState.value.enfants.firstOrNull { it.id == enfantId }
        if (enfant == null) {
            _uiState.update { it.copy(errorMessage = "Veuillez sélectionner un enfant enregistré.") }
            return
        }
        val enc = _uiState.value.encadreurs.firstOrNull { it.id == encadreurId }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val res = demandeRepository.createDemande(
                encadreurId = encadreurId,
                encadreurNom = enc?.nomComplet.orEmpty(),
                enfantId = enfant.id,
                nomEnfant = enfant.nomComplet,
                matiere = matiere,
                niveauScolaire = niveauScolaire,
                besoins = besoins,
                frequence = frequence,
                disponibilites = disponibilites,
                localisation = localisation,
                infosComplementaires = infosComplementaires
            )
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "Demande d'encadrement envoyée avec succès !"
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

    fun cancelDemande(demandeId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val res = demandeRepository.cancelDemande(demandeId)
            if (res.isSuccess) {
                _uiState.update { it.copy(isSubmitting = false, successMessage = "Demande annulée.") }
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

    fun createOffre(
        titre: String,
        description: String,
        besoins: String,
        niveauScolaire: String,
        matieres: List<String>,
        localisation: String,
        disponibilites: String,
        remuneration: Double?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val res = demandeRepository.createOffre(
                titre = titre,
                description = description,
                besoins = besoins,
                niveauScolaire = niveauScolaire,
                matieres = matieres,
                localisation = localisation,
                disponibilitesSouhaitees = disponibilites,
                remunerationProposee = remuneration
            )
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "Offre publiée avec succès !"
                    )
                }
                loadAll()
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Publication impossible").message
                    )
                }
            }
        }
    }

    fun closeOffre(offreId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val res = demandeRepository.closeOffre(offreId)
            if (res.isSuccess) {
                _uiState.update { it.copy(isSubmitting = false, successMessage = "Offre fermée.") }
                loadAll()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Action impossible").message
                    )
                }
            }
        }
    }

    fun respondToCandidature(candidatureId: String, decision: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val res = demandeRepository.respondToCandidature(candidatureId, decision)
            if (res.isSuccess) {
                val msg = if (decision == "ACCEPTEE") "Candidature acceptée !" else "Candidature refusée."
                _uiState.update { it.copy(isSubmitting = false, successMessage = msg) }
                loadAll()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ErrorMapper.map(res.exceptionOrNull(), "Traitement impossible").message
                    )
                }
            }
        }
    }
}
