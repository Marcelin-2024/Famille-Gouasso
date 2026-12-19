package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.DemandePlanning
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.TypeDemandePlanning

data class OtpValidationResponse(
    val success: Boolean,
    val message: String,
    val transactionCreated: Boolean = false
)

interface FamilyPlanningSessionRepository {
    suspend fun getFamilyPlannings(): Result<List<Planning>>
    suspend fun getFamilyDemandesPlanning(): Result<List<DemandePlanning>>
    suspend fun createDemandePlanning(
        encadreurId: String,
        planningId: String?,
        enfantId: String?,
        nomEnfant: String,
        matiere: String,
        type: TypeDemandePlanning,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String,
        motif: String?
    ): Result<DemandePlanning>
    suspend fun cancelDemandePlanning(requestId: String): Result<Unit>

    suspend fun getFamilySessions(): Result<List<SessionModel>>
    suspend fun getSessionById(sessionId: String): Result<SessionModel>
    suspend fun sendSessionOtp(sessionId: String): Result<String>
    suspend fun validateSessionOtp(sessionId: String, otpCode: String): Result<OtpValidationResponse>
}
