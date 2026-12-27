package com.example.du_attendace_system.ui.screens.teacherauth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Patterns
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.R
import com.example.du_attendace_system.data.auth.GoogleSignInHelper
import com.example.du_attendace_system.data.model.PendingCourse
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthError
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthViewModel
import com.example.du_attendace_system.ui.viewmodel.TeacherRoute
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** At least 8 characters with a digit, a capital letter, a lowercase letter and a special character. */
private fun isStrongPassword(p: String): Boolean =
    p.length >= 8 &&
            p.any { it.isDigit() } &&
            p.any { it.isUpperCase() } &&
            p.any { it.isLowerCase() } &&
            p.any { !it.isLetterOrDigit() }

private data class CourseDraft(
    val code: String = "",
    val title: String = "",
    val semester: String = "Semester I",
    val academicYear: String = ""
)

@Composable
fun SignUpScreen(
    viewModel: TeacherAuthViewModel,
    onVerificationSent: () -> Unit,
    onProfileSaved: () -> Unit,
    onNavigateToSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draft by viewModel.googleProfileDraft.collectAsState()

    val isGoogle = draft != null
    var fullName by remember(draft) { mutableStateOf(draft?.fullName.orEmpty()) }
    var email by remember(draft) { mutableStateOf(draft?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var college by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var employeeId by remember { mutableStateOf("") }
    var courses by remember { mutableStateOf(listOf(CourseDraft())) }

    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorCode by remember { mutableStateOf<TeacherAuthError?>(null) }

    val errorFullNameRequired = stringResource(R.string.error_full_name_required)
    val errorEmailRequired = stringResource(R.string.error_email_required)
    val errorEmailInvalid = stringResource(R.string.error_email_invalid)
    val errorPasswordRequired = stringResource(R.string.error_password_required)
    val errorPasswordShort = stringResource(R.string.error_password_short)
    val errorPasswordMismatch = stringResource(R.string.error_password_mismatch)
    val errorCollegeRequired = stringResource(R.string.error_college_required)
    val errorDepartmentRequired = stringResource(R.string.error_department_required)
    val errorEmployeeIdRequired = stringResource(R.string.error_employee_id_required)
    val errorAtLeastOneCourse = stringResource(R.string.error_at_least_one_course)
    val errorCodeRequired = stringResource(R.string.error_course_code_required)
    val errorTitleRequired = stringResource(R.string.error_course_title_required)
    val errorYearRequired = stringResource(R.string.error_academic_year_required)

    fun isValid(): Boolean {
        if (fullName.isBlank()) return false
        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) return false
        if (!isGoogle) {
            if (!isStrongPassword(password)) return false
            if (password != confirmPassword) return false
        }
        if (college.isBlank()) return false
        if (department.isBlank()) return false
        if (employeeId.isBlank()) return false
        if (courses.isEmpty()) return false
        return courses.all { it.code.isNotBlank() && it.title.isNotBlank() && it.academicYear.isNotBlank() }
    }

    fun submit() {
        errorCode = null
        errorMessage = when {
            fullName.isBlank() -> errorFullNameRequired
            email.isBlank() -> errorEmailRequired
            !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> errorEmailInvalid
            !isGoogle && password.isEmpty() -> errorPasswordRequired
            !isGoogle && !isStrongPassword(password) -> errorPasswordShort
            !isGoogle && password != confirmPassword -> errorPasswordMismatch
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

        val pendingCourses = courses.map { PendingCourse(it.code.trim(), it.title.trim(), it.semester, it.academicYear.trim()) }

        isLoading = true
        if (isGoogle) {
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
        } else {
            viewModel.registerEmail(
                fullName = fullName,
                email = email,
                password = password,
                college = college,
                department = department,
                employeeId = employeeId,
                pendingCourses = pendingCourses,
                onVerificationSent = {
                    isLoading = false
                    onVerificationSent()
                },
                onError = { code ->
                    isLoading = false
                    errorCode = code
                }
            )
        }
    }

    TeacherAuthScaffold(title = stringResource(R.string.teacher_sign_up_title)) {
        // Google sign-up button only when not already in Google flow
        if (!isGoogle) {
            androidx.compose.material3.Button(
                onClick = {
                    errorCode = null
                    val activity = context.findActivity()
                    if (activity == null) {
                        errorCode = TeacherAuthError.GOOGLE_FAILED
                        return@Button
                    }
                    isGoogleLoading = true
                    scope.launch {
                        val result = GoogleSignInHelper(context).requestGoogleIdToken(activity)
                        result.onSuccess { google ->
                            viewModel.signInWithGoogle(
                                idToken = google.idToken,
                                onNeedsProfile = { name, mail ->
                                    isGoogleLoading = false
                                    fullName = name
                                    email = mail
                                },
                                onReady = { route ->
                                    isGoogleLoading = false
                                    onProfileSaved()
                                },
                                onError = { code ->
                                    isGoogleLoading = false
                                    errorCode = code
                                }
                            )
                        }.onFailure { e ->
                            isGoogleLoading = false
                            errorCode = TeacherAuthViewModel.googleError(e)
                        }
                    }
                },
                enabled = !isGoogleLoading && !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("teacher_google_sign_up"),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            ) {
                if (isGoogleLoading) {
                    androidx.compose.material3.CircularProgressIndicator(
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.continue_with_google),
                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            androidx.compose.material3.HorizontalDivider()
            Text(
                text = stringResource(R.string.or_divider),
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            Text(
                text = stringResource(R.string.already_have_account_sign_in),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        TeacherInlineError(errorCode?.let { teacherAuthErrorText(it) } ?: errorMessage)
        Spacer(modifier = Modifier.height(8.dp))

        TeacherAuthField(
            value = fullName,
            onValueChange = { fullName = it },
            label = stringResource(R.string.full_name_label),
            leadingIcon = Icons.Default.Person,
            readOnly = isGoogle,
            enabled = !isGoogle
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherAuthField(
            value = email,
            onValueChange = { email = it },
            label = stringResource(R.string.email_label),
            leadingIcon = Icons.Default.Email,
            readOnly = isGoogle,
            enabled = !isGoogle
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (!isGoogle) {
            TeacherAuthField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(R.string.password_label),
                leadingIcon = Icons.Default.Lock
            )
            Text(
                text = stringResource(R.string.password_rules_hint),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            TeacherAuthField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = stringResource(R.string.confirm_password_label),
                leadingIcon = Icons.Default.Lock
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        TeacherAuthField(
            value = college,
            onValueChange = { college = it },
            label = stringResource(R.string.college_label),
            leadingIcon = Icons.Default.School
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherAuthField(
            value = department,
            onValueChange = { department = it },
            label = stringResource(R.string.department_label),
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

        Text(
            text = stringResource(R.string.courses_you_teach),
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            color = androidx.compose.material3.MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))

        courses.forEachIndexed { index, course ->
            androidx.compose.material3.Card(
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
            onClick = { courses = courses + CourseDraft() },
            modifier = Modifier.fillMaxWidth()
        ) {
            androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.add_another_course))
        }

        Spacer(modifier = Modifier.height(12.dp))

        TeacherPrimaryButton(
            text = stringResource(R.string.create_account),
            loading = isLoading,
            enabled = isValid(),
            onClick = { submit() }
        )

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onNavigateToSignIn,
            enabled = !isLoading && !isGoogleLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.sign_in))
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