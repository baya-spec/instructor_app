package com.example.du_attendace_system.data.repository

import android.util.Log
import com.example.du_attendace_system.data.model.Room
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class RoomRepository {

    private companion object {
        const val TAG = "RoomRepository"
    }

    suspend fun getRooms(): List<Room> = withContext(Dispatchers.IO) {
        try {
            val snapshot = FirebaseFirestore.getInstance().collection("rooms").get().await()
            snapshot.documents.map { doc ->
                Room(
                    id = doc.id,
                    name = doc.getString("name") ?: doc.id,
                    latitude = doc.getDouble("latitude"),
                    longitude = doc.getDouble("longitude"),
                    lengthMeters = doc.getDouble("lengthMeters"),
                    widthMeters = doc.getDouble("widthMeters"),
                    bearingDegrees = doc.getDouble("bearingDegrees")
                )
            }
        } catch (e: Exception) {
            Log.d(TAG, "Error reading rooms: ${e.localizedMessage}")
            emptyList()
        }
    }
}
