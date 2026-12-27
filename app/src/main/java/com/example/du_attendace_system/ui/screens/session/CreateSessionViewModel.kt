package com.example.du_attendace_system.ui.screens.session

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.datasource.CourseCatalogDataSource
import com.example.du_attendace_system.data.location.ROOM_LENGTH_METERS
import com.example.du_attendace_system.data.location.ROOM_MARGIN_METERS
import com.example.du_attendace_system.data.location.ROOM_MAX_ACCURACY_METERS
import com.example.du_attendace_system.data.location.ROOM_BEARING_DEGREES
import com.example.du_attendace_system.data.location.ROOM_WIDTH_METERS
import com.example.du_attendace_system.data.location.isAcceptableRoomLocationAccuracy
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.remote.TeacherAuthRepository
import com.example.du_attendace_system.data.repository.CourseRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class CreateSessionUiState(
    val selectedCourse: Course? = null,
    val savedClassroomLocation: SavedClassroomLocation? = null,
    val durationMinutes: Int = 30,
    val roomName: String = "",
    val roomLengthText: String = ROOM_LENGTH_METERS.toInt().toString(),
    val roomWidthText: String = ROOM_WIDTH_METERS.toInt().toString(),
    val instructorLatitude: Double = 0.0,
    val instructorLongitude: Double = 0.0,
    val gpsAccuracyMeters: Float? = null,
    val gpsFixTimeMillis: Long? = null,
    val isGpsAcquired: Boolean = false,
    val isLocating: Boolean = false,
    val classroomLocationLoadFailed: Boolean = false,
    val gpsErrorMessage: String? = null,
    val isQrBackupEnabled: Boolean = true,
    val isLoading: Boolean = false,
    val isSessionCreated: Boolean = false,
    val createdSessionId: String? = null,
    val existingSessionIds: List<String> = emptyList(),
    val errorMessage: String? = null
)

data class SavedClassroomLocation(
    val latitude: Double,
    val longitude: Double,
    val roomName: String,
    val lengthMeters: Double,
    val widthMeters: Double,
    val bearingDegrees: Double,
    val marginMeters: Double,
    val maxAccuracyMeters: Double
)

