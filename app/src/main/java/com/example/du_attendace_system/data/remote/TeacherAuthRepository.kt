package com.example.du_attendace_system.data.remote

import android.util.Log
import com.example.du_attendace_system.data.model.PendingCourse
import com.example.du_attendace_system.data.model.TeacherProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

class TeacherAuthRepository {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    companion object {
        const val TAG = "TeacherAuthRepository"

        fun isTeacherProfile(profile: TeacherProfile?): Boolean =
            profile?.role?.trim()?.equals("teacher", ignoreCase = true) == true ||
                profile?.role?.trim()?.equals("instructor", ignoreCase = true) == true
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    suspend fun createEmailAccount(email: String, password: String): Result<String> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        result.user?.uid ?: throw Exception("Account created but no user id was returned.")
    }.onFailure { Log.e(TAG, "createEmailAccount failed", it) }

    suspend fun signInWithEmail(email: String, password: String): Result<String> = runCatching {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        result.user?.uid ?: throw Exception("Sign in failed.")
    }

    suspend fun sendVerificationEmail(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw Exception("No signed-in user.")
        Log.d(TAG, "Sending verification email to ${user.email}")
        user.sendEmailVerification().await()
        Log.d(TAG, "Verification email request accepted")
        Unit
    }.onFailure { Log.e(TAG, "sendVerificationEmail failed", it) }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }.onFailure { Log.e(TAG, "sendPasswordReset failed", it) }

    suspend fun refreshVerification(): Boolean {
        val user = auth.currentUser ?: throw IllegalStateException("No signed-in Firebase user.")
        try {
            user.reload().await()
        } catch (e: Exception) {
            logOperationFailure("Authentication reload", e)
            throw e
        }
        if (!user.isEmailVerified) return false
        try {
            user.getIdToken(true).await()
        } catch (e: Exception) {
            logOperationFailure("ID token refresh", e)
            throw e
        }
        return true
    }

    suspend fun saveTeacherProfile(profile: TeacherProfile): Result<Unit> = runCatching {
        val signedInUid = auth.currentUser?.uid ?: throw Exception("No signed-in user.")
        val uid = profile.uid.ifBlank { signedInUid }
        require(uid == signedInUid) { "Cannot save a teacher profile for a different account." }
        val profileRef = firestore.collection("users").document(uid)
        val existingProfile = try {
            profileRef.get(Source.SERVER).await()
        } catch (e: Exception) {
            logOperationFailure("Firestore profile lookup users/$uid", e)
            throw e
        }
        val data = mutableMapOf<String, Any>(
            "uid" to uid,
            "email" to (auth.currentUser?.email ?: profile.email),
            "name" to profile.fullName,
            "fullName" to profile.fullName,
            "role" to "teacher",
            "college" to profile.college,
            "department" to profile.department,
            "employeeId" to profile.employeeId
        )
        if (!existingProfile.exists()) data["createdAt"] = FieldValue.serverTimestamp()
        val writeOperation = if (existingProfile.exists()) "update" else "create"
        try {
            profileRef.set(data, SetOptions.merge()).await()
        } catch (e: Exception) {
            logOperationFailure("Firestore profile $writeOperation users/$uid", e)
            throw e
        }
        Unit
    }

    private fun logOperationFailure(operation: String, error: Exception) {
        val code = when (error) {
            is FirebaseAuthException -> error.errorCode
            is FirebaseFirestoreException -> error.code.name
            else -> "N/A"
        }
        Log.e(
            TAG,
            "$operation failed (Firebase exception: ${error.javaClass.simpleName}, code=$code)",
            error
        )
    }

    suspend fun getTeacherProfile(uid: String): Result<TeacherProfile?> = runCatching {
        require(uid.isNotBlank()) { "A signed-in user is required." }
        val doc = firestore.collection("users").document(uid).get(Source.SERVER).await()
        if (!doc.exists()) {
            null
        } else {
            TeacherProfile(
                uid = uid,
                role = doc.getString("role").orEmpty(),
                fullName = doc.getString("fullName") ?: "",
                email = doc.getString("email") ?: "",
                college = doc.getString("college") ?: "",
                department = doc.getString("department") ?: "",
                employeeId = doc.getString("employeeId") ?: "",
                createdAt = doc.getTimestamp("createdAt")
            )
        }
    }

    suspend fun signInWithGoogle(idToken: String): Result<Boolean> = runCatching {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(credential).await()
        val uid = result.user?.uid ?: throw Exception("Google sign in failed.")
        firestore.collection("users").document(uid).get().await().exists()
    }.onFailure { Log.e(TAG, "signInWithGoogle failed", it) }

    suspend fun deleteCurrentAccount(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw Exception("No signed-in user.")
        user.delete().await()
        Unit
    }.onFailure { Log.e(TAG, "deleteCurrentAccount failed", it) }

    suspend fun clearPendingCourses(uid: String): Result<Unit> = runCatching {
        firestore.collection("users").document(uid).update("pendingCourses", emptyList<Map<String, Any>>()).await()
        Unit
    }.onFailure { Log.e(TAG, "clearPendingCourses failed", it) }

    suspend fun createCourse(
        teacherId: String,
        teacherName: String,
        college: String,
        department: String,
        course: PendingCourse
    ): Result<Unit> = runCatching {
        val data = mapOf(
            "teacherId" to teacherId,
            "teacherName" to teacherName,
            "code" to course.code,
            "title" to course.title,
            "semester" to course.semester,
            "academicYear" to course.academicYear,
            "college" to college,
            "department" to department
        )
        firestore.collection("courses").add(data).await()
        Unit
    }.onFailure { Log.e(TAG, "createCourse failed", it) }

    fun signOut() {
        try {
            auth.signOut()
        } catch (e: Exception) {
            // Ignore sign-out errors when Firebase is not initialized.
        }
    }
}