package com.gouasso.app.domain.model

data class CandidatureFamilleItem(
    val id: String,
    val offreId: String,
    val offreTitre: String,
    val encadreurId: String,
    val statut: StatutCandidature,
    val motivation: String? = null,
    val dateCreation: String = "",
    val encadreurNom: String = "",
    val encadreurPrenom: String = "",
    val encadreurMatieres: List<String> = emptyList(),
    val encadreurNiveaux: List<String> = emptyList(),
    val encadreurBio: String? = null,
    val encadreurStatut: String? = null,
    val encadreurTelephone: String? = null
) {
    val encadreurNomComplet: String
        get() = "$encadreurPrenom $encadreurNom".trim().ifBlank { "Encadreur" }
}

data class EncadreurAssocie(
    val encadreur: Encadreur,
    val source: String,
    val prochaineSeance: SessionModel? = null,
    val prochainPlanning: Planning? = null,
    val statutRelation: String = "Active"
)
