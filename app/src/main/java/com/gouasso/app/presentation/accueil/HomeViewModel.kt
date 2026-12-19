package com.gouasso.app.presentation.accueil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.model.Notification
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.StatutSession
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

data class FamilyHomeUiState(
    val isLoading: Boolean = true,
    val famille: Famille? = null,
    val enfants: List<Enfant> = emptyList(),
    val encadreursAssociesCount: Int = 0,
    val encadreurNamesById: Map<String, String> = emptyMap(),
    val upcomingSessions: List<SessionModel> = emptyList(),
    val pendingOtpSessions: List<SessionModel> = emptyList(),
    val latestNotifications: List<Notification> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val errorMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val familleRepository: FamilleRepository,
    private val enfantRepository: EnfantRepository,
    private val demandeRepository: FamilyDemandeRepository,
    private val planningSessionRepository: FamilyPlanningSessionRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FamilyHomeUiState())
    val uiState: StateFlow<FamilyHomeUiState> = _uiState.asStateFlow()

    init {
        loadDashboard()
    }

    fun loadDashboard() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val familleDeferred = async { familleRepository.getProfile() }
            val enfantsDeferred = async { enfantRepository.getEnfants() }
            val sessionsDeferred = async { planningSessionRepository.getFamilySessions() }
            val notificationsDeferred = async { notificationRepository.getNotifications() }
            val demandesDeferred = async { demandeRepository.getMesDemandes() }
            val candidaturesDeferred = async { demandeRepository.getCandidaturesRecues() }
            val encadreursDeferred = async { familleRepository.getActiveEncadreurs() }

            val familleRes = familleDeferred.await()
            val enfants = enfantsDeferred.await().getOrDefault(emptyList())
            val sessions = sessionsDeferred.await().getOrDefault(emptyList())
            val notifications = notificationsDeferred.await().getOrDefault(emptyList())
            val demandes = demandesDeferred.await().getOrDefault(emptyList())
            val candidatures = candidaturesDeferred.await().getOrDefault(emptyList())
            val encadreurs = encadreursDeferred.await().getOrDefault(emptyList())

            val associatedIds = buildSet {
                demandes.filter { it.statut == StatutDemande.ACCEPTEE }.forEach { add(it.encadreurId) }
                candidatures.filter { it.statut == StatutCandidature.ACCEPTEE }.forEach { add(it.encadreurId) }
            }

            val encNames = buildMap<String, String> {
                encadreurs.forEach { put(it.id, it.nomComplet) }
                candidatures.forEach {
                    if (it.encadreurId.isNotBlank() && it.encadreurNomComplet.isNotBlank()) {
                        putIfAbsent(it.encadreurId, it.encadreurNomComplet)
                    }
                }
                demandes.forEach {
                    if (it.encadreurId.isNotBlank() && it.encadreurNom.isNotBlank()) {
                        putIfAbsent(it.encadreurId, it.encadreurNom)
                    }
                }
            }

            val upcoming = sessions.filter {
                it.statut == StatutSession.A_VENIR || it.statut == StatutSession.EN_COURS
            }.sortedBy { "${it.dateSession} ${it.heureDebut}" }

            val pendingOtp = sessions.filter { it.statut == StatutSession.RESUME_SOUMIS }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    famille = familleRes.getOrNull(),
                    enfants = enfants,
                    encadreursAssociesCount = associatedIds.size,
                    encadreurNamesById = encNames,
                    upcomingSessions = upcoming.take(4),
                    pendingOtpSessions = pendingOtp,
                    latestNotifications = notifications.take(3),
                    unreadNotificationsCount = notifications.count { n -> !n.estLue },
                    errorMessage = familleRes.exceptionOrNull()?.let { err ->
                        ErrorMapper.map(err, "Erreur de chargement du tableau de bord").message
                    }
                )
            }
        }
    }
}
