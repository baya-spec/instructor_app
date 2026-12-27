package com.example.du_attendace_system.ui.screens.courses

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.repository.CourseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CoursesUiState(
    val courses: List<Course> = emptyList(),
    val filteredCourses: List<Course> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class CoursesViewModel(
    private val courseRepository: CourseRepository = CourseRepository()
) : ViewModel() {

    private companion object {
        const val TAG = "MyCoursesFlow"
    }

    private val _uiState = MutableStateFlow(CoursesUiState())
    val uiState: StateFlow<CoursesUiState> = _uiState.asStateFlow()

    init {
        fetchCourses()
    }

    fun fetchCourses() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val currentInstructorId = FirebaseAuthManager.getCurrentUser()?.uid ?: ""
            Log.d(TAG, "CoursesViewModel fetching courses for Instructor ID: '$currentInstructorId'")

            when (val result = courseRepository.getAssignedCourses(currentInstructorId)) {
                is NetworkResult.Success -> {
                    val courses = result.data
                    Log.d(TAG, "CoursesViewModel successfully loaded ${courses.size} courses for Instructor ID '$currentInstructorId'")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            courses = courses,
                            filteredCourses = filterCourses(courses, it.searchQuery)
                        )
                    }
                }
                is NetworkResult.Error -> {
                    Log.d(TAG, "CoursesViewModel error loading courses: ${result.message}")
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

    fun onSearchQueryChanged(query: String) {
        _uiState.update {
            it.copy(
                searchQuery = query,
                filteredCourses = filterCourses(it.courses, query)
            )
        }
    }

    private fun filterCourses(courses: List<Course>, query: String): List<Course> {
        if (query.isBlank()) return courses
        return courses.filter {
            it.code.contains(query, ignoreCase = true) ||
            it.name.contains(query, ignoreCase = true) ||
            it.buildingRoom.contains(query, ignoreCase = true)
        }
    }
}
