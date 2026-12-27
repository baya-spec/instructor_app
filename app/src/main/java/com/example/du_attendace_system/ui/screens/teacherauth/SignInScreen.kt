package com.example.du_attendace_system.ui.screens.teacherauth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.R
import com.example.du_attendace_system.data.auth.GoogleSignInHelper
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthError
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthViewModel
import com.example.du_attendace_system.ui.viewmodel.TeacherRoute
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SignInScreen(
    viewModel: TeacherAuthViewModel,
    onRouted: (TeacherRoute) -> Unit,
    onNavigateToSignUp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorCode by remember { mutableStateOf<TeacherAuthError?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val errorEmailRequired = stringResource(R.string.error_email_required)
    val errorPasswordRequired = stringResource(R.string.error_password_required)
    val passwordResetSent = stringResource(R.string.password_reset_sent)

    fun submit() {
        errorCode = null
        errorMessage = when {
            email.isBlank() -> errorEmailRequired
            password.isEmpty() -> errorPasswordRequired
            else -> null
        }
        if (errorMessage != null) return
        isLoading = true
        viewModel.signInWithEmail(
            email = email,
            password = password,
            onRouted = { route ->
                isLoading = false
                onRouted(route)
            },
            onError = { code ->
                isLoading = false
                errorCode = code
            }
        )
    }

    TeacherAuthScaffold(title = stringResource(R.string.teacher_sign_in_title)) {
        Text(
            text = stringResource(R.string.new_teacher_create_account),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        TeacherInlineError(errorCode?.let { teacherAuthErrorText(it) } ?: errorMessage)
        if (infoMessage != null) {
            Text(
                text = infoMessage.orEmpty(),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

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
                            onNeedsProfile = { _, _ ->
                                isGoogleLoading = false
                                onRouted(TeacherRoute.COMPLETE_PROFILE)
                            },
                            onReady = { route ->
                                isGoogleLoading = false
                                onRouted(route)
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
                .testTag("teacher_google_sign_in"),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
        ) {
            if (isGoogleLoading) {
                CircularProgressIndicator(
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Text(
                    text = stringResource(R.string.continue_with_google),
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        HorizontalDivider()
        Text(
            text = stringResource(R.string.or_divider),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherAuthField(
            value = email,
            onValueChange = { email = it },
            label = stringResource(R.string.email_label),
            leadingIcon = Icons.Default.Email
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherAuthField(
            value = password,
            onValueChange = { password = it },
            label = stringResource(R.string.password_label),
            leadingIcon = Icons.Default.Lock
        )
        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = {
                if (email.isBlank()) {
                    errorCode = TeacherAuthError.INVALID_EMAIL
                } else {
                    viewModel.sendPasswordReset(email) { err ->
                        if (err == null) infoMessage = passwordResetSent
                        else errorCode = err
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.forgot_password))
        }

        Spacer(modifier = Modifier.height(8.dp))

        TeacherPrimaryButton(
            text = stringResource(R.string.sign_in),
            loading = isLoading,
            onClick = { submit() }
        )

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onNavigateToSignUp,
            enabled = !isLoading && !isGoogleLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.sign_up_with_email))
        }
    }
}