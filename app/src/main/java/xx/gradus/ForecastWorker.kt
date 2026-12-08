package xx.gradus

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.random.Random

private const val WORK_NAME = "widget_forecast"

/** The background fetch runs every [FETCH_EVERY_HOURS] hours, from midnight, by the phone's clock … */
private const val FETCH_EVERY_HOURS = 2L

/** … at this minute of the hour … */
private const val FETCH_FIRST_MINUTE = 30

/** … plus up to this many minutes more, picked at random each time, so the phones do not all ask at once. */
private const val FETCH_SPREAD_MINUTES = 25

/**
 * The forecast renewed while the app is closed, for the widget and the morning
 * notification. A place picked from the list is fetched by its coordinates;
 * "my location" for where the app last found the phone, as an app in the
 * background is not told where it is.
 */
class ForecastWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        AppSettings.loadOnce(context)
        // The next one first, so nothing below can break the chain; it waits for this one to end.
        if (backgroundFetchWanted(context)) scheduleFetch(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
        val key = AppSettings.selectedKey.value
        val place = AppSettings.placeFor(key)
        // Not when the app has just fetched it.
        val fetchedAt = ForecastCache.load(context, key)?.fetchedAt ?: 0L
        if (place != null && isStale(fetchedAt, System.currentTimeMillis())) {
            try {
                fetchToCache(context, key, place)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No network or a bad answer: the next one tries again, and the notification uses the stored forecast.
            }
        }
        postMorningNoticeIfDue(context, key, place)
        return Result.success()
    }
}

/** Something wants the forecast while the app is closed: a widget on the home screen, or the morning notification. */
fun backgroundFetchWanted(context: Context): Boolean {
    AppSettings.loadOnce(context)
    return AppSettings.morningNotice.value || WeatherWidget.hasWidgets(context)
}

/** Queues the next background fetch, at [nextFetchTime], once the phone is online. */
fun scheduleFetch(context: Context, policy: ExistingWorkPolicy) {
    val zone = ZoneId.systemDefault()
    val now = LocalDateTime.now(zone)
    val at = nextFetchTime(now, Random.nextInt(FETCH_SPREAD_MINUTES + 1))
    val request = OneTimeWorkRequestBuilder<ForecastWorker>()
        .setInitialDelay(Duration.between(now.atZone(zone), at.atZone(zone)))
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
}

fun cancelFetch(context: Context) {
    WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
}

/**
 * The first moment after [now] at [FETCH_FIRST_MINUTE] + [spread] minutes past an
 * even hour: 0:30–0:55, 2:30–2:55 and so on.
 */
fun nextFetchTime(now: LocalDateTime, spread: Int): LocalDateTime {
    val evenHour = now.truncatedTo(ChronoUnit.HOURS).minusHours(now.hour % FETCH_EVERY_HOURS)
    var at = evenHour.plusMinutes((FETCH_FIRST_MINUTE + spread).toLong())
    while (!at.isAfter(now)) at = at.plusHours(FETCH_EVERY_HOURS)
    return at
}
