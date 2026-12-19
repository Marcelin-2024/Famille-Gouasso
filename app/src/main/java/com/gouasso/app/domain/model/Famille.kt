package com.gouasso.app.domain.model

enum class StatutFamille(val libelle: String) {
    ACTIF("Actif"),
    SUSPENDU("Suspendu");

    val isActive: Boolean
        get() = this == ACTIF

    companion object {
        fun fromRemote(raw: String?): StatutFamille {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == normalized } ?: ACTIF
        }
    }
}

data class Famille(
    val id: String,
    val nom: String,
    val prenom: String,
    val email: String,
    val telephone: String? = null,
    val localisation: String? = null,
    val adresse: String? = null,
    val photoUrl: String? = null,
    val infosComplementaires: String? = null,
    val notifEnabled: Boolean = true,
    val role: String = ROLE_FAMILLE,
    val statut: StatutFamille = StatutFamille.ACTIF
) {
    companion object {
        const val ROLE_FAMILLE = "FAMILLE"
    }
    val nomComplet: String
        get() = "$prenom $nom".trim()
}
