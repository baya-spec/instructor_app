package com.example.du_attendace_system.ui.screens.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.du_attendace_system.data.datasource.CourseCatalogDataSource
import com.example.du_attendace_system.data.model.Course
import com.example.du_attendace_system.data.model.InstructorUser
import com.example.du_attendace_system.data.model.NetworkResult
import com.example.du_attendace_system.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AvailableCourseItem(
    val course: Course,
    val isSelected: Boolean = false
)

data class RegisterUiState(
    val nameInput: String = "",
    val emailInput: String = "",
    val employeeIdInput: String = "",
    val departmentInput: String = "Computer Science",
    val passwordInput: String = "",
    val confirmPasswordInput: String = "",
    val selectedYear: String = "Year IV",
    val selectedSemester: String = "Semester I",
    val allCourses: List<AvailableCourseItem> = emptyList(),
    val filteredCourses: List<AvailableCourseItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isRegistered: Boolean = false,
    val user: InstructorUser? = null
)

class RegisterViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    init {
        loadAvailableCourses()
    }

    private fun loadAvailableCourses() {
        val catalog = CourseCatalogDataSource.officialCourseCatalog
        val courseItems = catalog.map { course ->
            AvailableCourseItem(course = course, isSelected = false)
        }
        _uiState.update { state ->
            state.copy(
                allCourses = courseItems,
                filteredCourses = filterCourses(courseItems, state.selectedYear, state.selectedSemester)
            )
        }
    }

    fun selectYear(year: String) {
        _uiState.update { state ->
            val updatedFiltered = filterCourses(state.allCourses, year, state.selectedSemester)
            state.copy(selectedYear = year, filteredCourses = updatedFiltered, errorMessage = null)
        }
    }

    fun selectSemester(semester: String) {
        _uiState.update { state ->
            val updatedFiltered = filterCourses(state.allCourses, state.selectedYear, semester)
            state.copy(selectedSemester = semester, filteredCourses = updatedFiltered, errorMessage = null)
        }
    }

    private fun filterCourses(
        courses: List<AvailableCourseItem>,
        year: String,
        semester: String
    ): List<AvailableCourseItem> {
        return courses.filter { item ->
            item.course.classYear.equals(year, ignoreCase = true) &&
            item.course.semester.equals(semester, ignoreCase = true)
        }
    }

    fun onNameChanged(name: String) {
        _uiState.update { it.copy(nameInput = name, errorMessage = null) }
    }

    fun onEmailChanged(email: String) {
        _uiState.update { it.copy(emailInput = email, errorMessage = null) }
    }

    fun onEmployeeIdChanged(empId: String) {
        _uiState.update { it.copy(employeeIdInput = empId, errorMessage = null) }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(passwordInput = password, errorMessage = null) }
    }

    fun onConfirmPasswordChanged(confirmPassword: String) {
        _uiState.update { it.copy(confirmPasswordInput = confirmPassword, errorMessage = null) }
    }

    fun toggleCourseSelection(courseId: String) {
        _uiState.update { state ->
            val updatedAll = state.allCourses.map { item ->
                if (item.course.id == courseId) {
                    item.copy(isSelected = !item.isSelected)
                } else {
                    item
                }
            }
            val updatedFiltered = filterCourses(updatedAll, state.selectedYear, state.selectedSemester)
            state.copy(allCourses = updatedAll, filteredCourses = updatedFiltered, errorMessage = null)
        }
    }

    fun register() {
        val state = _uiState.value

        if (state.nameInput.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your full name.") }
            return
        }
        if (state.emailInput.isBlank() || !state.emailInput.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid email address.") }
            return
        }
        if (state.employeeIdInput.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your Faculty / Employee ID.") }
            return
        }
        if (state.passwordInput.length < 6) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters.") }
            return
        }
        if (state.passwordInput != state.confirmPasswordInput) {
            _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
            return
        }

        val selectedCourseCodes = state.allCourses
            .filter { it.isSelected }
            .map { it.course.code }

        if (selectedCourseCodes.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please check/select at least one course you teach.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            when (val result = authRepository.register(
                name = state.nameInput,
                email = state.emailInput,
                employeeId = state.employeeIdInput,
                password = state.passwordInput,
                selectedCourseCodes = selectedCourseCodes
            )) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRegistered = true,
                            user = result.data.instructor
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
}
