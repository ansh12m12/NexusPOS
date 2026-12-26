package com.example.core.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.core.diagnostics.AppErrorLogger
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@SuppressLint("DiscouragedApi")
private fun resolveWebClientId(context: Context): String? {
    val appCtx = context.applicationContext
    val resId = appCtx.resources.getIdentifier("default_web_client_id", "string", appCtx.packageName)
    if (resId == 0) return null
    return appCtx.getString(resId).trim().takeIf { it.isNotEmpty() }
}

@Suppress("DEPRECATION")
private fun getAppSigningSha1(context: Context): String = runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo
        val sig = if (signingInfo?.hasMultipleSigners() == true) {
            signingInfo.apkContentsSigners.firstOrNull()
        } else {
            signingInfo?.signingCertificateHistory?.firstOrNull()
        }
        sig?.toByteArray()
    } else {
        pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()?.toByteArray()
    } ?: return@runCatching "unknown"
    MessageDigest.getInstance("SHA-1")
        .digest(sigBytes)
        .joinToString(":") { "%02X".format(it) }
}.getOrDefault("unknown")

private fun buildFriendlyAuthError(context: Context, error: Throwable): String {
    val raw = "${error.javaClass.simpleName}: ${error.message.orEmpty()}"
    val sha1 = getAppSigningSha1(context)
    val looksLikeShaMismatch = error is NoCredentialException ||
        raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
        raw.contains("28444") ||
        raw.contains("reauth failed", ignoreCase = true) ||
        raw.contains("Cannot find a matching credential", ignoreCase = true) ||
        raw.contains("10:", ignoreCase = true)

    return if (looksLikeShaMismatch) {
        "Google Sign-In mismatch (likely unregistered SHA-1 fingerprint on this APK). " +
            "Add SHA-1 $sha1 in Firebase Console → Project Settings → Your Android app, " +
            "or sign CI builds with DEBUG_KEYSTORE_B64. (Saved to Downloads/NexusPOS)"
    } else {
        error.localizedMessage ?: "Sign in failed ($raw)"
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        val msg = "Unable to launch Google Sign-In without an Activity context"
        AppErrorLogger.logError("AUTH", msg, screenOrAction = "AuthScreen")
        onAuthError(msg)
        return
    }
    val clientId = resolveWebClientId(activity) ?: resolveWebClientId(context) ?: run {
        val msg = "Google Sign-In config missing: default_web_client_id not found. Check GOOGLE_SERVICES_JSON secret in GitHub."
        AppErrorLogger.logError("AUTH", msg, screenOrAction = "AuthScreen")
        onAuthError(msg)
        return
    }
    val activeCredManager = try {
        CredentialManager.create(activity)
    } catch (_: Exception) {
        credentialManager
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = activeCredManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                withContext(NonCancellable) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                onAuthSuccess()
            } else {
                val msg = "Unexpected credential type received: ${cred.type}"
                AppErrorLogger.logError("AUTH", msg, screenOrAction = "AuthScreen")
                onAuthError(msg)
            }
        } catch (e: GetCredentialCancellationException) {
            val sha1 = getAppSigningSha1(activity)
            val detail = e.message.orEmpty()
            Log.w("Auth", "Google Sign-In cancelled or blocked (SHA-1=$sha1): $detail", e)
            AppErrorLogger.logWarning(
                category = "AUTH",
                message = "Google Sign-In cancelled/dismissed (pkg=${activity.packageName}, SHA-1=$sha1, detail=${detail.ifBlank { "none" }})",
                screenOrAction = "AuthScreen",
                throwable = e
            )
            val looksBlockedByConfig = detail.contains("28444") ||
                detail.contains("developer", ignoreCase = true) ||
                detail.contains("reauth", ignoreCase = true) ||
                detail.contains("not set up", ignoreCase = true) ||
                detail.contains("10:", ignoreCase = true) ||
                detail.contains("16:", ignoreCase = true)
            if (looksBlockedByConfig) {
                onAuthError(
                    "Google Sign-In was blocked ($detail). Check SHA-1 $sha1 in Firebase Console → Project Settings → Your Android app."
                )
            } else {
                onAuthCancelled(
                    "Sign-in didn't complete. If you picked an account and nothing happened, this APK's SHA-1 ($sha1) is likely missing in Firebase Console. Saved to Downloads/NexusPOS."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val sha1 = getAppSigningSha1(activity)
            AppErrorLogger.logError(
                category = "AUTH",
                message = "Google Sign-In failed (pkg=${activity.packageName}, SHA-1=$sha1): ${e.javaClass.simpleName}: ${e.message}",
                screenOrAction = "AuthScreen",
                throwable = e
            )
            onAuthError(buildFriendlyAuthError(activity, e))
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
