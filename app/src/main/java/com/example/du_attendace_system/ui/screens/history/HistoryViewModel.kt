package com.example.du_attendace_system.ui.screens.history

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.model.AttendanceSession
import com.example.du_attendace_system.data.model.SessionStatus
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class HistoryUiState(
    val historySessions: List<AttendanceSession> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class HistoryViewModel : ViewModel() {

    private companion object {
        const val TAG = "HistoryReportsFlow"
    }

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        loadHistory()
    }

    fun loadHistory() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val userId = FirebaseAuthManager.getCurrentUser()?.uid ?: "GUEST"
            Log.d(TAG, "Loading attendance history for User ID: '$userId'")

            try {
                val firestore = FirebaseFirestore.getInstance()
                // Use default get() so cached offline data works
                val snapshot = firestore.collection("sessions")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .get()
                    .await()

                val realSessions = snapshot.documents.mapNotNull { doc ->
                    val id = doc.getString("id") ?: doc.id
                    val courseId = doc.getString("courseId") ?: "COSC-4124"
                    val courseCode = doc.getString("courseCode") ?: "CoSc 4124"
                    val courseName = doc.getString("courseTitle") ?: doc.getString("courseName") ?: "Computer Security"
                    val labName = doc.getString("roomName") ?: doc.getString("room")
                        ?: doc.getString("labName") ?: doc.getString("buildingRoom") ?: "Debecha lab"
                    val duration = (doc.getLong("durationMinutes") ?: 30L).toInt()
                    val presentCount = (doc.getLong("presentCount") ?: 18L).toInt()
                    val totalEnrolled = (doc.getLong("totalEnrolled") ?: 38L).toInt()
                    val statusStr = doc.getString("status") ?: "COMPLETED"
                    val status = if (doc.getBoolean("cancelled") == true) {
                        SessionStatus.CANCELLED
                    } else {
                        try { SessionStatus.valueOf(statusStr) } catch (e: Exception) { SessionStatus.COMPLETED }
                    }

                    AttendanceSession(
                        id = id,
                        courseId = courseId,
                        courseCode = courseCode,
                        courseName = courseName,
                        buildingRoom = labName,
                        startTime = "09:00 AM",
                        durationMinutes = duration,
                        remainingSeconds = 0,
                        presentCount = presentCount,
                        totalEnrolled = totalEnrolled,
                        status = status,
                        geofenceId = labName
                    )
                }

                Log.d(TAG, "Successfully loaded ${realSessions.size} real history sessions for User ID '$userId'")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        historySessions = realSessions
                    )
                }
            } catch (e: Exception) {
                Log.d(TAG, "Error loading history from Firestore: ${e.localizedMessage}")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Unable to load attendance history (${e.localizedMessage}). Tap to retry."
                    )
                }
            }
        }
    }
}
