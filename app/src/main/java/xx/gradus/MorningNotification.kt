package xx.gradus

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import xx.gradus.ui.HourFormat
import xx.gradus.ui.windUnitRes
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

private const val CHANNEL_ID = "morning"
private const val NOTIFICATION_ID = 1

/**
 * The phone's hours in which the notification goes out: the first background
 * fetch from 8:30 on, or a later one the same morning when that one was held up.
 */
private val NOTICE_HOURS = 8..11

/**
 * Posts the morning notification for the selected [place] under [key], once a
 * day, from the stored forecast; nothing when it is turned off, already done
 * today, or there is nothing to say.
 */
fun postMorningNoticeIfDue(context: Context, key: String, place: Place?) {
    if (!AppSettings.morningNotice.value) return
    val phoneNow = LocalDateTime.now()
    if (phoneNow.hour !in NOTICE_HOURS || AppSettings.lastNoticeDate(context) == phoneNow.toLocalDate()) return
    val forecast = ForecastCache.load(context, key)?.let { runCatching { parseForecast(it.json) }.getOrNull() } ?: return
    AppSettings.setLastNoticeDate(context, phoneNow.toLocalDate())
    val notice = morningNotice(forecast, placeNow(forecast.utcOffset))
    if (notice.isEmpty) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return
    }
    val res = localizedContext(context)
    val lines = noticeLines(res, notice)
    val manager = NotificationManagerCompat.from(context)
    manager.createNotificationChannel(
        NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(res.getString(R.string.notice_channel))
            .build(),
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_tab_now)
        .setContentTitle(place?.name ?: res.getString(R.string.my_location))
        .setContentText(lines.joinToString(" · "))
        .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
        .setContentIntent(openAppIntent(context))
        .setAutoCancel(true)
        .build()
    manager.notify(NOTIFICATION_ID, notification)
}

/** One line per fact, in the units picked in Settings. */
private fun noticeLines(res: Context, notice: MorningNotice): List<String> = buildList {
    notice.falling?.let { (what, from) ->
        val text = when (what) {
            Falling.RAIN -> R.string.notice_rain_from
            Falling.SLEET -> R.string.notice_sleet_from
            Falling.SNOW -> R.string.notice_snow_from
        }
        add(res.getString(text, from.format(HourFormat)))
    }
    notice.frost?.let { add(res.getString(R.string.notice_frost, formatTemp(it, AppSettings.tempUnit.value))) }
    notice.gusts?.let {
        val unit = AppSettings.windUnit.value
        add(res.getString(R.string.notice_gusts, windIn(unit, it) ?: 0, res.getString(windUnitRes(unit))))
    }
    notice.tomorrowChange?.let {
        val degrees = "${abs(tempDeltaIn(AppSettings.tempUnit.value, it)).roundToInt()}°"
        add(res.getString(if (it > 0) R.string.notice_warmer else R.string.notice_colder, degrees))
    }
}
