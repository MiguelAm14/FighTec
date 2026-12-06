package com.example.fightec.services

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.fightec.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

sealed interface GoogleTokenResult {
    data class Token(val idToken: String) : GoogleTokenResult
    data object Cancelled : GoogleTokenResult
    data object NoAccount : GoogleTokenResult
    data object Failed : GoogleTokenResult
}

/** Gets a Google idToken with Credential Manager (ops-001, GSI-02 and GSI-03). */
class GoogleSignInClient(context: Context, private val webClientId: String) {

    private val credentialManager = CredentialManager.create(context.applicationContext)

    /** [activityContext] must belong to an Activity so the account sheet can be shown. It is not kept. */
    suspend fun requestIdToken(activityContext: Context): GoogleTokenResult {
        if (webClientId.isBlank()) {
            log("fightec.webClientId is empty (gradle.properties)")
            return GoogleTokenResult.Failed
        }

        // false: offer every account on the phone, also the first time (GSI-02).
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        return try {
            val credential = credentialManager.getCredential(activityContext, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                GoogleTokenResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                log("Unexpected credential type")
                GoogleTokenResult.Failed
            }
        } catch (e: GetCredentialCancellationException) {
            // A wrong SHA-1 or package name can also end here, so keep the message in the log.
            log("Sign-in cancelled: ${e.message}")
            GoogleTokenResult.Cancelled
        } catch (e: NoCredentialException) {
            log("No credential: ${e.message}")
            GoogleTokenResult.NoAccount
        } catch (e: GetCredentialException) {
            log("${e.javaClass.simpleName}: ${e.message}")
            GoogleTokenResult.Failed
        } catch (e: GoogleIdTokenParsingException) {
            log("Invalid Google id token response")
            GoogleTokenResult.Failed
        }
    }

    /** Forgets the chosen account, so the next sign-in offers all of them again (GSI-08). */
    suspend fun clearState() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            log("Could not clear the credential state: ${e.javaClass.simpleName}")
        }
    }

    // Error messages only, never the token.
    private fun log(message: String) {
        if (BuildConfig.DEBUG) Log.w(TAG, message)
    }

    private companion object {
        const val TAG = "GoogleSignIn"
    }
}
