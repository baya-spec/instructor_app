package com.example.du_attendace_system.data.model

/**
 * A classroom / lab room read from the Firestore `rooms/` collection.
 *
 * A room is usable for attendance only when latitude, longitude,
 * lengthMeters, widthMeters, and bearingDegrees are all present.
 */
data class Room(
    val id: String = "",
    val name: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lengthMeters: Double? = null,
    val widthMeters: Double? = null,
    val bearingDegrees: Double? = null
) {
    val isUsable: Boolean
        get() = latitude != null && longitude != null &&
            lengthMeters != null && widthMeters != null && bearingDegrees != null
}
