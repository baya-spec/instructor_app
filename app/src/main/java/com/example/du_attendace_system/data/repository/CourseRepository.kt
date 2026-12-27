package com.example.du_attendace_system.data.repository

import android.util.Log
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.auth.FirestoreManager
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.NetworkResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CourseRepository {

    private companion object {
        const val TAG = "MyCoursesFlow"
    }

    suspend fun getAssignedCourses(instructorId: String = ""): NetworkResult<List<Course>> = withContext(Dispatchers.IO) {
        try {
            val effectiveId = instructorId.ifBlank { FirebaseAuthManager.getCurrentUser()?.uid ?: "" }
            Log.d(TAG, "CourseRepository.getAssignedCourses fetching for Instructor ID: '$effectiveId'")

            val courses = FirestoreManager.fetchInstructorSelectedCourses(effectiveId)
            Log.d(TAG, "CourseRepository returning ${courses.size} courses for Instructor ID '$effectiveId'")
            NetworkResult.Success(courses)
        } catch (e: Exception) {
            Log.d(TAG, "Error loading courses for Instructor ID '$instructorId': ${e.localizedMessage}")
            NetworkResult.Success(emptyList())
        }
    }
}
