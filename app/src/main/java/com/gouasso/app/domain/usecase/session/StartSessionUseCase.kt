package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.GeoCoordinates
import com.gouasso.app.domain.model.GpsValidationResult
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.repository.SessionRepository
import javax.inject.Inject

sealed interface StartSessionOutcome {
    data class Started(val session: SessionModel) : StartSessionOutcome
    data class AlreadyStarted(val session: SessionModel) : StartSessionOutcome
    data class LocationRejected(val reason: String, val validation: GpsValidationResult) : StartSessionOutcome
    data class InvalidTransition(val reason: String) : StartSessionOutcome
    data class Failure(val throwable: Throwable) : StartSessionOutcome
}

class StartSessionUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val validateLocationUseCase: ValidateSessionLocationUseCase
) {
    suspend operator fun invoke(
        session: SessionModel,
        coordinates: GeoCoordinates
    ): StartSessionOutcome {
        if (session.statut == StatutSession.EN_COURS) {
            return StartSessionOutcome.AlreadyStarted(session)
        }
        if (session.statut != StatutSession.A_VENIR) {
            return StartSessionOutcome.InvalidTransition(
                "Impossible de démarrer cette séance (statut actuel : ${session.statut.libelle})."
            )
        }

        val gpsValidation = validateLocationUseCase(
            current = coordinates,
            targetLatitude = session.latitudePrevue,
            targetLongitude = session.longitudePrevue,
            allowedRadiusMeters = session.rayonMetres
        )

        return when (gpsValidation) {
            is GpsValidationResult.Imprecise -> StartSessionOutcome.LocationRejected(
                reason = "Position GPS imprécise (${gpsValidation.accuracyMeters.toInt()} m). Déplacez-vous dans un espace dégagé et réessayez.",
                validation = gpsValidation
            )
            is GpsValidationResult.OutOfRange -> StartSessionOutcome.LocationRejected(
                reason = "Vous êtes à ${gpsValidation.distanceMeters.toInt()} m du lieu du cours (rayon autorisé : ${gpsValidation.allowedRadiusMeters} m).",
                validation = gpsValidation
            )
            is GpsValidationResult.Valid -> {
                sessionRepository.startSessionWithGps(session.id, coordinates).fold(
                    onSuccess = { started -> StartSessionOutcome.Started(started) },
                    onFailure = { err -> StartSessionOutcome.Failure(err) }
                )
            }
        }
    }
}
