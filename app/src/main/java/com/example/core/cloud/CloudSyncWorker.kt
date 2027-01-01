package com.example.core.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.RetailCoreApp
import com.example.core.diagnostics.AppErrorLogger
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import java.util.concurrent.TimeUnit

/**
 * WorkManager background sync worker ensuring pending offline mutations,
 * delta pulls, and retention pruning complete even when the app is closed or dozed.
 */
class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as? RetailCoreApp ?: return Result.success()
            val uid = Firebase.auth.currentUser?.uid
            if (uid.isNullOrBlank()) {
                return Result.success()
            }
            val prefs = app.container.preferences
            val orgId = inputData.getString(KEY_ORG_ID)
                ?.takeIf { it.isNotBlank() }
                ?: prefs.prefsFlow.firstOrNull()?.activeOrgId.orEmpty()
            if (orgId.isBlank() || !prefs.isCloudSyncEnabled(orgId)) {
                return Result.success()
            }

            val syncResult = app.container.multiDeviceSyncEngine.runDeltaSync(orgId)
            if (syncResult.isSuccess) {
                Result.success()
            } else {
                if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppErrorLogger.logWarning("SYNC", "Background sync worker failed: ${e.message}", "CloudSyncWorker", e)
            if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
        }
    }

    companion object {
        const val KEY_ORG_ID = "org_id"
        private const val MAX_ATTEMPTS = 5
    }
}

/**
 * Schedules reliable WorkManager periodic & immediate delta sync jobs with
 * NetworkType.CONNECTED constraints and exponential backoff.
 */
object SyncWorkScheduler {
    private const val PERIODIC_WORK_PREFIX = "retailcore_periodic_sync_"
    private const val ONESHOT_WORK_PREFIX = "retailcore_oneshot_sync_"

    private val connectedConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodicSync(context: Context, orgId: String) {
        if (orgId.isBlank()) return
        runCatching {
            val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(connectedConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .setInputData(workDataOf(CloudSyncWorker.KEY_ORG_ID to orgId))
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_PREFIX + orgId,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun enqueueImmediateSync(context: Context, orgId: String) {
        if (orgId.isBlank()) return
        runCatching {
            val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                .setConstraints(connectedConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .setInputData(workDataOf(CloudSyncWorker.KEY_ORG_ID to orgId))
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                ONESHOT_WORK_PREFIX + orgId,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun cancelSync(context: Context, orgId: String) {
        if (orgId.isBlank()) return
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(PERIODIC_WORK_PREFIX + orgId)
            wm.cancelUniqueWork(ONESHOT_WORK_PREFIX + orgId)
        }
    }
}
