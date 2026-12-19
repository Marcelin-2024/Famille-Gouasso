package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.GeoCoordinates
import com.gouasso.app.domain.model.GpsValidationResult
import javax.inject.Inject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class ValidateSessionLocationUseCase @Inject constructor() {

    companion object {
        const val MAX_ACCEPTABLE_ACCURACY_METERS = 150f
        private const val EARTH_RADIUS_METERS = 6_371_000.0
    }

    operator fun invoke(
        current: GeoCoordinates,
        targetLatitude: Double?,
        targetLongitude: Double?,
        allowedRadiusMeters: Int = 200
    ): GpsValidationResult {
        if (current.accuracyMeters <= 0f || current.accuracyMeters > MAX_ACCEPTABLE_ACCURACY_METERS) {
            return GpsValidationResult.Imprecise(
                accuracyMeters = current.accuracyMeters,
                maxAllowedAccuracy = MAX_ACCEPTABLE_ACCURACY_METERS
            )
        }

        if (targetLatitude == null || targetLongitude == null) {
            return GpsValidationResult.Valid(coordinates = current, distanceMeters = null)
        }

        val distance = calculateDistanceMeters(
            lat1 = current.latitude,
            lon1 = current.longitude,
            lat2 = targetLatitude,
            lon2 = targetLongitude
        )

        return if (distance <= allowedRadiusMeters) {
            GpsValidationResult.Valid(coordinates = current, distanceMeters = distance)
        } else {
            GpsValidationResult.OutOfRange(
                distanceMeters = distance,
                allowedRadiusMeters = allowedRadiusMeters
            )
        }
    }

    fun calculateDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }
}
