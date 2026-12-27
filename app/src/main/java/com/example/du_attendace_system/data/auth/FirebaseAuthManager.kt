package com.example.du_attendace_system.data.auth

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

object FirebaseAuthManager {

    private const val TAG = "FirebaseAuthManager"

    private val auth: FirebaseAuth? by lazy {
        try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun signIn(email: String, pass: String): String {
        val firebaseAuth = auth
        if (firebaseAuth != null) {
            val authResult = firebaseAuth.signInWithEmailAndPassword(email, pass).await()
            val user = authResult.user ?: throw Exception("Firebase Auth failed: Null user returned")
            
            // Reload user state from Firebase servers to ensure latest isEmailVerified flag
            user.reload().await()
            
            return getIdToken(user, forceRefresh = true)
        } else {
            return "mock-firebase-id-token-cs-instructor-${System.currentTimeMillis()}"
        }
    }

    suspend fun signUp(email: String, pass: String): String {
        val firebaseAuth = auth
        if (firebaseAuth != null) {
            val authResult = firebaseAuth.createUserWithEmailAndPassword(email, pass).await()
            val user = authResult.user ?: throw Exception("Firebase Registration failed: Null user returned")
            
            // Send email verification - throw if error occurs so UI shows exact reason
            try {
                user.sendEmailVerification().await()
                Log.d(TAG, "Successfully sent Firebase Email Verification link to: $email")
            } catch (e: Exception) {
                Log.d(TAG, "Failed sending verification email: ${e.localizedMessage}")
                throw Exception("Account created, but sending verification email failed: ${e.localizedMessage}. Please verify '$email' is a valid inbox.")
            }

            return getIdToken(user, forceRefresh = true)
        } else {
            return "mock-firebase-id-token-cs-instructor-${System.currentTimeMillis()}"
        }
    }

    suspend fun sendEmailVerification() {
        val user = getCurrentUser()
        if (user != null) {
            user.sendEmailVerification().await()
            Log.d(TAG, "Resent email verification link to: ${user.email}")
        } else {
            throw Exception("No active user session to resend verification email.")
        }
    }

    suspend fun isEmailVerified(): Boolean {
        val user = getCurrentUser() ?: return false
        user.reload().await()
        val verified = user.isEmailVerified
        Log.d(TAG, "Checked isEmailVerified for ${user.email}: $verified")
        return verified
    }

    suspend fun getIdToken(user: FirebaseUser? = getCurrentUser(), forceRefresh: Boolean = false): String {
        if (user != null) {
            val tokenResult = user.getIdToken(forceRefresh).await()
            return tokenResult.token ?: throw Exception("Null Firebase ID token")
        }
        val firebaseAuth = auth
        if (firebaseAuth?.currentUser != null) {
            val tokenResult = firebaseAuth.currentUser!!.getIdToken(forceRefresh).await()
            return tokenResult.token ?: throw Exception("Null Firebase ID token")
        }
        return "mock-firebase-id-token-cs-instructor-${System.currentTimeMillis()}"
    }

    fun getCurrentUser(): FirebaseUser? {
        return auth?.currentUser
    }

    fun signOut() {
        try {
            auth?.signOut()
        } catch (e: Exception) {
            // Ignored if auth is null
        }
    }
}
