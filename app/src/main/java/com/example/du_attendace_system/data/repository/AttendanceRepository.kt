package com.example.du_attendace_system.data.repository

import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.model.StudentCheckIn
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AttendanceRepository {

    suspend fun getLiveCheckIns(sessionId: String): NetworkResult<List<StudentCheckIn>> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val snapshot = firestore.collection("attendance")
                .whereEqualTo("sessionId", sessionId)
                .get().await()
            val checkIns = snapshot.documents.mapNotNull { doc ->
                val name = doc.getString("studentName") ?: return@mapNotNull null
                val id = doc.getString("studentId") ?: doc.getString("studentUid") ?: "N/A"
                val time = doc.getTimestamp("markedAt")?.toDate()?.toString() ?: "Just Now"
                val method = doc.getString("authMethod") ?: "GPS_GEOFENCE"
                val status = doc.getString("status") ?: "PRESENT"
                StudentCheckIn(id, name, time, method, status)
            }
            NetworkResult.Success(checkIns)
        } catch (e: Exception) {
            NetworkResult.Error("Could not load attendance: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    suspend fun overrideAttendance(
        sessionId: String,
        studentId: String,
        newStatus: String
    ): NetworkResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val snapshot = firestore.collection("attendance")
                .whereEqualTo("sessionId", sessionId)
                .whereEqualTo("studentId", studentId)
                .get().await()
            val matchingDocuments = if (snapshot.isEmpty) {
                firestore.collection("attendance")
                    .whereEqualTo("sessionId", sessionId)
                    .whereEqualTo("studentUid", studentId)
                    .get().await().documents
            } else {
                snapshot.documents
            }
            if (matchingDocuments.isEmpty()) {
                return@withContext NetworkResult.Error("No attendance record found for this student in the session.")
            }
            for (doc in matchingDocuments) {
                doc.reference.update("status", newStatus, "authMethod", "MANUAL_OVERRIDE").await()
            }
            NetworkResult.Success(true)
        } catch (e: Exception) {
            NetworkResult.Error("Could not update attendance: ${e.localizedMessage ?: "unknown error"}")
        }
    }
}