class CreateSessionViewModel(
    private val courseRepository: CourseRepository = CourseRepository()
) : ViewModel() {

    private data class VerifiedTeacherSession(
        val uid: String,
        val tokenEmailVerified: Boolean
    )

    private class SessionOperationFailure(
        val operation: String,
        cause: Throwable
    ) : Exception("$operation failed", cause)

    private companion object {
        const val TAG = "CreateSessionViewModel"
        val sessionCreationMutex = Mutex()
    }

    private val _uiState = MutableStateFlow(CreateSessionUiState())
    val uiState: StateFlow<CreateSessionUiState> = _uiState.asStateFlow()
    private val teacherAuthRepository = TeacherAuthRepository()

    private suspend fun requireVerifiedTeacherSession(): VerifiedTeacherSession {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw SessionOperationFailure(
                "Authentication check",
                IllegalStateException("No signed-in Firebase user.")
            )

        try {
            user.reload().await()
        } catch (e: Exception) {
            throw SessionOperationFailure("Authentication reload", e)
        }
        if (!user.isEmailVerified) {
            throw SessionOperationFailure(
                "Email verification check",
                SecurityException("The signed-in user's email is not verified.")
            )
        }
        val tokenEmailVerified: Boolean
        try {
            val tokenResult = user.getIdToken(true).await()
            if (tokenResult.token.isNullOrBlank()) {
                throw IllegalStateException("Firebase returned an empty ID token.")
            }
            tokenEmailVerified = tokenResult.claims["email_verified"] as? Boolean ?: false
        } catch (e: Exception) {
            throw SessionOperationFailure("Firebase ID token refresh", e)
        }
        if (!tokenEmailVerified) {
            throw SessionOperationFailure(
                "Firebase ID token email_verified claim",
                SecurityException("The refreshed Firebase ID token is not verified.")
            )
        }

        val profile = try {
            teacherAuthRepository.getTeacherProfile(user.uid).getOrElse { throw it }
        } catch (e: Exception) {
            throw SessionOperationFailure("Teacher profile lookup users/${user.uid}", e)
        }
        if (profile?.role != "teacher") {
            throw SessionOperationFailure(
                "Teacher profile validation users/${user.uid}",
                SecurityException("A users/${user.uid} profile with role=teacher is required.")
            )
        }
        return VerifiedTeacherSession(
            uid = user.uid,
            tokenEmailVerified = tokenEmailVerified
        )
    }

    private fun displayOperationFailure(error: Throwable): String {
        val failure = error as? SessionOperationFailure
        val operation = failure?.operation ?: "Session operation"
        val cause = failure?.cause ?: error

        var current: Throwable? = cause
        var firebaseDetails: String? = null
        while (current != null && firebaseDetails == null) {
            firebaseDetails = when (current) {
                is FirebaseAuthException ->
                    "${current.javaClass.simpleName} [${current.errorCode}]: ${current.localizedMessage}"
                is FirebaseFirestoreException ->
                    "${current.javaClass.simpleName} [${current.code}]: ${current.localizedMessage}"
                else -> null
            }
            current = current.cause
        }
        val details = firebaseDetails
            ?: "${cause.javaClass.simpleName}: ${cause.localizedMessage ?: "unknown error"}"
        val message = "$operation failed: $details"
        Log.e(TAG, message, cause)
        return message
    }

    fun initCourse(courseId: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    selectedCourse = null,
                    savedClassroomLocation = null,
                    existingSessionIds = emptyList(),
                    classroomLocationLoadFailed = false,
                    errorMessage = null
                )
            }
            val result = courseRepository.getAssignedCourses()
            val assigned = if (result is NetworkResult.Success) result.data else emptyList()
            val course = assigned.firstOrNull {
                it.id == courseId || it.code.equals(courseId, ignoreCase = true)
            }
                ?: CourseCatalogDataSource.findCourseByCodeOrId(courseId)
            if (course == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedCourse = null,
                        errorMessage = "The selected course could not be found. Choose it from My Courses and try again."
                    )
                }
                return@launch
            }
            var verifiedTeacher: VerifiedTeacherSession? = null
            var existingSessionIds = emptyList<String>()
            var savedLocation: SavedClassroomLocation? = null
            var errorMessage: String? = null
            var locationLoadFailed = false
            try {
                verifiedTeacher = requireVerifiedTeacherSession()
            } catch (e: Exception) {
                errorMessage = displayOperationFailure(e)
            }
            val teacherId = verifiedTeacher?.uid.orEmpty()
            if (verifiedTeacher != null) {
                try {
                    val existingSessions = findOpenSessions(course, verifiedTeacher)
                    if (existingSessions.any { it.getString("teacherId") != teacherId }) {
                        errorMessage = "An open session for this course belongs to another teacher account and cannot be cancelled here."
                    } else {
                        existingSessionIds = existingSessions.map { doc -> doc.id }
                    }
                } catch (e: Exception) {
                    val failure = e as? SessionOperationFailure
                        ?: SessionOperationFailure("Existing session query", e)
                    errorMessage = displayOperationFailure(failure)
                }
                try {
                    savedLocation = findSavedClassroomLocation(course, teacherId)
                } catch (e: Exception) {
                    Log.e(TAG, "Could not load the saved classroom location.", e)
                    locationLoadFailed = true
                    if (errorMessage == null) {
                        errorMessage = "Could not load the saved classroom location: ${e.localizedMessage ?: "unknown error"}"
                    }
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    selectedCourse = course,
                    savedClassroomLocation = savedLocation,
                    instructorLatitude = savedLocation?.latitude ?: 0.0,
                    instructorLongitude = savedLocation?.longitude ?: 0.0,
                    gpsAccuracyMeters = null,
                    gpsFixTimeMillis = null,
                    isGpsAcquired = savedLocation != null,
                    isLocating = false,
                    classroomLocationLoadFailed = locationLoadFailed,
                    gpsErrorMessage = null,
                    roomName = savedLocation?.roomName.orEmpty(),
                    roomLengthText = savedLocation?.lengthMeters?.toString() ?: it.roomLengthText,
                    roomWidthText = savedLocation?.widthMeters?.toString() ?: it.roomWidthText,
                    existingSessionIds = existingSessionIds,
                    errorMessage = errorMessage
                )
            }
        }
    }

    private suspend fun findSavedClassroomLocation(
        course: Course,
        teacherId: String
    ): SavedClassroomLocation? {
        val courseIdentifiers = setOf(course.id.trim().lowercase(), course.code.trim().lowercase())
        return FirebaseFirestore.getInstance().collection("sessions")
            .whereEqualTo("teacherId", teacherId)
            .get().await().documents
            .filter { doc ->
                listOf(doc.getString("courseId"), doc.getString("courseCode"))
                    .filterNotNull()
                    .any { it.trim().lowercase() in courseIdentifiers }
            }
            .mapNotNull { doc ->
                val latitude = doc.getDouble("roomLatitude") ?: return@mapNotNull null
                val longitude = doc.getDouble("roomLongitude") ?: return@mapNotNull null
                val lengthMeters = doc.getDouble("roomLengthMeters") ?: return@mapNotNull null
                val widthMeters = doc.getDouble("roomWidthMeters") ?: return@mapNotNull null
                if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 ||
                    lengthMeters <= 0.0 || widthMeters <= 0.0
                ) {
                    return@mapNotNull null
                }
                val location = SavedClassroomLocation(
                    latitude = latitude,
                    longitude = longitude,
                    roomName = doc.getString("roomName") ?: doc.getString("room").orEmpty(),
                    lengthMeters = lengthMeters,
                    widthMeters = widthMeters,
                    bearingDegrees = doc.getDouble("roomBearingDegrees") ?: ROOM_BEARING_DEGREES,
                    marginMeters = doc.getDouble("roomMarginMeters") ?: 1.0,
                    maxAccuracyMeters = doc.getDouble("roomMaxAccuracyMeters") ?: 20.0
                )
                val savedAt = doc.getTimestamp("createdAt")?.seconds
                    ?: doc.getTimestamp("startAt")?.seconds
                    ?: 0L
                savedAt to location
            }
            .maxByOrNull { it.first }
            ?.second
    }

    private suspend fun findOpenSessions(
        course: Course,
        verifiedTeacher: VerifiedTeacherSession
    ): List<DocumentSnapshot> {
        val firestore = FirebaseFirestore.getInstance()
        val projectId = FirebaseApp.getInstance().options.projectId
        val courseIds = listOf(course.code, course.id).filter { it.isNotBlank() }.distinct()
        val documents = courseIds.flatMap { id ->
            val currentUser = FirebaseAuth.getInstance().currentUser
                ?: throw SessionOperationFailure(
                    "Authentication before existing session query",
                    IllegalStateException("No signed-in Firebase user.")
                )
            if (currentUser.uid != verifiedTeacher.uid || !currentUser.isEmailVerified) {
                throw SessionOperationFailure(
                    "Authentication before existing session query",
                    SecurityException("The authenticated teacher changed or is no longer verified.")
                )
            }
            val query = firestore.collection("sessions")
                .whereEqualTo("courseId", id)
                .whereEqualTo("active", true)
            Log.i(
                TAG,
                "Existing-session query context: projectId=$projectId, uid=${currentUser.uid}, " +
                    "email=${currentUser.email}, emailVerified=${currentUser.isEmailVerified}, " +
                    "refreshedToken.email_verified=${verifiedTeacher.tokenEmailVerified}, " +
                    "collection=sessions, filters=[courseId==$id, active==true], source=SERVER"
            )
            try {
                query.get(Source.SERVER).await().documents
            } catch (e: Exception) {
                throw SessionOperationFailure(
                    "Existing session query sessions where courseId==$id and active==true",
                    e
                )
            }
        }.distinctBy { it.id }
        val now = System.currentTimeMillis()
        val expiredCandidates = documents.filter { doc ->
            doc.getBoolean("cancelled") != true &&
                doc.getBoolean("paused") != true &&
                (doc.getTimestamp("endAt")?.toDate()?.time ?: 0L) <= now
        }
        val expired = expiredCandidates.filter { it.getString("teacherId") == verifiedTeacher.uid }
        val expiredOwnedByOthers = expiredCandidates.filter { it.getString("teacherId") != verifiedTeacher.uid }
        if (expiredOwnedByOthers.isNotEmpty()) {
            Log.i(
                TAG,
                "Skipping expired session updates not owned by uid=${verifiedTeacher.uid}: " +
                    expiredOwnedByOthers.joinToString { "${it.id}:teacherId=${it.getString("teacherId")}" }
            )
        }
        if (expired.isNotEmpty()) {
            val batch = firestore.batch()
            expired.forEach { doc ->
                batch.update(doc.reference, mapOf("active" to false, "paused" to false))
            }
            try {
                batch.commit().await()
            } catch (e: Exception) {
                val sessionIds = expired.joinToString { it.id }
                throw SessionOperationFailure(
                    "Expired-session cleanup batch update sessions/[$sessionIds]",
                    e
                )
            }
        }
        return documents.filter { doc ->
            doc.getBoolean("cancelled") != true &&
                (doc.getBoolean("paused") == true ||
                    (doc.getTimestamp("endAt")?.toDate()?.time ?: 0L) > now)
        }
    }

    fun onLocating() {
        _uiState.update {
            it.copy(
                isLocating = true,
                gpsErrorMessage = null,
                isGpsAcquired = it.savedClassroomLocation != null,
                gpsAccuracyMeters = if (it.savedClassroomLocation == null) null else it.gpsAccuracyMeters,
                gpsFixTimeMillis = if (it.savedClassroomLocation == null) null else it.gpsFixTimeMillis
            )
        }
    }

    /** The instructor's current position becomes the center of the attendance zone. */
    fun updateInstructorGps(
        lat: Double,
        lng: Double,
        accuracyMeters: Float,
        fixTimeMillis: Long = System.currentTimeMillis()
    ) {
        val fixAgeMillis = System.currentTimeMillis() - fixTimeMillis
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0 ||
            !isAcceptableRoomLocationAccuracy(accuracyMeters) ||
            fixAgeMillis !in 0L..30_000L
        ) {
            onLocationFailed(
                "The GPS fix must be recent (within 30 seconds), have valid coordinates, and accuracy of ${ROOM_MAX_ACCURACY_METERS.toInt()}m or better. Retry acquisition."
            )
            return
        }
        _uiState.update {
            it.copy(
                savedClassroomLocation = null,
                instructorLatitude = lat,
                instructorLongitude = lng,
                gpsAccuracyMeters = accuracyMeters,
                gpsFixTimeMillis = fixTimeMillis,
                isGpsAcquired = true,
                isLocating = false,
                gpsErrorMessage = null
            )
        }
    }

    fun onLocationFailed(message: String? = null) {
        _uiState.update {
            it.copy(
                isLocating = false,
                gpsErrorMessage = message ?: it.gpsErrorMessage
            )
        }
    }

    fun setDuration(minutes: Int) {
        _uiState.update { it.copy(durationMinutes = minutes) }
    }

    fun setRoomName(name: String) {
        if (name.length <= 40) {
            _uiState.update { it.copy(roomName = name) }
        }
    }

    fun setRoomLengthText(value: String) {
        _uiState.update { it.copy(roomLengthText = value) }
    }

    fun setRoomWidthText(value: String) {
        _uiState.update { it.copy(roomWidthText = value) }
    }

    fun toggleQrBackup(enabled: Boolean) {
        _uiState.update { it.copy(isQrBackupEnabled = enabled) }
    }

    fun resetCreatedState() {
        _uiState.update {
            it.copy(
                isSessionCreated = false,
                createdSessionId = null,
                isLoading = false
            )
        }
    }

    fun createSession() {
        val state = _uiState.value
        if (state.isLoading || state.isSessionCreated) return

        val course = state.selectedCourse ?: return
        if (!state.isGpsAcquired) {
            _uiState.update {
                it.copy(errorMessage = "Your position is not ready yet. Tap \"Update my position\" and wait for it.")
            }
            return
        }
        if (state.roomName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Room name is required.") }
            return
        }
        val roomLength = state.roomLengthText.toDoubleOrNull()
        val roomWidth = state.roomWidthText.toDoubleOrNull()
        if (roomLength == null || roomLength <= 0 || roomWidth == null || roomWidth <= 0) {
            _uiState.update { it.copy(errorMessage = "Room length and width must be positive numbers.") }
            return
        }
        val gpsFixAge = state.gpsFixTimeMillis?.let { System.currentTimeMillis() - it }
        if (state.savedClassroomLocation == null &&
            (state.gpsAccuracyMeters == null ||
                !isAcceptableRoomLocationAccuracy(state.gpsAccuracyMeters) ||
                gpsFixAge == null || gpsFixAge !in 0L..30_000L)
        ) {
            _uiState.update {
                it.copy(
                    errorMessage = "A new classroom center requires a GPS fix accurate to ${ROOM_MAX_ACCURACY_METERS.toInt()}m or better."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            sessionCreationMutex.withLock {
                try {
                    val verifiedTeacher = requireVerifiedTeacherSession()
                    val teacherId = verifiedTeacher.uid

                    val firestore = FirebaseFirestore.getInstance()
                    val stillOpen = try {
                        findOpenSessions(course, verifiedTeacher)
                    } catch (e: Exception) {
                        throw e as? SessionOperationFailure
                            ?: SessionOperationFailure("Existing session query", e)
                    }
                    if (stillOpen.any { it.getString("teacherId") != teacherId }) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                existingSessionIds = emptyList(),
                                errorMessage = "An open session exists for this course under another teacher account. It must be cancelled from that account."
                            )
                        }
                        return@withLock
                    }
                    if (stillOpen.isNotEmpty()) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                existingSessionIds = stillOpen.map { doc -> doc.id },
                                errorMessage = "An active session already exists. Cancel it below before starting another."
                            )
                        }
                        return@withLock
                    }

                    val sessionRef = firestore.collection("sessions").document()
                    val sessionId = sessionRef.id
                    val startAt = Timestamp(Date(System.currentTimeMillis()))
                    val endAt = Timestamp(Date(System.currentTimeMillis() + state.durationMinutes * 60_000L))
                    val roomId = UUID.randomUUID().toString()
                    val sessionData = hashMapOf<String, Any>(
                        "courseId" to course.code,
                        "courseCode" to course.code,
                        "courseTitle" to course.name,
                        "teacherId" to teacherId,
                        "roomId" to roomId,
                        "roomName" to state.roomName.trim(),
                        "room" to state.roomName.trim(),
                        "startAt" to startAt,
                        "endAt" to endAt,
                        "active" to true,
                        "paused" to false,
                        "cancelled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "roomLatitude" to state.instructorLatitude,
                        "roomLongitude" to state.instructorLongitude,
                        "roomLengthMeters" to roomLength,
                        "roomWidthMeters" to roomWidth,
                        "roomBearingDegrees" to (state.savedClassroomLocation?.bearingDegrees ?: ROOM_BEARING_DEGREES),
                        "roomMarginMeters" to (state.savedClassroomLocation?.marginMeters ?: ROOM_MARGIN_METERS),
                        "roomMaxAccuracyMeters" to ROOM_MAX_ACCURACY_METERS
                    )
                    val token = UUID.randomUUID().toString()
                    val batch = firestore.batch()
                    batch.set(sessionRef, sessionData)
                    batch.set(
                        firestore.collection("sessionTokens").document(sessionId),
                        mapOf("token" to token, "updatedAt" to FieldValue.serverTimestamp())
                    )
                    try {
                        batch.commit().await()
                    } catch (e: Exception) {
                        throw SessionOperationFailure(
                            "Session batch commit sessions/$sessionId and sessionTokens/$sessionId " +
                                "(sessionTokens authorization is evaluated in this atomic batch)",
                            e
                        )
                    }

                    Log.d(TAG, "Created session $sessionId in Firestore.")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSessionCreated = true,
                            createdSessionId = sessionId
                        )
                    }
                } catch (e: Exception) {
                    val message = displayOperationFailure(e)
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
            }
        }
    }

    fun cancelExistingSessions() {
        val sessionIds = _uiState.value.existingSessionIds
        if (sessionIds.isEmpty() || _uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null
                )
            }
            try {
                val firestore = FirebaseFirestore.getInstance()
                val teacherId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                val teacherProfile = teacherAuthRepository.getTeacherProfile(teacherId).getOrElse { throw it }
                if (!TeacherAuthRepository.isTeacherProfile(teacherProfile)) {
                    throw SecurityException("This account is not authorized as a teacher.")
                }
                val sessions = sessionIds.map { sessionId ->
                    val session = firestore.collection("sessions").document(sessionId)
                        .get(Source.SERVER).await()
                    if (!session.exists() || session.getString("teacherId") != teacherId) {
                        throw SecurityException("You are not authorized to cancel session $sessionId.")
                    }
                    session.reference
                }
                val batch = firestore.batch()
                sessions.forEach { sessionRef ->
                    batch.update(
                        sessionRef,
                        mapOf(
                            "active" to false,
                            "paused" to false,
                            "cancelled" to true,
                            "cancelledAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        existingSessionIds = emptyList(),
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed cancelling the existing attendance session.", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Could not cancel the existing session: ${e.localizedMessage ?: "unknown error"}"
                    )
                }
            }
        }
    }
}