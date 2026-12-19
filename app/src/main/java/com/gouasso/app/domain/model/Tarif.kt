package com.gouasso.app.domain.model

data class Tarif(
    val id: String,
    val encadreurId: String,
    val matiere: String,
    val niveauScolaire: String,
    val montantHoraire: Double,
    val devise: String = "FCFA",
    val description: String? = null,
    val estActif: Boolean = true
)
