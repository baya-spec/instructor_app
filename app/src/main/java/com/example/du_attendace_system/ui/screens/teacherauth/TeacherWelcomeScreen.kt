package com.example.du_attendace_system.ui.screens.teacherauth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.R
import com.example.du_attendace_system.data.auth.GoogleSignInHelper
import com.example.du_attendace_system.data.auth.GoogleSignInException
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
fun TeacherWelcomeScreen(
    viewModel: TeacherAuthViewModel,
    onNavigateToEmailSignUp: () -> Unit,
    onNavigateToEmailSignIn: () -> Unit,
    onRouted: (TeacherRoute) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (com.example.du_attendace_system.data.auth.FirebaseAuthManager.getCurrentUser() != null) {
            viewModel.checkApproval { route -> onRouted(route) }
        }
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorCode by remember { mutableStateOf<TeacherAuthError?>(null) }

    TeacherAuthScaffold(title = stringResource(R.string.teacher_welcome_title)) {
        TeacherInlineError(errorCode?.let { teacherAuthErrorText(it) })

        Spacer(modifier = Modifier.height(8.dp))

        TeacherPrimaryButton(
            text = stringResource(R.string.continue_with_google),
            loading = isLoading,
            onClick = {
                errorCode = null
                val activity = context.findActivity()
                if (activity == null) {
                    errorCode = TeacherAuthError.GOOGLE_FAILED
                    return@TeacherPrimaryButton
                }
                isLoading = true
                scope.launch {
                    val result = GoogleSignInHelper(context).requestGoogleIdToken(activity)
                    result.onSuccess { google ->
                        viewModel.signInWithGoogle(
                            idToken = google.idToken,
                            onNeedsProfile = { _, _ -> onRouted(TeacherRoute.COMPLETE_PROFILE) },
                            onReady = { route -> onRouted(route) },
                            onError = { code ->
                                isLoading = false
                                errorCode = code
                            }
                        )
                    }.onFailure { e ->
                        isLoading = false
                        errorCode = TeacherAuthViewModel.googleError(e)
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onNavigateToEmailSignUp,
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
        ) {
            Text(
                text = stringResource(R.string.sign_up_with_email),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onNavigateToEmailSignIn,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.sign_in))
        }
    }
}
