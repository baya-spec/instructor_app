package com.example.du_attendace_system.ui.screens.teacherauth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.R
import com.example.du_attendace_system.data.model.PendingCourse
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthError
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthViewModel

private data class CompleteCourseDraft(
    val code: String = "",
    val title: String = "",
    val semester: String = "Semester I",
    val academicYear: String = ""
)

@Composable
fun CompleteProfileScreen(
    viewModel: TeacherAuthViewModel,
    onProfileSaved: () -> Unit,
    onSignOut: () -> Unit
) {
    val draft by viewModel.googleProfileDraft.collectAsState()
    var fullName by remember(draft) { mutableStateOf(draft?.fullName.orEmpty()) }
    var email by remember(draft) { mutableStateOf(draft?.email.orEmpty()) }
    var college by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var employeeId by remember { mutableStateOf("") }
    var courses by remember { mutableStateOf(listOf(CompleteCourseDraft())) }

    var isLoading by remember { mutableStateOf(false) }
    var errorCode by remember { mutableStateOf<TeacherAuthError?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val errorCollegeRequired = stringResource(R.string.error_college_required)
    val errorDepartmentRequired = stringResource(R.string.error_department_required)
    val errorEmployeeIdRequired = stringResource(R.string.error_employee_id_required)
    val errorCodeRequired = stringResource(R.string.error_course_code_required)
    val errorTitleRequired = stringResource(R.string.error_course_title_required)
    val errorYearRequired = stringResource(R.string.error_academic_year_required)
    val errorAtLeastOneCourse = stringResource(R.string.error_at_least_one_course)

    fun isValid(): Boolean {
        if (college.isBlank() || department.isBlank() || employeeId.isBlank()) return false
        if (courses.isEmpty()) return false
        return courses.all { it.code.isNotBlank() && it.title.isNotBlank() && it.academicYear.isNotBlank() }
    }

    fun submit() {
        errorCode = null
        errorMessage = when {
            college.isBlank() -> errorCollegeRequired
            department.isBlank() -> errorDepartmentRequired
            employeeId.isBlank() -> errorEmployeeIdRequired
            courses.isEmpty() -> errorAtLeastOneCourse
            courses.any { it.code.isBlank() } -> errorCodeRequired
            courses.any { it.title.isBlank() } -> errorTitleRequired
            courses.any { it.academicYear.isBlank() } -> errorYearRequired
            else -> null
        }
        if (errorMessage != null) return

        val pendingCourses = courses.map {
            PendingCourse(it.code.trim(), it.title.trim(), it.semester, it.academicYear.trim())
        }
        isLoading = true
        viewModel.completeGoogleProfile(
            fullName = fullName,
            email = email,
            college = college,
            department = department,
            employeeId = employeeId,
            pendingCourses = pendingCourses,
            onSuccess = {
                isLoading = false
                onProfileSaved()
            },
            onError = { code ->
                isLoading = false
                errorCode = code
            }
        )
    }

    TeacherAuthScaffold(title = stringResource(R.string.complete_profile_title)) {
        TeacherInlineError(errorCode?.let { teacherAuthErrorText(it) } ?: errorMessage)
        Spacer(modifier = Modifier.height(8.dp))

        TeacherAuthField(
            value = fullName,
            onValueChange = { fullName = it },
            label = stringResource(R.string.full_name_label),
            leadingIcon = Icons.Default.Person,
            readOnly = true,
            enabled = false
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherAuthField(
            value = email,
            onValueChange = { email = it },
            label = stringResource(R.string.email_label),
            leadingIcon = Icons.Default.Email,
            readOnly = true,
            enabled = false
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherAuthField(
            value = college,
            onValueChange = { college = it },
            label = stringResource(R.string.college_label),
            leadingIcon = Icons.Default.School
        )
        Spacer(modifier = Modifier.height(12.dp))
        TeacherAuthField(
            value = employeeId,
            onValueChange = { employeeId = it },
            label = stringResource(R.string.employee_id_label),
            leadingIcon = Icons.Default.School
        )
        Spacer(modifier = Modifier.height(16.dp))

        TeacherAuthField(
            value = department,
            onValueChange = { department = it },
            label = stringResource(R.string.department_label),
            leadingIcon = Icons.Default.School
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.courses_you_teach),
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = androidx.compose.material3.MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))

        courses.forEachIndexed { index, course ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    TeacherAuthField(
                        value = course.code,
                        onValueChange = { v ->
                            courses = courses.toMutableList().also { it[index] = course.copy(code = v) }
                        },
                        label = stringResource(R.string.course_code_label)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TeacherAuthField(
                        value = course.title,
                        onValueChange = { v ->
                            courses = courses.toMutableList().also { it[index] = course.copy(title = v) }
                        },
                        label = stringResource(R.string.course_title_label)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SemesterDropdown(
                        value = course.semester,
                        onChange = { v ->
                            courses = courses.toMutableList().also { it[index] = course.copy(semester = v) }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TeacherAuthField(
                        value = course.academicYear,
                        onValueChange = { v ->
                            courses = courses.toMutableList().also { it[index] = course.copy(academicYear = v) }
                        },
                        label = stringResource(R.string.academic_year_label)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        TextButton(
            onClick = { courses = courses + CompleteCourseDraft() },
            modifier = Modifier.fillMaxWidth()
        ) {
            androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.add_another_course))
        }

        Spacer(modifier = Modifier.height(12.dp))

        TeacherPrimaryButton(
            text = stringResource(R.string.continue_button),
            loading = isLoading,
            enabled = isValid(),
            onClick = { submit() }
        )

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.sign_out))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SemesterDropdown(value: String, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(stringResource(R.string.semester_one), stringResource(R.string.semester_two))
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.semester_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        onChange(opt)
                        expanded = false
                    }
                )
            }
        }
    }
}
