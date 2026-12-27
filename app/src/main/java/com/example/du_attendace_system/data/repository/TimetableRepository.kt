package com.example.du_attendace_system.data.repository

import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.model.TimetableEntry

class TimetableRepository {
    suspend fun getTimetable(): NetworkResult<List<TimetableEntry>> {
        return NetworkResult.Success(emptyList())
    }
}
