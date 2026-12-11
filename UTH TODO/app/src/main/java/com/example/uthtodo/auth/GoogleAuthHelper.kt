package com.example.uthtodo.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.uthtodo.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser

object GoogleSignInHelper {
    suspend fun signIn(context: Context, linkAnonymous: Boolean = false): FirebaseUser {
        val serverClientId = context.getString(R.string.default_web_client_id)
        val googleSignInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()

        val credentialRequest = GetCredentialRequest.Builder()
            .addCredentialOption(googleSignInOption)
            .build()

        val credentialManager = CredentialManager.create(context)
        val response = credentialManager.getCredential(
            context = context,
            request = credentialRequest
        )

        val credential = response.credential
        val isGoogleIdToken = credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL

        if (!isGoogleIdToken) {
            throw IllegalStateException("Không nhận được thông tin đăng nhập Google hợp lệ.")
        }

        val googleTokenCredential = GoogleIdTokenCredential.createFrom((credential as CustomCredential).data)
        val tokenString = googleTokenCredential.idToken

        return AuthManager.signInWithGoogleToken(
            idToken = tokenString,
            linkAnonymous = linkAnonymous
        )
    }
}
