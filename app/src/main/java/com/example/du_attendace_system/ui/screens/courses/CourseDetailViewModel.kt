package com.example.du_attendace_system.ui.screens.courses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.datasource.CourseCatalogDataSource
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.repository.CourseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentRosterItem(
    val studentId: String,
    val studentName: String,
    val attendancePercentage: Int,
    val status: String
)

data class CourseDetailUiState(
    val course: Course? = null,
    val enrolledStudents: List<StudentRosterItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class CourseDetailViewModel(
    private val courseRepository: CourseRepository = CourseRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CourseDetailUiState())
    val uiState: StateFlow<CourseDetailUiState> = _uiState.asStateFlow()

    fun loadCourseDetails(courseId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val assignedCourses = when (val result = courseRepository.getAssignedCourses()) {
                is NetworkResult.Success -> result.data
                is NetworkResult.Error, NetworkResult.Loading -> emptyList()
            }
            val course = assignedCourses.firstOrNull {
                it.id.equals(courseId, ignoreCase = true) ||
                    it.code.equals(courseId, ignoreCase = true)
            } ?: CourseCatalogDataSource.findCourseByCodeOrId(courseId)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    course = course,
                    enrolledStudents = emptyList(),
                    errorMessage = if (course == null) "Course details are unavailable." else null
                )
            }
        }
    }
}
