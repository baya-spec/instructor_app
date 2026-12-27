package com.example.du_attendace_system.data.auth

import com.example.du_attendace_system.data.model.InstructorUser

object UserSessionManager {

    @Volatile
    var currentInstructor: InstructorUser? = null
        private set

    fun saveSession(user: InstructorUser) {
        currentInstructor = user
    }

    fun clearSession() {
        currentInstructor = null
    }

    fun getOrFallbackInstructor(emailFallback: String = ""): InstructorUser {
        val cached = currentInstructor
        if (cached != null) {
            return cached
        }

        val effectiveEmail = emailFallback.ifBlank {
            FirebaseAuthManager.getCurrentUser()?.email ?: ""
        }

        if (effectiveEmail.isNotBlank()) {
            val derivedName = effectiveEmail.substringBefore("@")
                .replace(".", " ")
                .replace("_", " ")
                .capitalizeWords()
            val fallbackUser = InstructorUser(
                id = FirebaseAuthManager.getCurrentUser()?.uid ?: "INST-${System.currentTimeMillis().toString().takeLast(4)}",
                name = if (derivedName.isNotBlank()) "Ins. $derivedName" else "Ins. Instructor",
                email = effectiveEmail,
                department = "Computer Science",
                role = "Instructor",
                employeeId = "DU-CS-EMP-${System.currentTimeMillis().toString().takeLast(4)}"
            )
            currentInstructor = fallbackUser
            return fallbackUser
        }

        val defaultUser = InstructorUser(
            id = "INST-CS-USER",
            name = "Ins. Instructor",
            email = "instructor@cs.du.edu",
            department = "Computer Science",
            role = "Instructor",
            employeeId = "CS-EMP-4092"
        )
        currentInstructor = defaultUser
        return defaultUser
    }

    private fun String.capitalizeWords(): String {
        return split(" ").joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }
}
