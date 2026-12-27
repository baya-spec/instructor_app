package com.example.du_attendace_system.data.auth

import android.util.Log
import com.example.du_attendace_system.data.datasource.CourseCatalogDataSource
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.InstructorUser
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object FirestoreManager {

    private const val TAG = "MyCoursesFlow"

    suspend fun saveInstructorProfile(profile: InstructorUser) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val uid = FirebaseAuthManager.getCurrentUser()?.uid ?: profile.id

            val userRef = firestore.collection("users").document(uid)
            val existingProfile = userRef.get().await()
            val userMap = hashMapOf<String, Any>(
                "uid" to uid,
                "name" to profile.name,
                "email" to profile.email,
                "employeeId" to profile.employeeId,
                "department" to profile.department,
                "role" to "teacher",
                "assignedCourseCodes" to profile.assignedCourseCodes
            )
            if (!existingProfile.exists()) userMap["createdAt"] = System.currentTimeMillis()
            userRef.set(userMap, SetOptions.merge()).await()

            // Courses are written to the shared "courses" collection when the teacher creates them.
            // Do not write to "instructor_courses".
        } catch (e: Exception) {
            Log.e(TAG, "Error saving instructor profile to Firestore.", e)
            throw e
        }
    }

    suspend fun fetchInstructorProfile(uid: String): InstructorUser? {
        return try {
            val firestore = FirebaseFirestore.getInstance()
            val doc = firestore.collection("users").document(uid).get().await()
            if (doc.exists()) {
                val name = doc.getString("fullName") ?: doc.getString("name") ?: "Ins. Instructor"
                val email = doc.getString("email") ?: ""
                val empId = doc.getString("employeeId") ?: "DU-CS-EMP"
                val dept = doc.getString("department") ?: "Computer Science"
                val role = doc.getString("role") ?: "teacher"
                @Suppress("UNCHECKED_CAST")
                val assignedCodes = (doc.get("assignedCourseCodes") as? List<String>) ?: emptyList()
                InstructorUser(
                    id = uid,
                    name = name,
                    email = email,
                    department = dept,
                    role = role,
                    employeeId = empId,
                    assignedCourseCodes = assignedCodes
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.d(TAG, "Error fetching profile from Firestore: ${e.localizedMessage}")
            null
        }
    }

    suspend fun fetchInstructorSelectedCourses(instructorId: String): List<Course> {
        val effectiveUid = instructorId.ifBlank { FirebaseAuthManager.getCurrentUser()?.uid ?: "" }
        if (effectiveUid.isBlank()) {
            Log.d(TAG, "Instructor ID is blank. Loaded 0 courses.")
            return emptyList()
        }

        return try {
            val firestore = FirebaseFirestore.getInstance()

            // 0. Courses added during teacher sign-up live in the "courses" collection
            val teacherCourses = firestore.collection("courses")
                .whereEqualTo("teacherId", effectiveUid)
                .get()
                .await()
            if (!teacherCourses.isEmpty) {
                val list = teacherCourses.documents.map { d ->
                    val code = d.getString("code") ?: ""
                    Course(
                        id = d.id,
                        code = code,
                        name = d.getString("title") ?: "Course $code",
                        department = d.getString("department") ?: "Computer Science",
                        enrolledStudentsCount = 0,
                        buildingRoom = "",
                        schedule = "",
                        classYear = d.getString("academicYear") ?: "",
                        semester = d.getString("semester") ?: ""
                    )
                }
                Log.d(TAG, "Loaded ${list.size} courses from 'courses' for '$effectiveUid'")
                return list
            }

            // 1. Fetch from "instructor_courses" collection
            // 1. Fetch from "instructor_courses" collection
            val doc = firestore.collection("instructor_courses").document(effectiveUid).get().await()
            @Suppress("UNCHECKED_CAST")
            var selectedCodes = if (doc.exists()) {
                (doc.get("courseCodes") as? List<String>) ?: emptyList()
            } else {
                emptyList()
            }

            // Fallback to "users" collection document if instructor_courses record is pending
            if (selectedCodes.isEmpty()) {
                val userProfile = fetchInstructorProfile(effectiveUid)
                selectedCodes = userProfile?.assignedCourseCodes ?: emptyList()
            }

            if (selectedCodes.isEmpty()) {
                Log.d(TAG, "No course selections found in 'instructor_courses' for Instructor ID '$effectiveUid'. Loaded 0 courses.")
                return emptyList()
            }

            // 2. Perform JOIN with CourseCatalogDataSource to get full Course details (Requirement 3)
            val joinedCourses = selectedCodes.mapNotNull { code ->
                CourseCatalogDataSource.findCourseByCodeOrId(code) ?: Course(
                    id = code.lowercase().replace(" ", "-"),
                    code = code,
                    name = "Course $code",
                    department = "Computer Science",
                    enrolledStudentsCount = 38,
                    buildingRoom = "Tech Block B - Lab 204",
                    schedule = "Mon / Wed 10:30 AM",
                    classYear = "Year IV",
                    semester = "Semester I"
                )
            }

            Log.d(TAG, "Loaded ${joinedCourses.size} selected courses for Instructor ID '$effectiveUid' from instructor_courses.")
            joinedCourses
        } catch (e: Exception) {
            Log.d(TAG, "Error fetching instructor_courses from Firestore: ${e.localizedMessage}")
            emptyList()
        }
    }
}
