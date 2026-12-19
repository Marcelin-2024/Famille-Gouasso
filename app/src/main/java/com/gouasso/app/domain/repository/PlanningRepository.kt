package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Planning

interface PlanningRepository {
    suspend fun getPlannings(): Result<List<Planning>>
    suspend fun createPlanning(
        candidatureId: String,
        nomEnfant: String,
        matiere: String,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String = "Domicile famille"
    ): Result<Planning>
    suspend fun updatePlanning(
        planningId: String,
        nomEnfant: String,
        matiere: String,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String,
        estActif: Boolean
    ): Result<Planning>
    suspend fun deletePlanning(planningId: String): Result<Boolean>
}
