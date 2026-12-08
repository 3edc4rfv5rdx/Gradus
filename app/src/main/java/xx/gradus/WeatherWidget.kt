package xx.gradus

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.work.ExistingWorkPolicy
import xx.gradus.ui.weatherIconBitmap
import kotlin.math.roundToInt

/** The icon's side on the widget, as in its layout. */
private const val ICON_DP = 48

/**
 * The home-screen widget: the weather icon, the temperature and the place, for
 * the place selected in the app, read from the stored forecast at the hour it
 * is now; a tap opens the app. Redrawn every half hour by the system and after
 * each fetch, and while one is on the home screen the forecast is fetched in
 * the background too, as it is for the morning notification.
 */
class WeatherWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
        // Keeps a fetch already queued; queues one when the chain has ended, after a reinstall for one.
        scheduleFetch(context, ExistingWorkPolicy.KEEP)
    }

    override fun onDisabled(context: Context) {
        if (!backgroundFetchWanted(context)) cancelFetch(context)
    }

    companion object {
        /** Redraws every widget there is, at once; nothing when there is none. */
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = widgetIds(context, manager)
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        fun hasWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            return widgetIds(context, manager).isNotEmpty()
        }

        private fun widgetIds(context: Context, manager: AppWidgetManager): IntArray =
            manager.getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            AppSettings.loadOnce(context)
            val key = AppSettings.selectedKey.value
            val forecast = ForecastCache.load(context, key)?.let { runCatching { parseForecast(it.json) }.getOrNull() }
            val reading = forecast?.readingAt(placeNow(forecast.utcOffset))
            val views = RemoteViews(context.packageName, R.layout.widget_weather)
            if (reading != null) {
                val px = (ICON_DP * context.resources.displayMetrics.density).roundToInt()
                views.setImageViewBitmap(R.id.widget_icon, weatherIconBitmap(reading.code, reading.isDay, px))
                views.setViewVisibility(R.id.widget_icon, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_icon, View.GONE)
            }
            views.setTextViewText(R.id.widget_temp, reading?.let { formatTemp(it.temp, AppSettings.tempUnit.value) } ?: NO_VALUE)
            views.setTextViewText(
                R.id.widget_place,
                AppSettings.placeFor(key)?.name ?: localizedContext(context).getString(R.string.my_location),
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
            manager.updateAppWidget(ids, views)
        }
    }
}
