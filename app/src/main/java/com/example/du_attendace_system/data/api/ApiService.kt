package com.example.du_attendace_system.data.api

import com.example.du_attendace_system.data.model.AttendanceOverrideRequest
import com.example.du_attendace_system.data.model.AttendanceSession
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.CreateSessionRequest
import com.example.du_attendace_system.data.model.HealthResponse
import com.example.du_attendace_system.data.model.InstructorUser
import com.example.du_attendace_system.data.model.LoginRequest
import com.example.du_attendace_system.data.model.LoginResponse
import com.example.du_attendace_system.data.model.RegisterRequest
import com.example.du_attendace_system.data.model.StudentCheckIn
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    @GET("health")
    suspend fun checkHealth(): Response<HealthResponse>

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @POST("auth/register")
    suspend fun register(
        @Body request: RegisterRequest
    ): Response<LoginResponse>

    @GET("auth/me")
    suspend fun getProfile(
        @Header("Authorization") token: String
    ): Response<InstructorUser>

    @GET("instructor/courses")
    suspend fun getAssignedCourses(
        @Header("Authorization") token: String
    ): Response<List<Course>>

    @POST("instructor/sessions")
    suspend fun createSession(
        @Header("Authorization") token: String,
        @Body request: CreateSessionRequest
    ): Response<AttendanceSession>

    @GET("instructor/sessions/{id}")
    suspend fun getSessionDetails(
        @Header("Authorization") token: String,
        @Path("id") sessionId: String
    ): Response<AttendanceSession>

    @POST("instructor/sessions/{id}/pause")
    suspend fun pauseSession(
        @Header("Authorization") token: String,
        @Path("id") sessionId: String
    ): Response<AttendanceSession>

    @POST("instructor/sessions/{id}/resume")
    suspend fun resumeSession(
        @Header("Authorization") token: String,
        @Path("id") sessionId: String
    ): Response<AttendanceSession>

    @POST("instructor/sessions/{id}/end")
    suspend fun endSession(
        @Header("Authorization") token: String,
        @Path("id") sessionId: String
    ): Response<AttendanceSession>

    @GET("instructor/sessions/{id}/live-checkins")
    suspend fun getLiveCheckIns(
        @Header("Authorization") token: String,
        @Path("id") sessionId: String
    ): Response<List<StudentCheckIn>>

    @POST("instructor/sessions/{id}/override")
    suspend fun overrideAttendance(
        @Header("Authorization") token: String,
        @Path("id") sessionId: String,
        @Body request: AttendanceOverrideRequest
    ): Response<Boolean>
}
