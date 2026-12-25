package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthResult {
    data class Success(val uid: String, val email: String, val displayName: String) : AuthResult
    data object Cancelled : AuthResult
    data object NoAuthorizedAccount : AuthResult
    data class Error(val message: String) : AuthResult
}

object GoogleAuthHelper {
    private const val TAG = "Auth"

    suspend fun attemptAutoSignIn(context: Context): AuthResult {
        val activity = context.findActivity() ?: return AuthResult.NoAuthorizedAccount
        val credentialManager = CredentialManager.create(context)
        val serverClientId = context.getString(R.string.default_web_client_id)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(serverClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(context = activity, request = request)
            handleCredentialResponse(response)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled by user", e)
            AuthResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.i(TAG, "No authorized Google account found for auto sign-in")
            AuthResult.NoAuthorizedAccount
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in unavailable: ${e.message}")
            AuthResult.NoAuthorizedAccount
        }
    }

    suspend fun onGoogleSignInClicked(context: Context): AuthResult {
        val activity = context.findActivity()
            ?: return AuthResult.Error("Não foi possível abrir a janela de login Google.")
        val credentialManager = CredentialManager.create(context)
        val serverClientId = context.getString(R.string.default_web_client_id)

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val response = credentialManager.getCredential(context = activity, request = request)
            handleCredentialResponse(response)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user", e)
            AuthResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed", e)
            AuthResult.Error(e.localizedMessage ?: "Falha ao entrar com Google.")
        }
    }

    private suspend fun handleCredentialResponse(response: GetCredentialResponse): AuthResult {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
                ?: return AuthResult.Error("Conta Google autenticada, mas usuário Firebase não encontrado.")
            return AuthResult.Success(
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty()
            )
        }
        return AuthResult.Error("Credencial Google incompatível.")
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                Firebase.auth.signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Firebase signOut error: ${e.message}")
            }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "clearCredentialState error: ${e.message}")
            }
        }
    }
}
