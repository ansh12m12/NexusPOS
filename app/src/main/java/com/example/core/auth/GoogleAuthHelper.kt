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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class AuthDiagnostic(
    val title: String,
    val message: String,
    val packageName: String = "",
    val sha1: String = "",
    val isConfigMismatch: Boolean = false
)

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun safeFirebaseAuthOrNull(): FirebaseAuth? = try {
    Firebase.auth
} catch (e: Throwable) {
    AppErrorLogger.logWarning("AUTH", "FirebaseAuth unavailable at startup", "GoogleAuthHelper", e)
    null
}

@SuppressLint("DiscouragedApi")
private fun resolveWebClientId(context: Context): String? {
    val appCtx = context.applicationContext
    val resId = appCtx.resources.getIdentifier("default_web_client_id", "string", appCtx.packageName)
    if (resId == 0) return null
    return appCtx.getString(resId).trim().takeIf { it.isNotEmpty() }
}

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String = runCatching {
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

internal fun isConfigOrReauthBlock(error: Throwable): Boolean {
    val detail = "${error.javaClass.simpleName}: ${error.message.orEmpty()}"
    return error is NoCredentialException ||
        detail.contains("[16]") ||
        detail.contains("16:") ||
        detail.contains("reauth failed", ignoreCase = true) ||
        detail.contains("28444") ||
        detail.contains("developer_error", ignoreCase = true) ||
        detail.contains("developer", ignoreCase = true) ||
        detail.contains("not set up", ignoreCase = true) ||
        detail.contains("Cannot find a matching credential", ignoreCase = true) ||
        detail.contains("10:", ignoreCase = true)
}

internal fun classifyAuthDiagnostic(
    packageName: String,
    sha1: String,
    error: Throwable
): AuthDiagnostic {
    val rawDetail = error.message.orEmpty().trim()
    val isReauth = rawDetail.contains("[16]") || rawDetail.contains("reauth failed", ignoreCase = true)
    return if (isConfigOrReauthBlock(error)) {
        AuthDiagnostic(
            title = if (isReauth) "Google Sign-In blocked (Account reauth failed)" else "Google Sign-In setup mismatch",
            message = if (isReauth) {
                "Play Services returned [16] Account reauth failed and stale session cache was cleared. " +
                    "This APK's signing SHA-1 is usually missing in Firebase Console → Project Settings → Your Android app."
            } else {
                "Google Sign-In couldn't verify this APK (${rawDetail.ifBlank { error.javaClass.simpleName }}). " +
                    "Add the SHA-1 below in Firebase Console or continue offline."
            },
            packageName = packageName,
            sha1 = sha1,
            isConfigMismatch = true
        )
    } else {
        AuthDiagnostic(
            title = "Sign-in didn't finish",
            message = error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Sign-in failed (${error.javaClass.simpleName}). You can retry or continue offline.",
            packageName = packageName,
            sha1 = sha1,
            isConfigMismatch = false
        )
    }
}

private suspend fun safeClearCredentialState(credentialManager: CredentialManager) {
    runCatching {
        withContext(NonCancellable) {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }.onFailure { Log.w("Auth", "Could not clear stale credential state: ${it.message}") }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuthOrNull() ?: run {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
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
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is androidx.credentials.exceptions.NoCredentialException) {
                AppErrorLogger.logWarning("AUTH", "Silent Google sign-in attempt failed", "GoogleAuthHelper", e)
            }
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
    onAuthCancelled: (String?) -> Unit = {},
    onAuthDiagnostic: (AuthDiagnostic) -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        val msg = "Unable to launch Google Sign-In without an Activity context"
        AppErrorLogger.logError("AUTH", msg, screenOrAction = "AuthScreen")
        onAuthError(msg)
        onAuthDiagnostic(AuthDiagnostic("Sign-in unavailable", msg))
        return
    }
    val clientId = resolveWebClientId(activity) ?: resolveWebClientId(context) ?: run {
        val msg = "Google Sign-In config missing: default_web_client_id not found. Check google-services.json or CI secret."
        AppErrorLogger.logError("AUTH", msg, screenOrAction = "AuthScreen")
        onAuthError(msg)
        onAuthDiagnostic(AuthDiagnostic("Config missing", msg, packageName = activity.packageName, isConfigMismatch = true))
        return
    }
    val activeCredManager = try {
        CredentialManager.create(activity)
    } catch (e: Exception) {
        AppErrorLogger.logWarning("AUTH", "Activity CredentialManager creation failed; using fallback", "GoogleAuthHelper", e)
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
                onAuthDiagnostic(AuthDiagnostic("Sign-in error", msg, packageName = activity.packageName))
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
            if (isConfigOrReauthBlock(e)) {
                safeClearCredentialState(activeCredManager)
                val diag = classifyAuthDiagnostic(activity.packageName, sha1, e)
                onAuthDiagnostic(diag)
                onAuthError("${diag.title}. SHA-1: $sha1")
            } else {
                val hint = if (detail.isBlank()) null else {
                    "Sign-in didn't complete. If you picked an account and it closed, verify SHA-1 ($sha1) in Firebase Console."
                }
                onAuthCancelled(hint)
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
            if (isConfigOrReauthBlock(e)) {
                safeClearCredentialState(activeCredManager)
            }
            val diag = classifyAuthDiagnostic(activity.packageName, sha1, e)
            onAuthDiagnostic(diag)
            onAuthError("${diag.title}: ${diag.message}")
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
                safeFirebaseAuthOrNull()?.signOut()
                onSignOutComplete()
            }
        }
    }
}
