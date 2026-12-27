package com.example.du_attendace_system.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

sealed class LocationCheckResult {
    data class Success(
        val location: Location,
        val distanceMeters: Float,
        val accuracyMeters: Float,
        val isWithinGeofence: Boolean,
        val message: String
    ) : LocationCheckResult()

    data class Error(
        val message: String,
        val isGpsOff: Boolean = false,
        val isPermissionDenied: Boolean = false,
        val isMockLocation: Boolean = false
    ) : LocationCheckResult()
}

class OnDemandLocationChecker(private val context: Context) {

    companion object {
        const val TAG = "GeofenceVerifier"
        const val DEFAULT_SITE_LAT = 6.4312069
        const val DEFAULT_SITE_LNG = 38.2881649
        const val DEFAULT_RADIUS_METERS = 50 // Default 50m radius
        const val MAX_ALLOWED_ACCURACY_METERS = 30.0f // Requirement 3: Max allowed GPS accuracy = 30m
    }

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    suspend fun checkGeofence(
        targetLat: Double = DEFAULT_SITE_LAT,
        targetLng: Double = DEFAULT_SITE_LNG,
        radiusMeters: Int = DEFAULT_RADIUS_METERS
    ): LocationCheckResult {
        // 1. Check Runtime Permissions
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            Log.d(TAG, "Geofence check failed: Location permissions missing.")
            return LocationCheckResult.Error(
                message = "Location permission is required for geofence verification.",
                isPermissionDenied = true
            )
        }

        // 2. Check if Hardware GPS is turned ON
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val isGpsEnabled = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true

        if (!isGpsEnabled) {
            Log.d(TAG, "Geofence check failed: Device GPS is turned OFF.")
            return LocationCheckResult.Error(
                message = "GPS is turned off. Please open device location settings and enable GPS.",
                isGpsOff = true
            )
        }

        // 3. On-Demand Current Location Fetching (HIGH ACCURACY)
        val cancellationTokenSource = CancellationTokenSource()
        val location: Location? = try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationTokenSource.token
            ).await() ?: fusedLocationClient.lastLocation.await()
        } catch (e: SecurityException) {
            Log.d(TAG, "SecurityException fetching location: ${e.localizedMessage}")
            null
        } catch (e: Exception) {
            Log.d(TAG, "Exception fetching location: ${e.localizedMessage}")
            null
        }

        if (location == null) {
            Log.d(TAG, "Geofence check failed: Location fix returned null or timed out.")
            return LocationCheckResult.Error(
                message = "Unable to obtain GPS fix (null location or timeout). Please ensure you are outdoors or near a window."
            )
        }

        // 4. Check Mock / Fake GPS Location (Reject mock locations)
        val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }

        if (isMock) {
            Log.d(
                TAG,
                "Geofence check failed: Fake/Mock GPS detected! Lat: ${location.latitude}, Lng: ${location.longitude}"
            )
            return LocationCheckResult.Error(
                message = "Check-in rejected: Fake or mocked GPS location detected.",
                isMockLocation = true
            )
        }

        // 5. Calculate Distance using Location.distanceBetween()
        val results = FloatArray(1)
        Location.distanceBetween(
            location.latitude,
            location.longitude,
            targetLat,
            targetLng,
            results
        )
        val distanceMeters = results[0]
        val accuracyMeters = location.accuracy

        // 6. Debug Logcat Statements
        Log.d(
            TAG,
            "Latitude: ${location.latitude}, Longitude: ${location.longitude}, " +
                    "Accuracy: ${accuracyMeters}m, Distance: ${distanceMeters}m, " +
                    "IsMock: $isMock, AllowedRadius: ${radiusMeters}m"
        )

        // 7. Validate Location Accuracy (accuracy <= 30m)
        if (accuracyMeters > MAX_ALLOWED_ACCURACY_METERS) {
            Log.d(TAG, "Geofence check failed: Accuracy (${accuracyMeters}m) exceeds 30m requirement.")
            return LocationCheckResult.Error(
                message = "Location accuracy too low (${accuracyMeters.toInt()}m). Required accuracy <= 30m."
            )
        }

        // 8. Validate Geofence Radius (distance <= radiusMeters)
        val isWithin = distanceMeters <= radiusMeters
        return if (isWithin) {
            LocationCheckResult.Success(
                location = location,
                distanceMeters = distanceMeters,
                accuracyMeters = accuracyMeters,
                isWithinGeofence = true,
                message = "Check-in verified: Inside lab geofence (${distanceMeters.toInt()}m from center)."
            )
        } else {
            LocationCheckResult.Error(
                message = "Check-in rejected: Outside lab boundary (${distanceMeters.toInt()}m away; required <= ${radiusMeters}m)."
            )
        }
    }
}
