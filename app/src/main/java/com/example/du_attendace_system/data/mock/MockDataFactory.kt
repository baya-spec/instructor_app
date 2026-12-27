package com.example.du_attendace_system.data.mock

import com.example.du_attendace_system.data.datasource.CourseCatalogDataSource
import com.example.du_attendace_system.data.model.AttendanceSession
import com.example.du_attendace_system.data.model.SessionStatus

object MockDataFactory {

    fun createMockSession(courseId: String, durationMinutes: Int = 30): AttendanceSession {
        val course = CourseCatalogDataSource.findCourseByCodeOrId(courseId) ?: CourseCatalogDataSource.officialCourseCatalog.first()
        return AttendanceSession(
            id = "SESS-${System.currentTimeMillis().toString().takeLast(6)}",
            courseId = course.id,
            courseCode = course.code,
            courseName = course.name,
            buildingRoom = course.buildingRoom,
            startTime = "10:00 AM",
            durationMinutes = durationMinutes,
            remainingSeconds = durationMinutes * 60,
            presentCount = 18,
            totalEnrolled = course.enrolledStudentsCount,
            status = SessionStatus.ACTIVE,
            geofenceId = "CS_BUILDING_ZONE_ALPHA"
        )
    }
}
