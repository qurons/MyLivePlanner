package uz.mylive.planner.android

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
import org.koin.core.context.GlobalContext
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.network.KeystoreTokenStore
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.sync.SyncChangeApplier
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.sync.SyncFailureKind
import java.util.concurrent.TimeUnit

/**
 * Background sync (AUD-007): every ~15 minutes while the device is online, and once soon after the
 * app goes to the background with changes still queued. WorkManager retries a failed run with
 * exponential backoff. Runs never overlap a foreground sync (SyncEngine holds a process-wide lock).
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val engine = engine() ?: return Result.success()
        val outcome = engine.synchronize()
        return when {
            outcome.isSuccess -> Result.success()
            engine.lastFailure == SyncFailureKind.AUTH -> Result.success() // only signing in again helps
            runAttemptCount >= MAX_ATTEMPTS -> Result.success()              // the periodic run tries later
            else -> Result.retry()
        }
    }

    /** The app's engine when it is running, else one over the same database; null when nobody may sync. */
    private fun engine(): SyncEngine? {
        val api = PlannerApiClient(BuildConfig.API_BASE_URL, tokenStore = KeystoreTokenStore(applicationContext))
        val user = api.userId ?: return null
        // Only data the app has confirmed belongs to this account may be uploaded under it.
        if (SharedPreferenceStore(applicationContext).get(PREF_LOCAL_DATA_OWNER) != user) return null
        GlobalContext.getOrNull()?.getOrNull<SyncEngine>()?.let { return it }
        val db = AndroidAppGraph.database(applicationContext)
        return SyncEngine(
            db.outboxDao(), db.syncStateDao(), api, UuidV7.generate(),
            SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao(), weeklyReviewDao = db.weeklyReviewDao())
        )
    }

    companion object {
        private const val PERIODIC = "mlp-sync-periodic"
        private const val SOON = "mlp-sync-soon"
        private const val MAX_ATTEMPTS = 5
        /** Same key LivePlannerRootApp records the local data owner under. */
        private const val PREF_LOCAL_DATA_OWNER = "local_data_owner"

        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** One run as soon as the network allows, e.g. when the app leaves the screen. */
        fun syncSoon(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(SOON, ExistingWorkPolicy.KEEP, request)
        }
    }
}
