package com.example.du_attendace_system.ui.screens.teacherauth

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.du_attendace_system.R
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthError

@Composable
fun teacherAuthErrorText(error: TeacherAuthError): String {
    return when (error) {
        TeacherAuthError.EMAIL_IN_USE -> stringResource(R.string.error_email_in_use)
        TeacherAuthError.INVALID_EMAIL -> stringResource(R.string.error_email_invalid)
        TeacherAuthError.WEAK_PASSWORD -> stringResource(R.string.error_weak_password)
        TeacherAuthError.WRONG_CREDENTIALS -> stringResource(R.string.error_wrong_credentials)
        TeacherAuthError.NOT_ALLOWED -> stringResource(R.string.error_not_allowed)
        TeacherAuthError.TOO_MANY_ATTEMPTS -> stringResource(R.string.error_too_many_attempts)
        TeacherAuthError.NETWORK -> stringResource(R.string.error_network)
        TeacherAuthError.RESEND_WAIT -> stringResource(R.string.error_resend_wait)
        TeacherAuthError.GOOGLE_NO_ACCOUNT -> stringResource(R.string.error_google_no_account)
        TeacherAuthError.GOOGLE_FAILED -> stringResource(R.string.error_google_sign_in_failed)
        TeacherAuthError.CANCELLED -> stringResource(R.string.error_sign_in_cancelled)
        TeacherAuthError.GENERIC -> stringResource(R.string.error_generic)
        TeacherAuthError.NO_TEACHER_ACCOUNT -> stringResource(R.string.error_no_teacher_account)
    }
}
