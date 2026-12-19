package com.gouasso.app.domain.model

enum class DeroulementCours(val label: String) {
    OUI("Oui"),
    PARTIELLEMENT("Partiellement"),
    NON("Non")
}

enum class NiveauComprehension(val label: String) {
    BON("Bon"),
    MOYEN("Moyen"),
    A_RENFORCER("À renforcer")
}

data class SessionReport(
    val sessionId: String,
    val deroulement: DeroulementCours,
    val contenuAborde: String,
    val niveauComprehension: NiveauComprehension,
    val observations: String? = null
)
