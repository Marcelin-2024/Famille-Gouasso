package com.gouasso.app.infrastructure.session

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import com.gouasso.app.domain.model.GeoCoordinates
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed interface LocationFetchResult {
    data class Success(val coordinates: GeoCoordinates) : LocationFetchResult
    data object PermissionDenied : LocationFetchResult
    data object GpsDisabled : LocationFetchResult
    data object Timeout : LocationFetchResult
    data class Unavailable(val message: String) : LocationFetchResult
}

@Singleton
class LocationProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val locationManager: LocationManager?
        get() = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean {
        val manager = locationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(timeoutMs: Long = 15_000L): LocationFetchResult {
        if (!hasLocationPermission()) return LocationFetchResult.PermissionDenied
        val manager = locationManager ?: return LocationFetchResult.Unavailable("Service de localisation indisponible.")
        if (!isLocationEnabled()) return LocationFetchResult.GpsDisabled

        val gpsEnabled = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val networkEnabled = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        if (!gpsEnabled && !networkEnabled) return LocationFetchResult.GpsDisabled

        var location: Location? = null
        if (gpsEnabled) {
            val gpsTimeout = if (networkEnabled) (timeoutMs * 2 / 3) else timeoutMs
            location = withTimeoutOrNull(gpsTimeout) {
                requestFreshLocation(manager, LocationManager.GPS_PROVIDER)
            }
        }
        if (location == null && networkEnabled) {
            val netTimeout = if (gpsEnabled) (timeoutMs / 3).coerceAtLeast(3_000L) else timeoutMs
            location = withTimeoutOrNull(netTimeout) {
                requestFreshLocation(manager, LocationManager.NETWORK_PROVIDER)
            }
        }

        if (location == null) return LocationFetchResult.Timeout

        return LocationFetchResult.Success(
            GeoCoordinates(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy
            )
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshLocation(
        manager: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { continuation ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cancellationSignal = CancellationSignal()
            continuation.invokeOnCancellation { cancellationSignal.cancel() }
            manager.getCurrentLocation(
                provider,
                cancellationSignal,
                context.mainExecutor
            ) { loc ->
                if (continuation.isActive) {
                    continuation.resume(loc)
                }
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    manager.removeUpdates(this)
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderDisabled(provider: String) {
                    manager.removeUpdates(this)
                    if (continuation.isActive) continuation.resume(null)
                }
            }
            continuation.invokeOnCancellation { manager.removeUpdates(listener) }
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        }
    }
}
