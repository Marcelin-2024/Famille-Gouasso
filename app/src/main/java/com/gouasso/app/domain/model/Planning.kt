package com.gouasso.app.domain.model

data class Planning(
    val id: String,
    val encadreurId: String,
    val candidatureId: String? = null,
    val nomEnfant: String,
    val matiere: String,
    val jourSemaine: Int,
    val heureDebut: String,
    val heureFin: String,
    val lieu: String = "Domicile famille",
    val estActif: Boolean = true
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
