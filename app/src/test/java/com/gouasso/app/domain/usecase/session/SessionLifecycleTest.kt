package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.DeroulementCours
import com.gouasso.app.domain.model.GeoCoordinates
import com.gouasso.app.domain.model.GpsValidationResult
import com.gouasso.app.domain.model.NiveauComprehension
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.SessionReport
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.repository.SessionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLifecycleTest {

    private val validateLocation = ValidateSessionLocationUseCase()
    private val elapsedUseCase = GetElapsedSessionTimeUseCase()

    private val fakeRepo = object : SessionRepository {
        var startCallCount = 0
        var endCallCount = 0
        var bilanCallCount = 0

        override suspend fun getSessions(): Result<List<SessionModel>> = Result.success(emptyList())
        override suspend fun getSessionById(sessionId: String): Result<SessionModel> = throw NotImplementedError()
        override suspend fun createSessionFromPlanning(planning: Planning, dateSession: String): Result<SessionModel> =
            throw NotImplementedError()

        override suspend fun startSessionWithGps(sessionId: String, coordinates: GeoCoordinates): Result<SessionModel> {
            startCallCount++
            return Result.success(sampleSession(StatutSession.EN_COURS))
        }

        override suspend fun endSession(sessionId: String): Result<SessionModel> {
            endCallCount++
            return Result.success(sampleSession(StatutSession.EN_COURS).copy(dureeEffectiveSecondes = 3600))
        }

        override suspend fun submitBilan(report: SessionReport): Result<SessionModel> {
            bilanCallCount++
            return Result.success(sampleSession(StatutSession.RESUME_SOUMIS))
        }

        override suspend fun submitSummary(
            sessionId: String,
            resume: String,
            notionsTravaillees: String?,
            observationsPedagogiques: String?
        ): Result<SessionModel> = throw NotImplementedError()

        override suspend fun sendSessionOtp(sessionId: String): Result<String> = Result.success("Envoyé")
    }

    private fun sampleSession(
        statut: StatutSession = StatutSession.A_VENIR,
        lat: Double? = 5.3600,
        lon: Double? = -4.0083,
        rayon: Int = 200
    ) = SessionModel(
        id = "session-1",
        encadreurId = "enc-1",
        planningId = "plan-1",
        nomEnfant = "Aya Koné",
        matiere = "Mathématiques",
        dateSession = "2026-11-28",
        heureDebut = "16:00",
        heureFin = "18:00",
        statut = statut,
        latitudePrevue = lat,
        longitudePrevue = lon,
        rayonMetres = rayon
    )

    @Test
    fun `ValidateSessionLocationUseCase rejects imprecise coordinates`() {
        val result = validateLocation(
            current = GeoCoordinates(5.3600, -4.0083, 250f),
            targetLatitude = 5.3600,
            targetLongitude = -4.0083,
            allowedRadiusMeters = 200
        )
        assertTrue(result is GpsValidationResult.Imprecise)
    }

    @Test
    fun `ValidateSessionLocationUseCase rejects out-of-range coordinates`() {
        // ~1.1 km away in latitude
        val result = validateLocation(
            current = GeoCoordinates(5.3700, -4.0083, 15f),
            targetLatitude = 5.3600,
            targetLongitude = -4.0083,
            allowedRadiusMeters = 200
        )
        assertTrue(result is GpsValidationResult.OutOfRange)
    }

    @Test
    fun `ValidateSessionLocationUseCase accepts coordinates inside allowed radius`() {
        val result = validateLocation(
            current = GeoCoordinates(5.3605, -4.0083, 12f),
            targetLatitude = 5.3600,
            targetLongitude = -4.0083,
            allowedRadiusMeters = 200
        )
        assertTrue(result is GpsValidationResult.Valid)
    }

    @Test
    fun `StartSessionUseCase starts scheduled session with valid GPS`() = runTest {
        val startUseCase = StartSessionUseCase(fakeRepo, validateLocation)
        val outcome = startUseCase(
            session = sampleSession(StatutSession.A_VENIR),
            coordinates = GeoCoordinates(5.3602, -4.0083, 10f)
        )
        assertTrue(outcome is StartSessionOutcome.Started)
        assertEquals(1, fakeRepo.startCallCount)
    }

    @Test
    fun `StartSessionUseCase prevents double start on active session`() = runTest {
        val startUseCase = StartSessionUseCase(fakeRepo, validateLocation)
        val outcome = startUseCase(
            session = sampleSession(StatutSession.EN_COURS),
            coordinates = GeoCoordinates(5.3600, -4.0083, 10f)
        )
        assertTrue(outcome is StartSessionOutcome.AlreadyStarted)
        assertEquals(0, fakeRepo.startCallCount)
    }

    @Test
    fun `StartSessionUseCase rejects invalid transition from VALIDEE`() = runTest {
        val startUseCase = StartSessionUseCase(fakeRepo, validateLocation)
        val outcome = startUseCase(
            session = sampleSession(StatutSession.VALIDEE),
            coordinates = GeoCoordinates(5.3600, -4.0083, 10f)
        )
        assertTrue(outcome is StartSessionOutcome.InvalidTransition)
        assertEquals(0, fakeRepo.startCallCount)
    }

    @Test
    fun `EndSessionUseCase prevents ending a non-active session`() = runTest {
        val endUseCase = EndSessionUseCase(fakeRepo)
        val result = endUseCase("session-1", StatutSession.A_VENIR)
        assertTrue(result.isFailure)
        assertEquals(0, fakeRepo.endCallCount)
    }

    @Test
    fun `EndSessionUseCase ends active session`() = runTest {
        val endUseCase = EndSessionUseCase(fakeRepo)
        val result = endUseCase("session-1", StatutSession.EN_COURS)
        assertTrue(result.isSuccess)
        assertEquals(1, fakeRepo.endCallCount)
    }

    @Test
    fun `GetElapsedSessionTimeUseCase computes elapsed from real timestamps`() {
        val started = 1_700_000_000_000L
        val current = started + 3_725_000L // 1h 02m 05s
        val elapsed = elapsedUseCase(started, current)
        assertEquals(3_725_000L, elapsed)
        assertEquals("01:02:05", elapsedUseCase.formatElapsed(elapsed))
    }

    @Test
    fun `SubmitSessionSummaryUseCase submitBilan validates content and submits`() = runTest {
        val submitUseCase = SubmitSessionSummaryUseCase(fakeRepo)
        val invalid = submitUseCase.submitBilan(
            SessionReport("session-1", DeroulementCours.OUI, "  ", NiveauComprehension.BON, null)
        )
        assertTrue(invalid.isFailure)

        val valid = submitUseCase.submitBilan(
            SessionReport("session-1", DeroulementCours.OUI, "Équations du second degré", NiveauComprehension.BON, "RAS")
        )
        assertTrue(valid.isSuccess)
        assertEquals(1, fakeRepo.bilanCallCount)
    }
}
