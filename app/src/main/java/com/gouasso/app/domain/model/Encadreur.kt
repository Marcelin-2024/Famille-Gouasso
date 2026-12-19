package com.gouasso.app.domain.model

enum class StatutEncadreur(val libelle: String) {
    ACTIF("Actif"),
    INACTIF("Inactif"),
    EN_CONGE("En congé"),
    SUSPENDU("Suspendu");

    val isWorkAllowed: Boolean
        get() = this == ACTIF

    companion object {
        fun fromRemote(raw: String): StatutEncadreur {
            val normalized = raw.trim().uppercase()
            if (normalized == "EN_ATTENTE") return ACTIF
            return entries.firstOrNull { it.name == normalized }
                ?: throw IllegalArgumentException("Statut encadreur inconnu : '$raw'.")
        }
    }
}

data class Encadreur(
    val id: String,
    val nom: String,
    val prenom: String,
    val email: String,
    val telephone: String?,
    val photoUrl: String?,
    val statut: StatutEncadreur,
    val matieres: List<String>,
    val niveaux: List<String>,
    val bio: String?
) {
    val nomComplet: String
        get() = "$prenom $nom".trim()
}
