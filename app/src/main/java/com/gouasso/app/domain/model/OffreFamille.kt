package com.gouasso.app.domain.model

enum class StatutOffre {
    DISPONIBLE, POURVUE, FERMEE, ANNULEE
}

data class OffreFamille(
    val id: String,
    val familleId: String,
    val titre: String,
    val description: String,
    val besoins: String,
    val niveauScolaire: String,
    val matieres: List<String>,
    val localisation: String,
    val disponibilitesSouhaitees: String,
    val remunerationProposee: Double?,
    val statut: StatutOffre,
    val dateCreation: String
)
