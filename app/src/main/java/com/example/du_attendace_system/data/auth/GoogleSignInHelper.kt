package com.example.du_attendace_system.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.du_attendace_system.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.delay

data class GoogleSignInResult(
    val idToken: String,
    val displayName: String,
    val email: String
)

enum class GoogleSignInFailure {
    CANCELLED,
    NO_ACCOUNT,
    FAILED
}

class GoogleSignInException(
    val failure: GoogleSignInFailure,
    cause: Throwable? = null
) : Exception(cause?.message, cause)

class GoogleSignInHelper(private val context: Context) {

    private val credentialManager: CredentialManager by lazy {
        CredentialManager.create(context)
    }

    /**
     * Ask Credential Manager for a Google ID token.
     * One automatic retry hides the short timeout when Google Play services is cold.
     * The call stays on the caller's (main) dispatcher as Credential Manager requires.
     */
    suspend fun requestGoogleIdToken(activity: Activity): Result<GoogleSignInResult> {
        var lastFailure: GoogleSignInException? = null
        repeat(2) { attempt ->
            val result = requestOnce(activity)
            if (result.isSuccess) return result
            val failure = result.exceptionOrNull()
            lastFailure = failure as? GoogleSignInException
                ?: GoogleSignInException(GoogleSignInFailure.FAILED, failure)
            if (attempt == 0) delay(500)
        }
        return Result.failure(lastFailure ?: GoogleSignInException(GoogleSignInFailure.FAILED))
    }

    private suspend fun requestOnce(activity: Activity): Result<GoogleSignInResult> {
        return try {
            val webClientId = context.getString(R.string.default_web_client_id)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleCredential.idToken
                if (idToken.isBlank()) {
                    Result.failure(GoogleSignInException(GoogleSignInFailure.FAILED))
                } else {
                    Result.success(
                        GoogleSignInResult(
                            idToken = idToken,
                            displayName = googleCredential.displayName.orEmpty(),
                            email = googleCredential.id
                        )
                    )
                }
            } else {
                Log.e(TAG, "Unexpected credential type: ${credential.type}")
                Result.failure(GoogleSignInException(GoogleSignInFailure.FAILED))
            }
        } catch (e: NoCredentialException) {
            Log.e(TAG, "NoCredentialException: ${e.message}", e)
            Result.failure(GoogleSignInException(GoogleSignInFailure.NO_ACCOUNT, e))
        } catch (e: GetCredentialCancellationException) {
            Log.e(TAG, "GetCredentialCancellationException: ${e.message}", e)
            Result.failure(GoogleSignInException(GoogleSignInFailure.CANCELLED, e))
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "GoogleIdTokenParsingException: ${e.message}", e)
            Result.failure(GoogleSignInException(GoogleSignInFailure.FAILED, e))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "GetCredentialException: ${e.message}", e)
            Result.failure(GoogleSignInException(GoogleSignInFailure.FAILED, e))
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed: ${e.message}", e)
            Result.failure(GoogleSignInException(GoogleSignInFailure.FAILED, e))
        }
    }

    private companion object {
        const val TAG = "GoogleSignInHelper"
    }
}
