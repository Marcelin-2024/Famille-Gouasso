package com.gouasso.app.domain.model

enum class StatutCandidature(val libelle: String) {
    EN_ATTENTE("En attente"),
    ACCEPTEE("Acceptée"),
    REFUSEE("Refusée")
}

data class Candidature(
    val id: String,
    val offreId: String,
    val encadreurId: String,
    val statut: StatutCandidature,
    val motivation: String? = null,
    val dateCreation: String = ""
)
