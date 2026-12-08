package xx.gradus

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** A forecast fetched and stored; [seaTemp] null when the sea could not be had. */
class Fetched(val forecast: Forecast, val seaTemp: Double?, val fetchedAt: Long)

/**
 * Fetches the forecast and the sea for [place], stores both under the
 * selection [key] and redraws the widget; throws when the forecast could not be
 * had or read. Both the app and the background fetch come through here.
 */
suspend fun fetchToCache(context: Context, key: String, place: Place): Fetched {
    // Side by side; the sea is a nicety, so its failure leaves the last value standing.
    val (json, seaJson) = coroutineScope {
        val sea = async { fetchSea(place) }
        OpenMeteo.forecast(place) to sea.await()
    }
    val forecast = parseForecast(json)
    val sea = seaJson?.let { text -> runCatching { parseSeaTemp(text) }.getOrNull()?.let { text to it } }
    val fetchedAt = System.currentTimeMillis()
    ForecastCache.save(context, key, ForecastCache.Entry(json, fetchedAt))
    if (sea != null) ForecastCache.saveSea(context, key, ForecastCache.Entry(sea.first, fetchedAt))
    WeatherWidget.update(context)
    return Fetched(forecast, sea?.second, fetchedAt)
}

/** The marine response, or null when it could not be had. */
private suspend fun fetchSea(place: Place): String? = try {
    OpenMeteo.sea(place)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
