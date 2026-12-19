package com.gouasso.app.domain.usecase

import com.gouasso.app.domain.model.GeoCoordinates
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.SessionReport
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.repository.PlanningRepository
import com.gouasso.app.domain.repository.SessionRepository
import com.gouasso.app.domain.usecase.planning.CreatePlanningUseCase
import com.gouasso.app.domain.usecase.session.SubmitSessionSummaryUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class GouassoUseCasesTest {

    private val fakePlanningRepo = object : PlanningRepository {
        override suspend fun getPlannings(): Result<List<Planning>> = Result.success(emptyList())
        override suspend fun createPlanning(
            candidatureId: String,
            nomEnfant: String,
            matiere: String,
            jourSemaine: Int,
            heureDebut: String,
            heureFin: String,
            lieu: String
        ): Result<Planning> {
            return Result.success(Planning("1", "enc-1", candidatureId, nomEnfant, matiere, jourSemaine, heureDebut, heureFin, lieu))
        }
        override suspend fun updatePlanning(
            planningId: String,
            nomEnfant: String,
            matiere: String,
            jourSemaine: Int,
            heureDebut: String,
            heureFin: String,
            lieu: String,
            estActif: Boolean
        ): Result<Planning> = Result.success(
            Planning(planningId, "enc-1", "cand-1", nomEnfant, matiere, jourSemaine, heureDebut, heureFin, lieu, estActif)
        )
        override suspend fun deletePlanning(planningId: String): Result<Boolean> = Result.success(true)
    }

    private val fakeSessionRepo = object : SessionRepository {
        override suspend fun getSessions(): Result<List<SessionModel>> = Result.success(emptyList())
        override suspend fun getSessionById(sessionId: String): Result<SessionModel> = throw NotImplementedError()
        override suspend fun createSessionFromPlanning(planning: Planning, dateSession: String): Result<SessionModel> =
            throw NotImplementedError()
        override suspend fun startSessionWithGps(sessionId: String, coordinates: GeoCoordinates): Result<SessionModel> =
            throw NotImplementedError()
        override suspend fun endSession(sessionId: String): Result<SessionModel> = throw NotImplementedError()
        override suspend fun submitBilan(report: SessionReport): Result<SessionModel> = throw NotImplementedError()
        override suspend fun submitSummary(
            sessionId: String,
            resume: String,
            notionsTravaillees: String?,
            observationsPedagogiques: String?
        ): Result<SessionModel> {
            return Result.success(
                SessionModel(
                    sessionId, "enc-1", null, null, null, "Enfant", "Maths",
                    "2026-03-01", "08:00", "10:00",
                    StatutSession.RESUME_SOUMIS, resume, notionsTravaillees, observationsPedagogiques, null
                )
            )
        }
        override suspend fun sendSessionOtp(sessionId: String): Result<String> = Result.success("Envoyé")
    }

    @Test
    fun `CreatePlanningUseCase fails on blank candidature id`() = runTest {
        val useCase = CreatePlanningUseCase(fakePlanningRepo)
        val result = useCase("", "Paul", "Maths", 1, "08:00", "10:00")
        assertTrue(result.isFailure)
    }

    @Test
    fun `CreatePlanningUseCase fails on blank child name`() = runTest {
        val useCase = CreatePlanningUseCase(fakePlanningRepo)
        val result = useCase("cand-1", "", "Maths", 1, "08:00", "10:00")
        assertTrue(result.isFailure)
    }

    @Test
    fun `CreatePlanningUseCase fails on invalid hours`() = runTest {
        val useCase = CreatePlanningUseCase(fakePlanningRepo)
        val result = useCase("cand-1", "Paul", "Maths", 1, "11:00", "09:00")
        assertTrue(result.isFailure)
    }

    @Test
    fun `SubmitSessionSummaryUseCase fails on short summary`() = runTest {
        val useCase = SubmitSessionSummaryUseCase(fakeSessionRepo)
        val result = useCase("s-1", "Court", null, null)
        assertTrue(result.isFailure)
    }
}
