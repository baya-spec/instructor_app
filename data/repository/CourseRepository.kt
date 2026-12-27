package com.example.du_attendace_system.data.repository

import com.example.du_attendace_system.data.api.NetworkConfig
import com.example.du_attendace_system.data.auth.UserSessionManager
import com.example.du_attendace_system.data.mock.MockDataFactory
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.NetworkResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CourseRepository {

    suspend fun getAssignedCourses(token: String = ""): NetworkResult<List<Course>> = withContext(Dispatchers.IO) {
        try {
            val response = NetworkConfig.getApiService().getAssignedCourses(token)
            if (response.isSuccessful && response.body() != null && response.body()!!.isNotEmpty()) {
                NetworkResult.Success(response.body()!!)
            } else {
                NetworkResult.Success(getInstructorCourses())
            }
        } catch (e: Exception) {
            NetworkResult.Success(getInstructorCourses())
        }
    }

    private fun getInstructorCourses(): List<Course> {
        val instructor = UserSessionManager.currentInstructor
        val assignedCodes = instructor?.assignedCourseCodes ?: emptyList()
        if (assignedCodes.isNotEmpty()) {
            val matched = MockDataFactory.mockCourses.filter { course ->
                assignedCodes.any { code ->
                    course.code.equals(code, ignoreCase = true) ||
                    course.id.equals(code, ignoreCase = true) ||
                    course.name.contains(code, ignoreCase = true)
                }
            }
            if (matched.isNotEmpty()) {
                return matched
            }

            // Generate dynamic Course objects for assigned codes if not in mock catalog
            return assignedCodes.map { code ->
                Course(
                    id = code.lowercase().replace(" ", "-"),
                    code = code,
                    name = "Course $code",
                    department = instructor?.department ?: "Computer Science",
                    enrolledStudentsCount = 38,
                    buildingRoom = "Tech Block B - Lab 204",
                    schedule = "Mon / Wed 10:30 AM",
                    classYear = "Year IV",
                    semester = "Semester I"
                )
            }
        }
        return emptyList()
    }
}
