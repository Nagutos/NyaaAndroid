package com.nagutos.nyaaandroid.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nagutos.nyaaandroid.MainActivity
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.data.repository.FavoriteRepository
import com.nagutos.nyaaandroid.data.repository.TorrentRepository
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.utils.ThemePreferences
import com.nagutos.nyaaandroid.utils.isNotFound
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

private const val WORK_NAME = "release_alerts"
private const val CHANNEL_ID = "release_alerts"
private const val TAG = "ReleaseAlerts"

/** Intent extra: the id of the saved search an alert opens. */
const val EXTRA_SAVED_SEARCH = "com.nagutos.nyaaandroid.SAVED_SEARCH"

/** Turns the periodic check of saved searches on or off. */
fun scheduleReleaseAlerts(context: Context, enabled: Boolean) {
    val workManager = WorkManager.getInstance(context)
    if (!enabled) {
        workManager.cancelUniqueWork(WORK_NAME)
        return
    }
    // Every 3 hours: Nyaa gets one request per saved search, and a release is rarely urgent.
    val request = PeriodicWorkRequestBuilder<ReleaseAlertWorker>(3, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
}

/** False when Android would hide alerts: notifications blocked for the app, or their channel off. */
fun alertsCanShow(context: Context): Boolean {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return false
    return Build.VERSION.SDK_INT < 26 ||
        manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
}

/** Nyaa numbers torrents in upload order; Sukebei ids carry a "sukebei-" prefix. */
internal fun TorrentUI.number(): Long = id.substringAfterLast('-').toLongOrNull() ?: 0

/** Torrents uploaded after [lastSeen]. The first check ([lastSeen] null) only records where we are. */
internal fun newReleases(torrents: List<TorrentUI>, lastSeen: Long?): List<TorrentUI> =
    if (lastSeen == null) emptyList() else torrents.filter { it.number() > lastSeen }

/**
 * Checks every saved search and calls [notify] with its new releases. A search that fails does
 * not stop the others: returns false if any failed, so the work is retried later.
 */
internal suspend fun checkSavedSearches(
    searches: List<SavedSearch>,
    repository: TorrentRepository,
    preferences: ThemePreferences,
    notify: (SavedSearch, List<TorrentUI>) -> Unit
): Boolean {
    val sukebeiEnabled = preferences.sukebeiEnabledFlow.first()
    var allChecked = true
    for (search in searches) {
        val site = runCatching { NyaaSite.valueOf(search.site) }.getOrDefault(NyaaSite.NYAA)
        if (!search.alerts || (site == NyaaSite.SUKEBEI && !sukebeiEnabled)) continue

        val torrents = try {
            // Newest first whatever the search's own sort, so the feed holds every new release.
            repository.getNewest(
                query = search.query, category = search.category,
                user = search.user.ifBlank { null }, filter = search.filter, site = site
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // An uploader that no longer exists has no releases; anything else is worth a retry.
            if (e.isNotFound()) emptyList() else {
                Log.w(TAG, "Check failed for saved search ${search.id}", e)
                allChecked = false
                continue
            }
        }

        val lastSeen = preferences.lastSeenRelease(search.id)
        val fresh = newReleases(torrents, lastSeen)
        // Record 0 for an empty first check, so the search's very first result counts as new.
        val newest = maxOf(lastSeen ?: 0, torrents.maxOfOrNull { it.number() } ?: 0)
        if (newest != lastSeen) preferences.setLastSeenRelease(search.id, newest)
        if (fresh.isNotEmpty()) notify(search, fresh)
    }
    return allChecked
}

class ReleaseAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val preferences = ThemePreferences(applicationContext)
        if (!preferences.releaseAlertsFlow.first()) return Result.success()
        val searches = FavoriteRepository(applicationContext).allSavedSearches.first()
        val allChecked = checkSavedSearches(searches, TorrentRepository(), preferences, ::notify)
        return if (allChecked) Result.success() else Result.retry()
    }

    private fun notify(search: SavedSearch, fresh: List<TorrentUI>) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, context.getString(R.string.alerts_channel), NotificationManager.IMPORTANCE_DEFAULT
            )
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        // One release opens its page, several open the search that found them.
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (fresh.size == 1) {
            intent.action = Intent.ACTION_VIEW
            intent.data = Uri.parse(fresh.single().detailUrl)
        } else {
            intent.putExtra(EXTRA_SAVED_SEARCH, search.id)
        }
        // One request code per search: with a shared one, every alert would open the latest intent.
        val open = PendingIntent.getActivity(
            context, search.id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.resources.getQuantityString(R.plurals.alerts_new_releases, fresh.size, fresh.size, search.label))
            .setContentText(fresh.first().title)
            .setStyle(NotificationCompat.InboxStyle().also { style -> fresh.take(5).forEach { style.addLine(it.title) } })
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // One notification per saved search: a newer check replaces the older one.
        NotificationManagerCompat.from(context).notify(search.id, notification)
    }
}
