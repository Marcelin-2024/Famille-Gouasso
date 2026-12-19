package com.gouasso.app.domain.model

enum class TypeDemandePlanning(val libelle: String) {
    NOUVELLE_SEANCE("Nouvelle séance"),
    MODIFICATION("Modification d'horaire");

    companion object {
        fun fromRemote(raw: String?): TypeDemandePlanning {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == normalized } ?: NOUVELLE_SEANCE
        }
    }
}

data class DemandePlanning(
    val id: String,
    val familleId: String,
    val encadreurId: String,
    val planningId: String? = null,
    val enfantId: String? = null,
    val nomEnfant: String,
    val matiere: String,
    val type: TypeDemandePlanning = TypeDemandePlanning.NOUVELLE_SEANCE,
    val jourSemaine: Int,
    val heureDebut: String,
    val heureFin: String,
    val lieu: String,
    val motif: String? = null,
    val statut: StatutDemande = StatutDemande.EN_ATTENTE,
    val dateCreation: String = ""
) {
    val libelleJour: String
        get() = when (jourSemaine) {
            1 -> "Lundi"
            2 -> "Mardi"
            3 -> "Mercredi"
            4 -> "Jeudi"
            5 -> "Vendredi"
            6 -> "Samedi"
            7 -> "Dimanche"
            else -> "Jour inconnu"
        }
}
