package com.example.du_attendace_system.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.api.NetworkConfig
import com.example.du_attendace_system.data.auth.UserSessionManager
import com.example.du_attendace_system.data.model.InstructorUser
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.repository.AuthRepository
import com.example.du_attendace_system.data.repository.CourseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val instructor: InstructorUser = UserSessionManager.getOrFallbackInstructor(),
    val assignedCoursesCount: Int = 0,
    val activeSessionsCount: Int = 0,
    val totalStudentsCount: Int = 0,
    val isBackendConnected: Boolean? = null,
    val healthCheckMessage: String? = null,
    val currentBaseUrl: String = NetworkConfig.baseUrl,
    val isConfigDialogVisible: Boolean = false,
    val isLoading: Boolean = false
)

class DashboardViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val courseRepository: CourseRepository = CourseRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboardData()
        checkBackendHealth()
    }

    fun loadDashboardData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            // Fetch profile & assigned courses
            when (val profileResult = authRepository.fetchInstructorProfile()) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(instructor = profileResult.data) }
                }
                else -> {}
            }

            when (val coursesResult = courseRepository.getAssignedCourses()) {
                is NetworkResult.Success -> {
                    val courses = coursesResult.data
                    val totalStudents = courses.sumOf { it.enrolledStudentsCount }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            assignedCoursesCount = courses.size,
                            totalStudentsCount = totalStudents
                        )
                    }
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun checkBackendHealth() {
        viewModelScope.launch {
            when (val healthResult = authRepository.checkHealth()) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBackendConnected = true,
                            healthCheckMessage = "Backend Connected: ${healthResult.data.message}"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBackendConnected = false,
                            healthCheckMessage = "Backend Offline (${healthResult.message})"
                        )
                    }
                }
                NetworkResult.Loading -> {}
            }
        }
    }

    fun showConfigDialog() {
        _uiState.update { it.copy(isConfigDialogVisible = true) }
    }

    fun hideConfigDialog() {
        _uiState.update { it.copy(isConfigDialogVisible = false) }
    }

    fun updateBaseUrl(newUrl: String) {
        NetworkConfig.updateBaseUrl(newUrl)
        _uiState.update {
            it.copy(
                currentBaseUrl = NetworkConfig.baseUrl,
                isConfigDialogVisible = false
            )
        }
        checkBackendHealth()
    }

    fun logout() {
        authRepository.logout()
    }
}
