package com.example.du_attendace_system.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.auth.UserSessionManager
import com.example.du_attendace_system.data.api.NetworkConfig
import com.example.du_attendace_system.data.auth.GoogleSignInFailure
import com.example.du_attendace_system.data.auth.GoogleSignInException
import com.example.du_attendace_system.data.model.PendingCourse
import com.example.du_attendace_system.data.model.TeacherProfile
import com.example.du_attendace_system.data.remote.TeacherAuthRepository
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Screen to open after a sign-in or verification check. */
enum class TeacherRoute {
    WELCOME,
    VERIFY,
    COMPLETE_PROFILE,
    HOME
}

/** Profile kept in memory between email sign-up and email verification. */
data class PendingTeacherProfile(
    val fullName: String,
    val email: String,
    val college: String = "",
    val department: String = "",
    val employeeId: String = "",
    val pendingCourses: List<PendingCourse> = emptyList(),
    val isGoogle: Boolean = false
)

/** Stable error codes mapped to strings in the UI layer. */
enum class TeacherAuthError {
    EMAIL_IN_USE,
    INVALID_EMAIL,
    WEAK_PASSWORD,
    WRONG_CREDENTIALS,
    NOT_ALLOWED,
    TOO_MANY_ATTEMPTS,
    NETWORK,
    RESEND_WAIT,
    GOOGLE_NO_ACCOUNT,
    GOOGLE_FAILED,
    CANCELLED,
    NO_TEACHER_ACCOUNT,
    GENERIC
}

class TeacherAuthViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: TeacherAuthRepository = TeacherAuthRepository()
) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("teacher_pending_profile", Context.MODE_PRIVATE)

    private var pendingProfile: PendingTeacherProfile? = null

    private val _verificationEmail = MutableStateFlow("")
    val verificationEmail: StateFlow<String> = _verificationEmail.asStateFlow()

    private val _cooldownSeconds = MutableStateFlow(0)
    val cooldownSeconds: StateFlow<Int> = _cooldownSeconds.asStateFlow()

    private var cooldownJob: Job? = null

    /** Google user who signed in but has no users/{uid} document yet. */
    private val _googleProfileDraft = MutableStateFlow<PendingTeacherProfile?>(null)
    val googleProfileDraft: StateFlow<PendingTeacherProfile?> = _googleProfileDraft.asStateFlow()

    /**
     * Create the Firebase email account, send the verification email and keep the
     * pending profile in memory. Firestore is not written here.
     */
    fun registerEmail(
        fullName: String,
        email: String,
        password: String,
        college: String,
        department: String,
        employeeId: String,
        pendingCourses: List<PendingCourse>,
        onVerificationSent: () -> Unit,
        onError: (TeacherAuthError) -> Unit
    ) {
        viewModelScope.launch {
            val created = repository.createEmailAccount(email.trim(), password)
            val uid = created.getOrElse { e ->
                onError(mapError(e))
                return@launch
            }
            val sent = repository.sendVerificationEmail()
            if (sent.isFailure) {
                // Remove the half-created account so the user can retry cleanly.
                repository.deleteCurrentAccount()
                onError(mapError(sent.exceptionOrNull()!!))
                return@launch
            }
            pendingProfile = PendingTeacherProfile(
                fullName = fullName.trim(),
                email = email.trim(),
                college = college.trim(),
                department = department.trim(),
                employeeId = employeeId.trim(),
                pendingCourses = pendingCourses,
                isGoogle = false
            )
            savePendingProfile(pendingProfile!!)
            _verificationEmail.value = email.trim()
            startCooldown()
            onVerificationSent()
        }
    }

    /** Resend the verification email during the 60-second cooldown window. */
    fun resendVerification(onResult: (TeacherAuthError?) -> Unit) {
        if (_cooldownSeconds.value > 0) {
            onResult(TeacherAuthError.RESEND_WAIT)
            return
        }
        viewModelScope.launch {
            val result = repository.sendVerificationEmail()
            result.onSuccess {
                startCooldown()
                onResult(null)
            }.onFailure { e ->
                onResult(mapError(e))
            }
        }
    }

    /** Reload the Firebase user and route after the email is verified. */
    fun checkVerified(
        onVerified: (TeacherRoute) -> Unit,
        onNotYet: () -> Unit,
        onVerificationFailed: (String) -> Unit,
        onSaveFailed: (String) -> Unit
    ) {
        viewModelScope.launch {
            val verified = try {
                repository.refreshVerification()
            } catch (e: Exception) {
                onVerificationFailed(detailedFirebaseError(e))
                return@launch
            }
            if (!verified) {
                onNotYet()
                return@launch
            }
            val pending = pendingProfile ?: loadPendingProfile().also { pendingProfile = it }
            if (pending != null) {
                val uid = repository.currentUser()?.uid ?: ""
                val saved = repository.saveTeacherProfile(
                    TeacherProfile(
                        uid = uid,
                        role = "teacher",
                        fullName = pending.fullName,
                        email = pending.email,
                        college = pending.college,
                        department = pending.department,
                        employeeId = pending.employeeId
                    )
                )
                saved.exceptionOrNull()?.let { error ->
                    onSaveFailed(detailedFirebaseError(error))
                    return@launch
                }
                for (course in pending.pendingCourses) {
                    repository.createCourse(
                        teacherId = uid,
                        teacherName = pending.fullName,
                        college = pending.college,
                        department = pending.department,
                        course = course
                    )
                }
                pendingProfile = null
                clearPendingProfile()
                onVerified(TeacherRoute.HOME)
                return@launch
            }
            onVerified(routeAfterLogin())
        }
    }

    /** Sign in with Google. Returns true when users/{uid} already exists. */
    fun signInWithGoogle(
        idToken: String,
        onNeedsProfile: (fullName: String, email: String) -> Unit,
        onReady: (TeacherRoute) -> Unit,
        onError: (TeacherAuthError) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.signInWithGoogle(idToken)
            result.onSuccess { profileExists ->
                if (profileExists) {
                    val uid = repository.currentUser()?.uid.orEmpty()
                    val profile = repository.getTeacherProfile(uid).getOrElse { e ->
                        repository.signOut()
                        onError(mapError(e))
                        return@onSuccess
                    }
                    if (!TeacherAuthRepository.isTeacherProfile(profile)) {
                        repository.signOut()
                        onError(TeacherAuthError.NO_TEACHER_ACCOUNT)
                        return@onSuccess
                    }
                    onReady(routeAfterLogin())
                } else {
                    val user = repository.currentUser()
                    val fullName = user?.displayName.orEmpty()
                    val email = user?.email.orEmpty()
                    _googleProfileDraft.value = PendingTeacherProfile(fullName, email, isGoogle = true)
                    onNeedsProfile(fullName, email)
                }
            }.onFailure { e ->
                onError(mapError(e))
            }
        }
    }

    /** Save the Google teacher profile with approved = false. */
    fun completeGoogleProfile(
        fullName: String,
        email: String,
        college: String,
        department: String,
        employeeId: String,
        pendingCourses: List<PendingCourse>,
        onSuccess: () -> Unit,
        onError: (TeacherAuthError) -> Unit
    ) {
        viewModelScope.launch {
            val uid = repository.currentUser()?.uid ?: ""
            if (uid.isBlank()) {
                onError(TeacherAuthError.GENERIC)
                return@launch
            }
            val existingProfile = repository.getTeacherProfile(uid).getOrElse { e ->
                onError(mapError(e))
                return@launch
            }
            if (existingProfile != null) {
                repository.signOut()
                onError(TeacherAuthError.NO_TEACHER_ACCOUNT)
                return@launch
            }
            val saved = repository.saveTeacherProfile(
                TeacherProfile(
                    uid = uid,
                    role = "teacher",
                    fullName = fullName.trim(),
                    email = email.trim(),
                    college = college.trim(),
                    department = department.trim(),
                    employeeId = employeeId.trim()
                )
            )
            saved.onSuccess {
                for (course in pendingCourses) {
                    repository.createCourse(
                        teacherId = uid,
                        teacherName = fullName.trim(),
                        college = college.trim(),
                        department = department.trim(),
                        course = course
                    )
                }
                _googleProfileDraft.value = null
                onSuccess()
            }.onFailure { e ->
                onError(mapError(e))
            }
        }
    }

    /** Sign in with email, then route to the right screen for the account state. */
    fun signInWithEmail(
        email: String,
        password: String,
        onRouted: (TeacherRoute) -> Unit,
        onError: (TeacherAuthError) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.signInWithEmail(email.trim(), password)
            result.onSuccess {
                _verificationEmail.value = email.trim()
                val profile = repository.getTeacherProfile(repository.currentUser()?.uid.orEmpty())
                    .getOrElse { e ->
                        repository.signOut()
                        onError(mapError(e))
                        return@onSuccess
                    }
                if (!TeacherAuthRepository.isTeacherProfile(profile)) {
                    repository.signOut()
                    onError(TeacherAuthError.NO_TEACHER_ACCOUNT)
                    return@launch
                }
                onRouted(routeAfterLogin())
            }.onFailure { e ->
                onError(mapError(e))
            }
        }
    }

    /** Re-read the signed-in user profile and route to the right screen. */
    fun checkApproval(onResult: (TeacherRoute) -> Unit) {
        viewModelScope.launch {
            onResult(routeAfterLogin())
        }
    }

    /** Delete the current Firebase account and sign out. */
    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteCurrentAccount()
            signOut()
            onComplete()
        }
    }

    /** Send a password reset email. */
    fun sendPasswordReset(email: String, onResult: (TeacherAuthError?) -> Unit) {
        viewModelScope.launch {
            val result = repository.sendPasswordReset(email)
            result.onSuccess { onResult(null) }.onFailure { e -> onResult(mapError(e)) }
        }
    }

    /** Decide the next screen from the current user and users/{uid} profile. */
    suspend fun routeAfterLogin(): TeacherRoute {
        val user = repository.currentUser() ?: return TeacherRoute.WELCOME

        val hasPasswordProvider = user.providerData.any { it.providerId == "password" }
        if (hasPasswordProvider && !user.isEmailVerified) {
            if (_verificationEmail.value.isBlank()) {
                _verificationEmail.value = user.email.orEmpty()
            }
            return TeacherRoute.VERIFY
        }

        val profile = repository.getTeacherProfile(user.uid).getOrElse { e ->
            Log.e("TeacherAuthViewModel", "Could not verify teacher profile.", e)
            return TeacherRoute.WELCOME
        } ?: return TeacherRoute.COMPLETE_PROFILE
        if (!TeacherAuthRepository.isTeacherProfile(profile)) {
            repository.signOut()
            return TeacherRoute.WELCOME
        }
        return TeacherRoute.HOME
    }

    fun signOut() {
        pendingProfile = null
        clearPendingProfile()
        _googleProfileDraft.value = null
        _verificationEmail.value = ""
        pendingProfile = null
        repository.signOut()
        FirebaseAuthManager.signOut()
        UserSessionManager.clearSession()
        NetworkConfig.authToken = null
    }

    private fun startCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (remaining in 60 downTo 1) {
                _cooldownSeconds.value = remaining
                delay(1000)
            }
            _cooldownSeconds.value = 0
        }
    }

    private fun savePendingProfile(p: PendingTeacherProfile) {
        val courses = org.json.JSONArray()
        for (c in p.pendingCourses) {
            val o = org.json.JSONObject()
            o.put("code", c.code)
            o.put("title", c.title)
            o.put("semester", c.semester)
            o.put("academicYear", c.academicYear)
            courses.put(o)
        }
        val o = org.json.JSONObject()
        o.put("fullName", p.fullName)
        o.put("email", p.email)
        o.put("college", p.college)
        o.put("department", p.department)
        o.put("employeeId", p.employeeId)
        o.put("isGoogle", p.isGoogle)
        o.put("pendingCourses", courses)
        prefs.edit().putString("data", o.toString()).apply()
    }

    private fun loadPendingProfile(): PendingTeacherProfile? {
        val s = prefs.getString("data", null) ?: return null
        return try {
            val o = org.json.JSONObject(s)
            val arr = o.optJSONArray("pendingCourses") ?: org.json.JSONArray()
            val courses = (0 until arr.length()).map { i ->
                val c = arr.getJSONObject(i)
                PendingCourse(
                    code = c.optString("code"),
                    title = c.optString("title"),
                    semester = c.optString("semester"),
                    academicYear = c.optString("academicYear")
                )
            }
            PendingTeacherProfile(
                fullName = o.optString("fullName"),
                email = o.optString("email"),
                college = o.optString("college"),
                department = o.optString("department"),
                employeeId = o.optString("employeeId"),
                pendingCourses = courses,
                isGoogle = o.optBoolean("isGoogle")
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun clearPendingProfile() {
        prefs.edit().remove("data").apply()
    }

    private fun detailedFirebaseError(error: Throwable): String {
        var cause: Throwable? = error
        var authError: FirebaseAuthException? = null
        var firestoreError: FirebaseFirestoreException? = null
        while (cause != null) {
            if (authError == null) authError = cause as? FirebaseAuthException
            if (firestoreError == null) firestoreError = cause as? FirebaseFirestoreException
            cause = cause.cause
        }
        return when {
            authError != null ->
                "Firebase Authentication [${authError.errorCode}]: ${authError.localizedMessage ?: "request failed"}"
            firestoreError != null ->
                "Firestore [${firestoreError.code}]: ${firestoreError.localizedMessage ?: "request failed"}"
            else -> "${error.javaClass.simpleName}: ${error.localizedMessage ?: "request failed"}"
        }
    }

    private fun mapError(e: Throwable): TeacherAuthError {
        val firebase = e as? FirebaseAuthException ?: e.cause as? FirebaseAuthException
        return when (firebase?.errorCode) {
            "ERROR_EMAIL_ALREADY_IN_USE" -> TeacherAuthError.EMAIL_IN_USE
            "ERROR_INVALID_EMAIL" -> TeacherAuthError.INVALID_EMAIL
            "ERROR_WEAK_PASSWORD" -> TeacherAuthError.WEAK_PASSWORD
            "ERROR_OPERATION_NOT_ALLOWED" -> TeacherAuthError.NOT_ALLOWED
            "ERROR_TOO_MANY_ATTEMPTS_TRY_LATER" -> TeacherAuthError.TOO_MANY_ATTEMPTS
            "ERROR_NETWORK_REQUEST_FAILED" -> TeacherAuthError.NETWORK
            "ERROR_USER_NOT_FOUND", "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> TeacherAuthError.WRONG_CREDENTIALS
            else -> if (e is GoogleSignInException) {
                when (e.failure) {
                    GoogleSignInFailure.CANCELLED -> TeacherAuthError.CANCELLED
                    GoogleSignInFailure.NO_ACCOUNT -> TeacherAuthError.GOOGLE_NO_ACCOUNT
                    else -> TeacherAuthError.GOOGLE_FAILED
                }
            } else TeacherAuthError.GENERIC
        }
    }

    companion object {
        fun googleError(e: Throwable): TeacherAuthError {
            return (e as? GoogleSignInException)?.let {
                when (it.failure) {
                    GoogleSignInFailure.CANCELLED -> TeacherAuthError.CANCELLED
                    GoogleSignInFailure.NO_ACCOUNT -> TeacherAuthError.GOOGLE_NO_ACCOUNT
                    else -> TeacherAuthError.GOOGLE_FAILED
                }
            } ?: TeacherAuthError.GOOGLE_FAILED
        }
    }
}