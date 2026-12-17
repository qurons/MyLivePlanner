package uz.mylive.planner.android

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import uz.mylive.planner.feature.auth.GoogleIdTokenProvider

/** "Sign in with Google" through Credential Manager; the server verifies the returned ID token. */
class AndroidGoogleSignIn(
    private val activity: Activity,
    private val webClientId: String
) : GoogleIdTokenProvider {

    override suspend fun idToken(): Result<String> = runCatching {
        check(webClientId.isNotBlank()) { "Google web client id is not configured for this build" }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build())
            .build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential type"
        }
        GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
}
