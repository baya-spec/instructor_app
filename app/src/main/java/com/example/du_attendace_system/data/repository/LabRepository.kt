package com.example.du_attendace_system.data.repository

import android.util.Log
import com.example.du_attendace_system.data.location.LabsData
import com.example.du_attendace_system.data.model.LabZone
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class LabRepository {

    private companion object {
        const val TAG = "LabRepository"
    }

    suspend fun getLabs(): List<LabZone> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val snapshot = firestore.collection("rooms").get().await()

            if (!snapshot.isEmpty) {
                val labsFromFirestore = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    val lat = doc.getDouble("latitude") ?: 6.4312069
                    val lng = doc.getDouble("longitude") ?: 38.2881649
                    val radius = (doc.getLong("radiusMeters") ?: 50L).toInt()
                    LabZone(
                        id = doc.id,
                        name = name,
                        latitude = lat,
                        longitude = lng,
                        radiusMeters = radius
                    )
                }
                if (labsFromFirestore.isNotEmpty()) {
                    Log.d(TAG, "Loaded ${labsFromFirestore.size} rooms from Cloud Firestore 'rooms' collection.")
                    return@withContext labsFromFirestore
                }
            }

            Log.d(TAG, "Firestore 'labs' collection empty or unpopulated. Returning LabsData fallback list.")
            LabsData.fallbackLabs
        } catch (e: Exception) {
            Log.d(TAG, "Error fetching labs from Firestore: ${e.localizedMessage}. Using fallback LabsData.")
            LabsData.fallbackLabs
        }
    }
}
