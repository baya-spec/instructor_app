package com.example.du_attendace_system.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.auth.UserSessionManager
import com.example.du_attendace_system.data.model.InstructorUser
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val instructor: InstructorUser = UserSessionManager.getOrFallbackInstructor(),
    val isLoading: Boolean = false
)

class ProfileSettingsViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val profile = authRepository.fetchInstructorProfile()
            if (profile is NetworkResult.Success) {
                _uiState.update { it.copy(instructor = profile.data, isLoading = false) }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun logout() {
        authRepository.logout()
    }
}
