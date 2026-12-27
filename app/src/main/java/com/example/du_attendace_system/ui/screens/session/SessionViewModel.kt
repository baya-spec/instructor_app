package com.example.du_attendace_system.ui.screens.session

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.remote.TeacherAuthRepository
import com.example.du_attendace_system.data.model.AttendanceSession
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.model.SessionStatus
import com.example.du_attendace_system.data.model.StudentCheckIn
import com.example.du_attendace_system.data.qr.QrCodeGenerator
import com.example.du_attendace_system.data.repository.AttendanceRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

data class SessionUiState(
    val session: AttendanceSession? = null,
    val liveCheckIns: List<StudentCheckIn> = emptyList(),
    val selectedDurationMinutes: Int = 30,
    val selectedGeofenceId: String = "CS_BUILDING_ZONE_A",
    val isQrDialogVisible: Boolean = false,
    val qrBitmap: Bitmap? = null,
    val selectedStudentForOverride: StudentCheckIn? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val formattedRemainingTime: String = "30:00",
    val expirationSyncPending: Boolean = false
)

class SessionViewModel(
    private val attendanceRepository: AttendanceRepository = AttendanceRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(SessionUiState())
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var liveCheckInsJob: Job? = null
    private var attendanceListener: ListenerRegistration? = null
    private var expirationRetryJob: Job? = null

    private var tokenRotationJob: kotlinx.coroutines.Job? = null
    private var currentToken: String = ""
    private val teacherAuthRepository = TeacherAuthRepository()

    fun loadOrCreateSession(sessionId: String) {
        timerJob?.cancel()
        liveCheckInsJob?.cancel()
        tokenRotationJob?.cancel()
        expirationRetryJob?.cancel()
        attendanceListener?.remove()
        attendanceListener = null
        currentToken = ""
        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                session = null,
                liveCheckIns = emptyList(),
                expirationSyncPending = false
            )
        }
        viewModelScope.launch {
            try {
                val firestore = FirebaseFirestore.getInstance()
                val doc = loadOwnedSession(sessionId)
                val courseId = doc.getString("courseId") ?: ""
                val courseCode = doc.getString("courseCode") ?: courseId
                val courseName = doc.getString("courseTitle") ?: courseCode
                val roomId = doc.getString("roomId") ?: ""
                val startAt = doc.getTimestamp("startAt")
                val endAt = doc.getTimestamp("endAt")
                var active = doc.getBoolean("active") ?: false
                val paused = doc.getBoolean("paused") ?: false
                val cancelled = doc.getBoolean("cancelled") ?: false
                var expirationSyncPending = false
                var expirationError: String? = null
                val needsClosure = active && !paused && !cancelled &&
                    (endAt == null || endAt.toDate().time <= System.currentTimeMillis())
                if (needsClosure) {
                    try {
                        if (persistExpirationIfDue(sessionId)) {
                            active = false
                        } else {
                            loadOrCreateSession(sessionId)
                            return@launch
                        }
                    } catch (e: Exception) {
                        active = false
                        expirationSyncPending = true
                        expirationError =
                            "The timer expired locally, but Firestore could not confirm closure. Retrying; the backend may still consider this session active."
                        Log.e("SessionViewModel", "Could not reconcile expired session $sessionId.", e)
                    }
                }
                currentToken = try {
                    firestore.collection("sessionTokens").document(sessionId)
                        .get().await().getString("token").orEmpty()
                } catch (e: Exception) {
                    Log.w("SessionViewModel", "Could not load the current QR token.", e)
                    ""
                }
                val durationMinutes = if (startAt != null && endAt != null) {
                    ((endAt.seconds - startAt.seconds) / 60).toInt().coerceAtLeast(1)
                } else 30
                val nowMillis = System.currentTimeMillis()
                val remaining = if (needsClosure || expirationSyncPending) 0 else if (endAt != null) {
                    ((endAt.toDate().time - nowMillis + 999L) / 1_000L).toInt().coerceAtLeast(0)
                } else {
                    durationMinutes * 60
                }
                val session = AttendanceSession(
                    id = sessionId,
                    courseId = courseId,
                    courseCode = courseCode,
                    courseName = courseName,
                    buildingRoom = roomId,
                    startTime = startAt?.toDate()?.toString().orEmpty(),
                    durationMinutes = durationMinutes,
                    remainingSeconds = remaining,
                    presentCount = 0,
                    totalEnrolled = 0,
                    status = when {
                        cancelled -> SessionStatus.CANCELLED
                        !active -> SessionStatus.COMPLETED
                        paused -> SessionStatus.PAUSED
                        else -> SessionStatus.ACTIVE
                    },
                    geofenceId = roomId
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        session = session,
                        formattedRemainingTime = formatSeconds(remaining),
                        errorMessage = expirationError,
                        expirationSyncPending = expirationSyncPending
                    )
                }
                if (expirationSyncPending) {
                    retryExpiredSessionSync(sessionId)
                }
                if (active && !paused && !cancelled && remaining > 0) {
                    startTimer()
                    startTokenRotation(sessionId)
                }
                startLiveCheckInsStream(sessionId)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        session = null,
                        errorMessage = "Could not load the session: ${e.localizedMessage ?: "unknown error"}"
                    )
                }
            }
        }
    }

    private suspend fun loadOwnedSession(sessionId: String): com.google.firebase.firestore.DocumentSnapshot {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: throw SecurityException("Sign in with a teacher account to access this session.")
        val profile = teacherAuthRepository.getTeacherProfile(uid).getOrElse { throw it }
        if (!TeacherAuthRepository.isTeacherProfile(profile)) {
            throw SecurityException("This account is not authorized as a teacher.")
        }
        val doc = FirebaseFirestore.getInstance().collection("sessions")
            .document(sessionId).get(Source.SERVER).await()
        if (!doc.exists()) throw IllegalStateException("Session $sessionId does not exist.")
        if (doc.getString("teacherId") != uid) {
            throw SecurityException("This session is not owned by the signed-in teacher.")
        }
        return doc
    }

    // Client-side expiry is best-effort; trusted backend code must also reject late check-ins.
    private suspend fun persistExpirationIfDue(sessionId: String): Boolean {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: throw SecurityException("Sign in with a teacher account to close this session.")
        val profile = teacherAuthRepository.getTeacherProfile(uid).getOrElse { throw it }
        if (!TeacherAuthRepository.isTeacherProfile(profile)) {
            throw SecurityException("This account is not authorized as a teacher.")
        }
        val firestore = FirebaseFirestore.getInstance()
        val sessionRef = firestore.collection("sessions").document(sessionId)
        return firestore.runTransaction { transaction ->
            val doc = transaction.get(sessionRef)
            if (!doc.exists() || doc.getString("teacherId") != uid) {
                throw SecurityException("This session is not owned by the signed-in teacher.")
            }
            val active = doc.getBoolean("active") == true
            val paused = doc.getBoolean("paused") == true
            val cancelled = doc.getBoolean("cancelled") == true
            val endAt = doc.getTimestamp("endAt")
            val expired = active && !paused && !cancelled &&
                (endAt == null || endAt.toDate().time <= System.currentTimeMillis())
            if (expired) {
                transaction.update(sessionRef, mapOf("active" to false, "paused" to false))
            }
            expired
        }.await()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_uiState.value.session?.status == SessionStatus.ACTIVE) {
                delay(1000L)
                val currentSession = _uiState.value.session ?: break
                if (currentSession.remainingSeconds > 1) {
                    val newRemaining = currentSession.remainingSeconds - 1
                    val updatedSession = currentSession.copy(remainingSeconds = newRemaining)
                    _uiState.update {
                        it.copy(
                            session = updatedSession,
                            formattedRemainingTime = formatSeconds(newRemaining)
                        )
                    }
                } else {
                    expireSession(currentSession.id)
                    break
                }
            }
        }
    }

    private suspend fun expireSession(sessionId: String) {
        tokenRotationJob?.cancel()
        _uiState.update { state ->
            if (state.session?.id != sessionId) return@update state
            state.copy(
                session = state.session.copy(status = SessionStatus.COMPLETED, remainingSeconds = 0),
                formattedRemainingTime = "00:00",
                isQrDialogVisible = false,
                qrBitmap = null,
                expirationSyncPending = true,
                errorMessage = "The timer expired locally; confirming Firestore closure."
            )
        }
        try {
            if (persistExpirationIfDue(sessionId)) {
                setLocallyExpired(sessionId, syncPending = false, message = null)
            } else {
                loadOrCreateSession(sessionId)
            }
        } catch (e: Exception) {
            Log.e("SessionViewModel", "Could not persist expiration for session $sessionId.", e)
            setLocallyExpired(
                sessionId,
                syncPending = true,
                message = "The timer expired locally, but Firestore could not confirm closure. Retrying; the backend may still consider this session active."
            )
            retryExpiredSessionSync(sessionId)
        }
    }

    private fun setLocallyExpired(sessionId: String, syncPending: Boolean, message: String?) {
        timerJob?.cancel()
        tokenRotationJob?.cancel()
        _uiState.update { state ->
            if (state.session?.id != sessionId) return@update state
            state.copy(
                session = state.session.copy(status = SessionStatus.COMPLETED, remainingSeconds = 0),
                formattedRemainingTime = "00:00",
                isQrDialogVisible = false,
                qrBitmap = null,
                expirationSyncPending = syncPending,
                errorMessage = message
            )
        }
    }

    private fun retryExpiredSessionSync(sessionId: String) {
        expirationRetryJob?.cancel()
        expirationRetryJob = viewModelScope.launch {
            while (_uiState.value.expirationSyncPending &&
                _uiState.value.session?.id == sessionId
            ) {
                delay(5_000L)
                try {
                    if (persistExpirationIfDue(sessionId)) {
                        setLocallyExpired(sessionId, syncPending = false, message = null)
                        return@launch
                    }
                    loadOrCreateSession(sessionId)
                    return@launch
                } catch (e: Exception) {
                    Log.e("SessionViewModel", "Retrying expired session closure failed.", e)
                    _uiState.update {
                        it.copy(
                            errorMessage = "Session is expired locally, but Firestore closure is still unconfirmed. Retrying."
                        )
                    }
                }
            }
        }
    }

    private fun startLiveCheckInsStream(sessionId: String) {
        liveCheckInsJob?.cancel()
        attendanceListener?.remove()
        attendanceListener = FirebaseFirestore.getInstance().collection("attendance")
            .whereEqualTo("sessionId", sessionId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("SessionViewModel", "Could not observe live attendance.", error)
                    _uiState.update {
                        it.copy(errorMessage = "Could not load live attendance: ${error.localizedMessage ?: "unknown error"}")
                    }
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val checkIns = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("studentName") ?: return@mapNotNull null
                    val id = doc.getString("studentId") ?: doc.getString("studentUid") ?: "N/A"
                    val time = doc.getTimestamp("markedAt")?.toDate()?.toString() ?: "Just Now"
                    val method = doc.getString("authMethod") ?: "GPS_GEOFENCE"
                    val status = doc.getString("status") ?: "PRESENT"
                    StudentCheckIn(id, name, time, method, status)
                }
                _uiState.update { state ->
                    val updatedSession = state.session?.copy(
                        presentCount = checkIns.count { it.status == "PRESENT" }
                    )
                    state.copy(
                        session = updatedSession,
                        liveCheckIns = checkIns
                    )
                }
            }
    }

    fun pauseSession() {
        val currentSession = _uiState.value.session ?: return
        timerJob?.cancel()
        viewModelScope.launch {
            try {
                val session = loadOwnedSession(currentSession.id)
                session.reference
                    .update("paused", true).await()
                tokenRotationJob?.cancel()
                _uiState.update {
                    it.copy(
                        session = currentSession.copy(status = SessionStatus.PAUSED),
                        isQrDialogVisible = false,
                        qrBitmap = null,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Could not pause attendance session.", e)
                _uiState.update { it.copy(errorMessage = "Could not pause the session: ${e.localizedMessage}") }
                startTimer()
            }
        }
    }

    fun resumeSession() {
        val currentSession = _uiState.value.session ?: return
        if (currentSession.remainingSeconds <= 0) {
            endSession()
            return
        }
        viewModelScope.launch {
            try {
                val session = loadOwnedSession(currentSession.id)
                session.reference
                    .update(
                        mapOf(
                            "paused" to false,
                            "endAt" to Timestamp(
                                Date(System.currentTimeMillis() + currentSession.remainingSeconds * 1_000L)
                            )
                        )
                    ).await()
                _uiState.update {
                    it.copy(session = currentSession.copy(status = SessionStatus.ACTIVE), errorMessage = null)
                }
                startTimer()
                startTokenRotation(currentSession.id)
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Could not resume attendance session.", e)
                _uiState.update { it.copy(errorMessage = "Could not resume the session: ${e.localizedMessage}") }
            }
        }
    }

    fun endSession() {
        val currentSession = _uiState.value.session ?: return
        viewModelScope.launch {
            try {
                val session = loadOwnedSession(currentSession.id)
                session.reference.update(
                    mapOf("active" to false, "paused" to false)
                ).await()
                timerJob?.cancel()
                liveCheckInsJob?.cancel()
                tokenRotationJob?.cancel()
                attendanceListener?.remove()
                attendanceListener = null
                _uiState.update {
                    it.copy(
                        session = currentSession.copy(status = SessionStatus.COMPLETED, remainingSeconds = 0),
                        formattedRemainingTime = "00:00",
                        isQrDialogVisible = false,
                        qrBitmap = null,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Could not end attendance session.", e)
                _uiState.update { it.copy(errorMessage = "Could not end the session: ${e.localizedMessage}") }
            }
        }
    }

    fun cancelSession() {
        val currentSession = _uiState.value.session ?: return
        viewModelScope.launch {
            try {
                val session = loadOwnedSession(currentSession.id)
                session.reference.update(
                        mapOf(
                            "active" to false,
                            "paused" to false,
                            "cancelled" to true,
                            "cancelledAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                timerJob?.cancel()
                liveCheckInsJob?.cancel()
                tokenRotationJob?.cancel()
                attendanceListener?.remove()
                attendanceListener = null
                _uiState.update {
                    it.copy(
                        session = currentSession.copy(
                            status = SessionStatus.CANCELLED,
                            remainingSeconds = 0
                        ),
                        formattedRemainingTime = "00:00",
                        isQrDialogVisible = false,
                        qrBitmap = null,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Could not cancel attendance session.", e)
                _uiState.update { it.copy(errorMessage = "Could not cancel the session: ${e.localizedMessage}") }
            }
        }
    }

    fun resetSessionState() {
        timerJob?.cancel()
        liveCheckInsJob?.cancel()
        tokenRotationJob?.cancel()
        expirationRetryJob?.cancel()
        currentToken = ""
        _uiState.value = SessionUiState()
    }

    fun showBackupQrCode() {
        val currentSession = _uiState.value.session ?: return
        if (currentSession.status != SessionStatus.ACTIVE) {
            _uiState.update { it.copy(errorMessage = "The attendance session is not active.") }
            return
        }
        if (currentToken.isBlank()) {
            _uiState.update { it.copy(errorMessage = "The QR token is not available. Check the connection and try again.") }
            return
        }
        val bitmap = generateQrBitmap(currentSession.id, currentToken)
        if (bitmap == null) {
            _uiState.update { it.copy(errorMessage = "Could not generate the attendance QR code.") }
            return
        }
        _uiState.update {
            it.copy(
                isQrDialogVisible = true,
                qrBitmap = bitmap,
                errorMessage = null
            )
        }
    }

    private fun startTokenRotation(sessionId: String) {
        tokenRotationJob?.cancel()
        tokenRotationJob = viewModelScope.launch {
            while (_uiState.value.session?.status == SessionStatus.ACTIVE) {
                val token = UUID.randomUUID().toString()
                try {
                    FirebaseFirestore.getInstance().collection("sessionTokens").document(sessionId)
                        .set(mapOf("token" to token, "updatedAt" to FieldValue.serverTimestamp())).await()
                    currentToken = token
                    if (_uiState.value.isQrDialogVisible) {
                        val bitmap = generateQrBitmap(sessionId, token)
                        if (bitmap != null) {
                            _uiState.update {
                                if (it.isQrDialogVisible) it.copy(qrBitmap = bitmap, errorMessage = null) else it
                            }
                        } else {
                            _uiState.update {
                                it.copy(errorMessage = "Could not refresh the attendance QR code.")
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("SessionViewModel", "Could not rotate attendance QR token.", e)
                    _uiState.update {
                        it.copy(errorMessage = "Could not refresh the attendance QR code: ${e.localizedMessage}")
                    }
                }
                delay(12000L)
            }
        }
    }

    fun hideBackupQrCode() {
        _uiState.update { it.copy(isQrDialogVisible = false, qrBitmap = null) }
    }

    private fun generateQrBitmap(sessionId: String, token: String): Bitmap? =
        QrCodeGenerator.generateQrBitmap("geoattend://attendance?session=$sessionId&token=$token")

    fun selectStudentForOverride(student: StudentCheckIn?) {
        _uiState.update { it.copy(selectedStudentForOverride = student) }
    }

    fun applyManualOverride(studentId: String, newStatus: String) {
        val currentSession = _uiState.value.session ?: return
        viewModelScope.launch {
            try {
                loadOwnedSession(currentSession.id)
                when (val result = attendanceRepository.overrideAttendance(
                    sessionId = currentSession.id,
                    studentId = studentId,
                    newStatus = newStatus
                )) {
                    is NetworkResult.Success -> _uiState.update { state ->
                        val updatedCheckIns = state.liveCheckIns.map { checkIn ->
                            if (checkIn.studentId == studentId) {
                                checkIn.copy(status = newStatus, method = "MANUAL_OVERRIDE")
                            } else checkIn
                        }
                        state.copy(
                            liveCheckIns = updatedCheckIns,
                            selectedStudentForOverride = null,
                            errorMessage = null
                        )
                    }
                    is NetworkResult.Error -> _uiState.update { it.copy(errorMessage = result.message) }
                    NetworkResult.Loading -> Unit
                }
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Could not verify session access for attendance override.", e)
                _uiState.update {
                    it.copy(errorMessage = "Could not apply the override: ${e.localizedMessage ?: "access denied"}")
                }
            }
        }
    }

    private fun formatSeconds(totalSeconds: Int): String {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    override fun onCleared() {
        timerJob?.cancel()
        liveCheckInsJob?.cancel()
        tokenRotationJob?.cancel()
        expirationRetryJob?.cancel()
        attendanceListener?.remove()
        attendanceListener = null
    }
}
