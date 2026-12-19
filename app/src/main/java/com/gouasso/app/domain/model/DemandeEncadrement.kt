package com.gouasso.app.domain.model

enum class StatutDemande(val libelle: String) {
    EN_ATTENTE("En attente"),
    ACCEPTEE("Acceptée"),
    REFUSEE("Refusée"),
    ANNULEE("Annulée");

    companion object {
        fun fromRemote(raw: String?): StatutDemande {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == normalized } ?: EN_ATTENTE
        }
    }
}

data class DemandeEncadrement(
    val id: String,
    val familleId: String,
    val encadreurId: String,
    val enfantId: String,
    val nomEnfant: String,
    val encadreurNom: String = "",
    val matiere: String,
    val niveauScolaire: String,
    val besoins: String,
    val frequence: String,
    val disponibilites: String,
    val localisation: String,
    val infosComplementaires: String? = null,
    val statut: StatutDemande = StatutDemande.EN_ATTENTE,
    val dateCreation: String = ""
)
