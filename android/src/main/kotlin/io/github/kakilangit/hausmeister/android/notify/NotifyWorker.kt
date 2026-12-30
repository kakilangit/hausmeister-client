package io.github.kakilangit.hausmeister.android.notify

import android.app.NotificationManager
import android.content.Context
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.kakilangit.hausmeister.android.keep.Kept
import io.github.kakilangit.hausmeister.android.keep.secretStore
import io.github.kakilangit.hausmeister.android.net.AndroidTransport
import io.github.kakilangit.hausmeister.core.HausmeisterApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal const val WORK_NAME = "notify"
private const val MINUTES = 15L
private const val SEEN = "seen"
private const val REFUSED = "refused"

/** Holds no secret: ids of items, and one flag. */
internal class PreferencesMemory(
    context: Context,
) : Memory {
    private val kept = context.getSharedPreferences("notify", Context.MODE_PRIVATE)

    override fun read(): Told = Told(kept.getStringSet(SEEN, null).orEmpty().toSet(), kept.getBoolean(REFUSED, false))

    override fun write(told: Told) {
        kept.edit {
            putStringSet(SEEN, told.seen)
            putBoolean(REFUSED, told.refused)
        }
    }
}

/** One check. It always succeeds: there is no retry, the next period is the next try. */
internal class NotifyWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val kept = secretStore(applicationContext).read()
            if (kept is Kept.Found) {
                val api = HausmeisterApi(kept.pairing.link, AndroidTransport())
                check(api, PreferencesMemory(applicationContext), AndroidNotifier(applicationContext))
            }
            Result.success()
        }
}

/** Checks every quarter of an hour while [paired]; otherwise stops and forgets what was told. */
internal fun watch(
    context: Context,
    paired: Boolean,
) {
    val work = WorkManager.getInstance(context)
    if (paired) {
        val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request =
            PeriodicWorkRequestBuilder<NotifyWorker>(MINUTES, TimeUnit.MINUTES).setConstraints(connected).build()
        work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    } else {
        work.cancelUniqueWork(WORK_NAME)
        PreferencesMemory(context).write(Told())
        // What is still shown belongs to the machine that was forgotten.
        context.getSystemService(NotificationManager::class.java).cancelAll()
    }
}
