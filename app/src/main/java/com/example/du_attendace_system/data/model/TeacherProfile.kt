package com.example.du_attendace_system.data.model

import com.google.firebase.Timestamp

/**
 * Teacher profile stored in Firestore at users/{uid}.
 * Field names match the student app rules: users/{uid}.approved and users/{uid}.role.
 */
data class TeacherProfile(
    val uid: String = "",
    val role: String = "teacher",
    val fullName: String = "",
    val email: String = "",
    val college: String = "",
    val department: String = "",
    val employeeId: String = "",
    val createdAt: Timestamp? = null
)

/**
 * A course entered during sign-up. It is written to courses/ during sign-up.
 */
data class PendingCourse(
    val code: String = "",
    val title: String = "",
    val semester: String = "",
    val academicYear: String = ""
)