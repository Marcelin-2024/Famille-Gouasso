package com.gouasso.app.presentation.connexion

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.gouasso.app.R
import kotlinx.coroutines.CancellationException

private const val TAG = "GoogleSignInHelper"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface GoogleTokenResult {
    data class Success(val idToken: String) : GoogleTokenResult
    data object Cancelled : GoogleTokenResult
    data object NoCredential : GoogleTokenResult
    data class Error(val message: String) : GoogleTokenResult
}

suspend fun requestInteractiveGoogleIdToken(context: Context): GoogleTokenResult {
    val activity = context.findActivity()
        ?: return GoogleTokenResult.Error("Impossible d'ouvrir Google Sign-In sans contexte Activity.")
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        return GoogleTokenResult.Error("Configuration Google Sign-In manquante (default_web_client_id).")
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return try {
        val credentialManager = CredentialManager.create(context)
        val credential = credentialManager.getCredential(activity, request).credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            GoogleTokenResult.Success(idToken)
        } else {
            GoogleTokenResult.Error("Type d'identifiant Google inattendu.")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
        GoogleTokenResult.Cancelled
    } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google account available for interactive sign-in: ${e.message}", e)
        GoogleTokenResult.NoCredential
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Interactive Google Sign-In failed", e)
        GoogleTokenResult.Error(e.localizedMessage ?: "Échec de l'authentification Google.")
    }
}

suspend fun requestSilentGoogleIdToken(context: Context): GoogleTokenResult {
    val activity = context.findActivity() ?: return GoogleTokenResult.NoCredential
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        return GoogleTokenResult.NoCredential
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val credentialManager = CredentialManager.create(context)
        val credential = credentialManager.getCredential(activity, request).credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            GoogleTokenResult.Success(idToken)
        } else {
            GoogleTokenResult.NoCredential
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        GoogleTokenResult.NoCredential
    }
}
