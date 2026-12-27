package com.example.du_attendace_system.data.repository

import com.example.du_attendace_system.data.api.NetworkConfig
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.auth.FirestoreManager
import com.example.du_attendace_system.data.auth.UserSessionManager
import com.example.du_attendace_system.data.model.HealthResponse
import com.example.du_attendace_system.data.model.InstructorUser
import com.example.du_attendace_system.data.model.LoginResponse
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.model.RegisterRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthRepository {

    suspend fun checkHealth(): NetworkResult<HealthResponse> = withContext(Dispatchers.IO) {
        try {
            val response = NetworkConfig.getApiService().checkHealth()
            if (response.isSuccessful && response.body() != null) {
                NetworkResult.Success(response.body()!!)
            } else {
                NetworkResult.Error("Backend endpoint unreachable (${response.code()})", response.code())
            }
        } catch (e: Exception) {
            NetworkResult.Error("Offline / Backend service unavailable: ${e.localizedMessage}")
        }
    }

    suspend fun login(email: String, password: String): NetworkResult<LoginResponse> = withContext(Dispatchers.IO) {
        try {
            val idToken = FirebaseAuthManager.signIn(email, password)
            NetworkConfig.authToken = idToken

            // Strict Email Verification Check: Block login if email is not verified
            val isVerified = FirebaseAuthManager.isEmailVerified()
            if (!isVerified) {
                FirebaseAuthManager.signOut()
                return@withContext NetworkResult.Error(
                    "Email verification required: Your email address ($email) is not verified yet. Please check your inbox and click the verification link before signing in."
                )
            }

            val uid = FirebaseAuthManager.getCurrentUser()?.uid ?: ""
            val firestoreProfile = if (uid.isNotBlank()) {
                FirestoreManager.fetchInstructorProfile(uid)
            } else null

            val instructorProfile = firestoreProfile ?: UserSessionManager.getOrFallbackInstructor(email)

            UserSessionManager.saveSession(instructorProfile)
            NetworkResult.Success(LoginResponse(token = idToken, instructor = instructorProfile))
        } catch (e: Exception) {
            NetworkResult.Error(e.localizedMessage ?: "Invalid login credentials.")
        }
    }

    suspend fun register(
        name: String,
        email: String,
        employeeId: String,
        password: String,
        selectedCourseCodes: List<String>
    ): NetworkResult<LoginResponse> = withContext(Dispatchers.IO) {
        try {
            // Step 1: Create user in Firebase Auth SDK & send verification email
            val idToken = FirebaseAuthManager.signUp(email, password)
            NetworkConfig.authToken = idToken

            // Step 2: Register instructor profile & course assignments with Spring Boot backend / Firestore
            val request = RegisterRequest(
                name = name,
                email = email,
                employeeId = employeeId,
                department = "Computer Science",
                passwordHash = password,
                assignedCourseIds = selectedCourseCodes
            )

            val response = NetworkConfig.getApiService().register(request)
            val registeredProfile = if (response.isSuccessful && response.body() != null) {
                response.body()!!.instructor
            } else {
                InstructorUser(
                    id = FirebaseAuthManager.getCurrentUser()?.uid ?: "INST-${System.currentTimeMillis().toString().takeLast(4)}",
                    name = name,
                    email = email,
                    department = "Computer Science",
                    role = "Instructor",
                    employeeId = employeeId,
                    assignedCourseCodes = selectedCourseCodes
                )
            }

            UserSessionManager.saveSession(registeredProfile)
            FirestoreManager.saveInstructorProfile(registeredProfile)
            NetworkResult.Success(LoginResponse(token = idToken, instructor = registeredProfile))
        } catch (e: Exception) {
            NetworkResult.Error(e.localizedMessage ?: "Registration failed.")
        }
    }

    suspend fun resendVerificationEmail(): NetworkResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            FirebaseAuthManager.sendEmailVerification()
            NetworkResult.Success(true)
        } catch (e: Exception) {
            NetworkResult.Error(e.localizedMessage ?: "Failed to resend verification email.")
        }
    }

    suspend fun fetchInstructorProfile(token: String = NetworkConfig.authToken ?: ""): NetworkResult<InstructorUser> = withContext(Dispatchers.IO) {
        try {
            val uid = FirebaseAuthManager.getCurrentUser()?.uid ?: ""
            if (uid.isNotBlank()) {
                val firestoreProfile = FirestoreManager.fetchInstructorProfile(uid)
                if (firestoreProfile != null) {
                    UserSessionManager.saveSession(firestoreProfile)
                    return@withContext NetworkResult.Success(firestoreProfile)
                }
            }

            val bearerToken = if (token.startsWith("Bearer ")) token else "Bearer $token"
            val response = NetworkConfig.getApiService().getProfile(bearerToken)
            if (response.isSuccessful && response.body() != null) {
                val remoteProfile = response.body()!!
                UserSessionManager.saveSession(remoteProfile)
                NetworkResult.Success(remoteProfile)
            } else {
                val cachedOrFallback = UserSessionManager.getOrFallbackInstructor()
                NetworkResult.Success(cachedOrFallback)
            }
        } catch (e: Exception) {
            val cachedOrFallback = UserSessionManager.getOrFallbackInstructor()
            NetworkResult.Success(cachedOrFallback)
        }
    }

    fun logout() {
        FirebaseAuthManager.signOut()
        UserSessionManager.clearSession()
        NetworkConfig.authToken = null
    }
}
