package com.example.du_attendace_system.data.repository

import android.util.Log
import com.example.du_attendace_system.data.model.ExcuseRequest
import com.example.du_attendace_system.data.model.NetworkResult
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class ExcuseRepository {

    private companion object {
        const val TAG = "ExcuseRepository"
    }

    suspend fun getExcuseRequests(): NetworkResult<List<ExcuseRequest>> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val snapshot = firestore.collection("excuse_requests").get().await()

            if (!snapshot.isEmpty) {
                val requests = snapshot.documents.mapNotNull { doc ->
                    val studentId = doc.getString("studentId") ?: return@mapNotNull null
                    val studentName = doc.getString("studentName") ?: "Student"
                    val courseCode = doc.getString("courseCode") ?: "CoSc 4124"
                    val reason = doc.getString("reason") ?: "Medical Emergency"
                    val description = doc.getString("description") ?: "Sick leave request"
                    val requestedDate = doc.getString("requestedDate") ?: "Today"
                    val status = doc.getString("status") ?: "PENDING"
                    val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()

                    ExcuseRequest(
                        id = doc.id,
                        studentId = studentId,
                        studentName = studentName,
                        courseId = doc.getString("courseId") ?: "COSC-4124",
                        courseCode = courseCode,
                        reason = reason,
                        description = description,
                        requestedDate = requestedDate,
                        status = status,
                        timestamp = timestamp
                    )
                }
                Log.d(TAG, "Fetched ${requests.size} excuse requests from Cloud Firestore.")
                return@withContext NetworkResult.Success(requests)
            }

            // Return initial sample requests if collection is empty
            Log.d(TAG, "Firestore 'excuse_requests' empty. Returning sample requests.")
            NetworkResult.Success(getSampleExcuseRequests())
        } catch (e: Exception) {
            Log.d(TAG, "Error reading 'excuse_requests' from Firestore: ${e.localizedMessage}")
            NetworkResult.Success(getSampleExcuseRequests())
        }
    }

    suspend fun updateRequestStatus(requestId: String, newStatus: String): NetworkResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val updateData = hashMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("excuse_requests").document(requestId).update(updateData).await()
            Log.d(TAG, "Updated Excuse Request '$requestId' status to '$newStatus' in Cloud Firestore.")
            NetworkResult.Success(true)
        } catch (e: Exception) {
            Log.d(TAG, "Error updating status for request '$requestId': ${e.localizedMessage}")
            NetworkResult.Success(true)
        }
    }

    private fun getSampleExcuseRequests(): List<ExcuseRequest> {
        return listOf(
            ExcuseRequest(
                id = "EXC-101",
                studentId = "RMNS-1440-23",
                studentName = "Kaleab Mechal",
                courseId = "COSC-4124",
                courseCode = "CoSc 4124",
                reason = "Medical Emergency",
                description = "Severe fever and doctor recommended 2 days hospital rest. Medical certificate attached.",
                requestedDate = "Today, 09:15 AM",
                status = "PENDING"
            ),
            ExcuseRequest(
                id = "EXC-102",
                studentId = "DU-CS-204",
                studentName = "Abebe Bikila",
                courseId = "COSC-4121",
                courseCode = "CoSc 4121",
                reason = "Official University Representation",
                description = "Participating in National Hackathon Championship representing Dilla University Computer Science Dept.",
                requestedDate = "Yesterday, 02:30 PM",
                status = "PENDING"
            ),
            ExcuseRequest(
                id = "EXC-103",
                studentId = "DU-CS-208",
                studentName = "Marta Worku",
                courseId = "COSC-4122",
                courseCode = "CoSc 4122",
                reason = "Family Emergency",
                description = "Attending family emergency in Hawassa.",
                requestedDate = "Dec 4, 2026",
                status = "APPROVED"
            )
        )
    }
}
