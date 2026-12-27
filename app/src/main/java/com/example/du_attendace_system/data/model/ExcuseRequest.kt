package com.example.du_attendace_system.data.model

data class ExcuseRequest(
    val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val reason: String = "",
    val description: String = "",
    val requestedDate: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val timestamp: Long = System.currentTimeMillis()
)
