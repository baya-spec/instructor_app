package com.example.du_attendace_system.ui.screens.excuse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.model.ExcuseRequest
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.repository.ExcuseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExcuseRequestsUiState(
    val requests: List<ExcuseRequest> = emptyList(),
    val filteredRequests: List<ExcuseRequest> = emptyList(),
    val selectedTab: String = "PENDING", // PENDING, APPROVED, REJECTED, ALL
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class ExcuseRequestsViewModel(
    private val excuseRepository: ExcuseRepository = ExcuseRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExcuseRequestsUiState())
    val uiState: StateFlow<ExcuseRequestsUiState> = _uiState.asStateFlow()

    init {
        loadRequests()
    }

    fun loadRequests() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = excuseRepository.getExcuseRequests()) {
                is NetworkResult.Success -> {
                    val requests = result.data
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            requests = requests,
                            filteredRequests = filterRequests(requests, state.selectedTab)
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
                NetworkResult.Loading -> {
                    _uiState.update { it.copy(isLoading = true) }
                }
            }
        }
    }

    fun selectTab(tab: String) {
        _uiState.update { state ->
            state.copy(
                selectedTab = tab,
                filteredRequests = filterRequests(state.requests, tab)
            )
        }
    }

    private fun filterRequests(requests: List<ExcuseRequest>, tab: String): List<ExcuseRequest> {
        if (tab.equals("ALL", ignoreCase = true)) return requests
        return requests.filter { it.status.equals(tab, ignoreCase = true) }
    }

    fun approveRequest(requestId: String) {
        viewModelScope.launch {
            excuseRepository.updateRequestStatus(requestId, "APPROVED")
            _uiState.update { state ->
                val updated = state.requests.map { req ->
                    if (req.id == requestId) req.copy(status = "APPROVED") else req
                }
                state.copy(
                    requests = updated,
                    filteredRequests = filterRequests(updated, state.selectedTab)
                )
            }
        }
    }

    fun rejectRequest(requestId: String) {
        viewModelScope.launch {
            excuseRepository.updateRequestStatus(requestId, "REJECTED")
            _uiState.update { state ->
                val updated = state.requests.map { req ->
                    if (req.id == requestId) req.copy(status = "REJECTED") else req
                }
                state.copy(
                    requests = updated,
                    filteredRequests = filterRequests(updated, state.selectedTab)
                )
            }
        }
    }
}
