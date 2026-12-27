package com.example.du_attendace_system.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

object SharedPreferencesManager {

    private const val PREF_NAME = "du_attendance_prefs"
    private const val KEY_INSTRUCTOR_ID = "logged_in_instructor_id"
    private const val KEY_INSTRUCTOR_EMAIL = "logged_in_instructor_email"
    private const val TAG = "MyCoursesFlow"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun saveLoggedInInstructorId(context: Context, instructorId: String, email: String = "") {
        getPrefs(context).edit().apply {
            putString(KEY_INSTRUCTOR_ID, instructorId)
            if (email.isNotBlank()) putString(KEY_INSTRUCTOR_EMAIL, email)
            apply()
        }
        Log.d(TAG, "Persisted Instructor ID in SharedPreferences: $instructorId")
    }

    fun getLoggedInInstructorId(context: Context): String {
        val id = getPrefs(context).getString(KEY_INSTRUCTOR_ID, "") ?: ""
        val firebaseUid = FirebaseAuthManager.getCurrentUser()?.uid ?: ""
        val effectiveId = id.ifBlank { firebaseUid }
        Log.d(TAG, "Retrieved Instructor ID from SharedPreferences: $effectiveId")
        return effectiveId
    }

    fun clearSession(context: Context) {
        getPrefs(context).edit().clear().apply()
        Log.d(TAG, "Cleared Instructor session from SharedPreferences.")
    }
}
