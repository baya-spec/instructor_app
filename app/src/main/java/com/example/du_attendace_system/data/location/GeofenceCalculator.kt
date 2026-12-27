package com.example.du_attendace_system.data.location

import android.location.Location

data class GeofenceLabZone(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

object GeofenceCalculator {

    // Official Campus Computer Science Department Lab Geofence Zones & Coordinates
    val CAMPUS_LAB_ZONES = listOf(
        GeofenceLabZone("DEBECHA_LAB", "Debecha lab", 6.4312069, 38.2881649),
        GeofenceLabZone("JEMILA_LAB", "Jemila lab", 6.4312069, 38.2881649),
        GeofenceLabZone("EMEBET_LAB", "Emebet lab", 6.4311133, 38.2881243),
        GeofenceLabZone("NATI_LAB", "Nati lab", 6.4312885, 38.2881032)
    )

    // Default Site Location (Debecha lab GPS)
    const val DEFAULT_CS_LATITUDE = 6.4312069
    const val DEFAULT_CS_LONGITUDE = 38.2881649
    const val DEFAULT_RADIUS_METERS = 100 // Configurable default site radius: 100m

    fun findLabByName(name: String): GeofenceLabZone {
        return CAMPUS_LAB_ZONES.find {
            it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
        } ?: CAMPUS_LAB_ZONES.first()
    }

    fun calculateDistanceMeters(
        startLat: Double,
        startLng: Double,
        endLat: Double = DEFAULT_CS_LATITUDE,
        endLng: Double = DEFAULT_CS_LONGITUDE
    ): Float {
        val results = FloatArray(1)
        Location.distanceBetween(startLat, startLng, endLat, endLng, results)
        return results[0]
    }

    fun isWithinRadius(
        startLat: Double,
        startLng: Double,
        targetLat: Double = DEFAULT_CS_LATITUDE,
        targetLng: Double = DEFAULT_CS_LONGITUDE,
        radiusMeters: Int = DEFAULT_RADIUS_METERS
    ): Boolean {
        val distance = calculateDistanceMeters(startLat, startLng, targetLat, targetLng)
        return distance <= radiusMeters
    }
}
