package com.ansh.ai.data.auth

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/**
 * Official Google OAuth 2.0 integration using Android Credential Manager.
 * Returns a Google ID token ONLY for independent server-side verification by the ANSH Vercel backend.
 * Zero Firebase Auth, zero hardcoded client secrets.
 */
class GoogleAuthProvider(private val webClientId: String) {

    sealed interface Result {
        data class Success(val idToken: String) : Result
        data object Cancelled : Result
        data class Failure(val message: String) : Result
    }

    fun isConfigured(): Boolean = webClientId.isNotBlank()

    suspend fun requestIdToken(activity: Activity): Result {
        if (!isConfigured()) {
            return Result.Failure("Google Web Client ID is not configured in this build.")
        }
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId.trim())
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request,
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                Result.Success(googleCred.idToken)
            } else {
                Result.Failure("Unexpected credential type returned by Google.")
            }
        } catch (_: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (_: NoCredentialException) {
            Result.Failure("No Google account available on this device. Add one in Android Settings → Accounts and try again.")
        } catch (_: GoogleIdTokenParsingException) {
            Result.Failure("Could not parse Google sign-in token.")
        } catch (err: GetCredentialException) {
            Result.Failure(err.message ?: "Google sign-in failed.")
        }
    }

    suspend fun clearCredentialState(activity: Activity) {
        runCatching {
            CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
