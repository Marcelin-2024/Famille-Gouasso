package com.gouasso.app.domain.model

enum class StatutSession {
    A_VENIR,
    EN_COURS,
    RESUME_SOUMIS,
    VALIDEE,
    ANNULEE,
    INTERROMPUE;

    val libelle: String
        get() = when (this) {
            A_VENIR -> "Planifiée"
            EN_COURS -> "En cours"
            RESUME_SOUMIS -> "En attente OTP"
            VALIDEE -> "Validée"
            ANNULEE -> "Annulée"
            INTERROMPUE -> "Interrompue"
        }
}

data class SessionModel(
    val id: String,
    val encadreurId: String,
    val planningId: String?,
    val candidatureId: String? = null,
    val familleId: String? = null,
    val nomEnfant: String,
    val matiere: String,
    val dateSession: String,
    val heureDebut: String,
    val heureFin: String,
    val statut: StatutSession,
    val resume: String? = null,
    val notionsTravaillees: String? = null,
    val observationsPedagogiques: String? = null,
    val dateValidation: String? = null,
    val lieu: String = "Domicile famille",
    val latitudePrevue: Double? = null,
    val longitudePrevue: Double? = null,
    val rayonMetres: Int = 200,
    val startedAt: String? = null,
    val startedAtEpochMs: Long? = null,
    val endedAt: String? = null,
    val dureeEffectiveSecondes: Int? = null,
    val deroulementCours: String? = null,
    val niveauComprehension: String? = null
)
