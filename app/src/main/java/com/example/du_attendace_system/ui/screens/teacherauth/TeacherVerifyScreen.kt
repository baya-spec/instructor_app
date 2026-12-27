package com.example.du_attendace_system.ui.screens.teacherauth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.ui.viewmodel.TeacherRoute
import com.example.du_attendace_system.R
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthError
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthViewModel

@Composable
fun TeacherVerifyScreen(
    viewModel: TeacherAuthViewModel,
    onRouted: (TeacherRoute) -> Unit,
    onUseDifferentEmail: () -> Unit
) {
    val notYetMessage = stringResource(R.string.verification_not_yet)
    val resentMessage = stringResource(R.string.verification_resent)
    val spamHint = stringResource(R.string.verify_spam_hint)
    val saveFailedMessage = stringResource(R.string.verification_save_failed)
    val email by viewModel.verificationEmail.collectAsState()
    val cooldown by viewModel.cooldownSeconds.collectAsState()
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorCode by remember { mutableStateOf<TeacherAuthError?>(null) }
    var isChecking by remember { mutableStateOf(false) }

    fun runCheck(showNotYetMessage: Boolean) {
        if (isChecking) return
        isChecking = true
        errorMessage = null
        errorCode = null
        viewModel.checkVerified(
            onVerified = { route ->
                isChecking = false
                onRouted(route)
            },
            onNotYet = {
                isChecking = false
                if (showNotYetMessage) errorMessage = notYetMessage
            },
            onVerificationFailed = { details ->
                isChecking = false
                errorMessage = details
            },
            onSaveFailed = { details ->
                isChecking = false
                errorMessage = "$saveFailedMessage\n$details"
            }
        )
    }

            TeacherAuthScaffold(title = stringResource(R.string.verify_title)) {
        Text(
            text = stringResource(R.string.verify_message, email),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = spamHint,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        TeacherInlineError(errorCode?.let { teacherAuthErrorText(it) } ?: errorMessage)
        if (infoMessage != null) {
            Text(
                text = infoMessage.orEmpty(),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

                TeacherPrimaryButton(
                    text = stringResource(R.string.verify_button),
                    loading = isChecking,
                    onClick = {
                        infoMessage = null
                        runCheck(showNotYetMessage = true)
                    }
                )

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
            onClick = {
                errorMessage = null
                infoMessage = null
                viewModel.resendVerification { code ->
                    if (code == null) {
                        infoMessage = resentMessage
                    } else {
                        errorCode = code
                    }
                }
            },
            enabled = cooldown == 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (cooldown > 0) {
                Text(stringResource(R.string.resend_email_countdown, cooldown))
            } else {
                Text(stringResource(R.string.resend_email))
            }
        }

        TextButton(
            onClick = onUseDifferentEmail,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.use_different_email))
        }
    }
}
