package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.CandidatureFamilleItem
import com.gouasso.app.domain.model.DemandeEncadrement
import com.gouasso.app.domain.model.OffreFamille

interface FamilyDemandeRepository {
    suspend fun getMesDemandes(): Result<List<DemandeEncadrement>>
    suspend fun createDemande(
        encadreurId: String,
        encadreurNom: String,
        enfantId: String,
        nomEnfant: String,
        matiere: String,
        niveauScolaire: String,
        besoins: String,
        frequence: String,
        disponibilites: String,
        localisation: String,
        infosComplementaires: String?
    ): Result<DemandeEncadrement>
    suspend fun cancelDemande(demandeId: String): Result<Unit>

    suspend fun getMesOffres(): Result<List<OffreFamille>>
    suspend fun createOffre(
        titre: String,
        description: String,
        besoins: String,
        niveauScolaire: String,
        matieres: List<String>,
        localisation: String,
        disponibilitesSouhaitees: String,
        remunerationProposee: Double?
    ): Result<OffreFamille>
    suspend fun closeOffre(offreId: String): Result<Unit>

    suspend fun getCandidaturesRecues(offreId: String? = null): Result<List<CandidatureFamilleItem>>
    suspend fun respondToCandidature(candidatureId: String, decision: String): Result<Unit>
}
