package app.popcorntime.tv.channels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.popcorntime.tv.PopcornApp
import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.model.Title
import java.util.concurrent.TimeUnit

/** Refreshes the home screen channel from the same rows the app's Home shows. */
class ChannelSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = (applicationContext as PopcornApp).container
        return runCatching {
            val prefs = graph.preferences.current()
            graph.homeChannels.publish(graph.catalog.home(prefs.country, prefs.language).forChannel())
        }.fold(onSuccess = { Result.success() }, onFailure = { if (runAttemptCount < 3) Result.retry() else Result.failure() })
    }
}

/** Top movies and top shows, alternating, so the row shows both. */
internal fun HomeRows.forChannel(): List<Title> {
    val out = mutableListOf<Title>()
    val movies = topMovies.iterator()
    val shows = topShows.iterator()
    while (movies.hasNext() || shows.hasNext()) {
        if (movies.hasNext()) out += movies.next()
        if (shows.hasNext()) out += shows.next()
    }
    return out.distinctBy { it.id }
}

object ChannelSync {
    private const val PERIODIC = "home-channel"
    private const val NOW = "home-channel-now"
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Every 6 hours, while the TV is online. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<ChannelSyncWorker>(6, TimeUnit.HOURS).setConstraints(network).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Right away, after the country or language changes. */
    fun syncNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<ChannelSyncWorker>().setConstraints(network).build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }
}

/** The TV asks a newly installed app to set up its channel before it's ever opened. */
class InitializeProgramsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ChannelSync.syncNow(context)
        ChannelSync.schedule(context)
    }
}
