package com.example.du_attendace_system.data.model

enum class SessionStatus {
    PENDING,
    ACTIVE,
    PAUSED,
    COMPLETED,
    CANCELLED
}

data class AttendanceSession(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseName: String,
    val buildingRoom: String,
    val startTime: String,
    val durationMinutes: Int,
    val remainingSeconds: Int,
    val presentCount: Int,
    val totalEnrolled: Int,
    val status: SessionStatus,
    val geofenceId: String = "CS_BUILDING_ZONE_A"
)

data class CreateSessionRequest(
    val courseId: String,
    val durationMinutes: Int,
    val geofenceId: String
)

data class StudentCheckIn(
    val studentId: String,
    val studentName: String,
    val checkInTime: String,
    val method: String = "GPS_GEOFENCE", // "GPS_GEOFENCE", "QR_CODE", "MANUAL_OVERRIDE"
    val status: String = "PRESENT"        // "PRESENT", "EXCUSED", "ABSENT"
)

data class AttendanceOverrideRequest(
    val studentId: String,
    val newStatus: String,
    val reason: String = "Instructor Manual Adjustment"
)
