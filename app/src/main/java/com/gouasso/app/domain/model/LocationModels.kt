package com.gouasso.app.domain.model

data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float
)

sealed interface GpsValidationResult {
    data class Valid(
        val coordinates: GeoCoordinates,
        val distanceMeters: Double?
    ) : GpsValidationResult

    data class Imprecise(
        val accuracyMeters: Float,
        val maxAllowedAccuracy: Float
    ) : GpsValidationResult

    data class OutOfRange(
        val distanceMeters: Double,
        val allowedRadiusMeters: Int
    ) : GpsValidationResult
}
