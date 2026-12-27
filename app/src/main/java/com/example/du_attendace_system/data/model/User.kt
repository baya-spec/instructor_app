package com.example.du_attendace_system.data.model

data class InstructorUser(
    val id: String,
    val name: String,
    val email: String,
    val department: String = "Computer Science",
    val role: String = "Instructor",
    val employeeId: String,
    val assignedCourseCodes: List<String> = emptyList()
)

data class LoginRequest(
    val email: String,
    val passwordHash: String
)

data class RegisterRequest(
    val name: String,
    val email: String,
    val employeeId: String,
    val department: String = "Computer Science",
    val passwordHash: String,
    val assignedCourseIds: List<String>
)

data class LoginResponse(
    val token: String,
    val instructor: InstructorUser
)

data class HealthResponse(
    val status: String,
    val message: String,
    val timestamp: String
)
