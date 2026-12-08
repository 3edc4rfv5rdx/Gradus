package xx.gradus

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/*
 * The forecast as Open-Meteo returns it, in the place's own local time
 * (the request asks for timezone=auto). A value the service sent as null is
 * NaN here, and every formatter writes NaN as a dash — the service leaves
 * gaps, for instance precipitation probability past the models' range.
 */

data class Current(
    val time: LocalDateTime,
    val temp: Double,
    val feelsLike: Double,
    val humidity: Double,
    val precipitation: Double,
    val code: Int,
    val windSpeed: Double,
    val windDirection: Double,
    val windGusts: Double,
    val isDay: Boolean,
    /** Reduced to sea level, hPa: what a forecast in hPa means. */
    val pressureSeaLevel: Double,
    /** At the place's own height, hPa: what a forecast in mmHg means. */
    val pressureSurface: Double,
)

data class Hour(
    val time: LocalDateTime,
    val temp: Double,
    val humidity: Double,
    /** Rain and snow together over the hour, mm. */
    val precipitation: Double,
    val code: Int,
    val windSpeed: Double,
    val windDirection: Double,
    val windGusts: Double,
    val isDay: Boolean,
    /** As in [Current]; NaN in a forecast cached before the hours carried pressure. */
    val pressureSeaLevel: Double,
    val pressureSurface: Double,
    /** NaN in a forecast cached before the hours carried it. */
    val uvIndex: Double,
)

data class Day(
    val date: LocalDate,
    val code: Int,
    val tempMax: Double,
    val tempMin: Double,
    val precipitationSum: Double,
    /** Null where the sun does not rise or set that day. */
    val sunrise: LocalDateTime?,
    val sunset: LocalDateTime?,
    val daylightSeconds: Double,
    val uvIndexMax: Double,
    val humidityMean: Double,
)

data class Forecast(
    val current: Current,
    val hours: List<Hour>,
    val days: List<Day>,
    /** The forecast's grid point, NaN if the service left it out; the moon is worked out for it. */
    val latitude: Double,
    val longitude: Double,
    /** The place's offset from UTC at the time of the request; null if the service left it out. */
    val utcOffset: ZoneOffset?,
) {

    /** The next [count] hours, starting with the one the current reading falls in. */
    fun hoursAhead(count: Int = HOURS_AHEAD): List<Hour> {
        val from = current.time.truncatedTo(ChronoUnit.HOURS)
        return hours.filter { !it.time.isBefore(from) }.take(count)
    }

    /**
     * The hourly list at [step]: for one hour the hours as they are, otherwise
     * the windows of [step] hours from midnight on, from the one the current
     * reading falls in, as many as cover [HOURS_AHEAD] hours.
     */
    fun hoursAhead(step: HourStep): List<Hour> {
        if (step == HourStep.ONE) return hoursAhead()
        val from = current.time.truncatedTo(ChronoUnit.HOURS)
        return hours
            .groupBy { it.time.toLocalDate() to it.time.hour / step.hours }
            .values
            .filter { !it.last().time.isBefore(from) }
            .take(HOURS_AHEAD / step.hours)
            .map(::mergeHours)
    }

    fun day(date: LocalDate): Day? = days.firstOrNull { it.date == date }

    /** The hours of [date], midnight to midnight. */
    fun hoursOf(date: LocalDate): List<Hour> = hours.filter { it.time.toLocalDate() == date }

    /**
     * The weather at [now], the place's time: the current reading while its hour
     * lasts, then the forecast hour [now] falls in; null outside the forecast.
     */
    fun readingAt(now: LocalDateTime): Reading? {
        val hour = now.truncatedTo(ChronoUnit.HOURS)
        if (current.time.truncatedTo(ChronoUnit.HOURS) == hour) return Reading(current.temp, current.code, current.isDay)
        return hours.firstOrNull { it.time == hour }?.let { Reading(it.temp, it.code, it.isDay) }
    }
}

/** The weather at one moment, as the widget shows it. */
data class Reading(val temp: Double, val code: Int, val isDay: Boolean)

/** The time at the place now: the phone's own zone when the forecast did not say the place's. */
fun placeNow(offset: ZoneOffset?): LocalDateTime =
    if (offset != null) LocalDateTime.now(offset) else LocalDateTime.now()

/**
 * Several hours as one: the window's start for the time, the mean temperature,
 * humidity, wind and pressure, the sum of the precipitation, the strongest gust and UV, the worst
 * weather code, the wind direction of the windiest hour, day or night as at the middle.
 */
fun mergeHours(window: List<Hour>): Hour {
    fun mean(of: (Hour) -> Double): Double =
        window.map(of).filterNot { it.isNaN() }.takeIf { it.isNotEmpty() }?.average() ?: Double.NaN
    fun sum(of: (Hour) -> Double): Double =
        window.map(of).filterNot { it.isNaN() }.takeIf { it.isNotEmpty() }?.sum() ?: Double.NaN
    val windiest = window.filterNot { it.windSpeed.isNaN() }.maxByOrNull { it.windSpeed } ?: window.first()
    return Hour(
        time = window.first().time,
        temp = mean { it.temp },
        humidity = mean { it.humidity },
        precipitation = sum { it.precipitation },
        code = window.maxBy { codeRank(it.code) }.code,
        windSpeed = mean { it.windSpeed },
        windDirection = windiest.windDirection,
        windGusts = window.map { it.windGusts }.filterNot { it.isNaN() }.maxOrNull() ?: Double.NaN,
        isDay = window[window.size / 2].isDay,
        pressureSeaLevel = mean { it.pressureSeaLevel },
        pressureSurface = mean { it.pressureSurface },
        uvIndex = window.map { it.uvIndex }.filterNot { it.isNaN() }.maxOrNull() ?: Double.NaN,
    )
}

/** How far the hourly list looks ahead. */
const val HOURS_AHEAD = 48

/** Days in the week list, today included. */
const val FORECAST_DAYS = 7

/** No weather code: the service sent null. Shown as an unknown sky. */
const val NO_CODE = -1

/** Reads a forecast response; throws [org.json.JSONException] on a malformed one. */
fun parseForecast(text: String): Forecast {
    val root = JSONObject(text)

    val c = root.getJSONObject("current")
    val current = Current(
        time = LocalDateTime.parse(c.getString("time")),
        temp = c.num("temperature_2m"),
        feelsLike = c.num("apparent_temperature"),
        humidity = c.num("relative_humidity_2m"),
        precipitation = c.num("precipitation"),
        code = c.optInt("weather_code", NO_CODE),
        windSpeed = c.num("wind_speed_10m"),
        windDirection = c.num("wind_direction_10m"),
        windGusts = c.num("wind_gusts_10m"),
        isDay = c.optInt("is_day", 1) == 1,
        pressureSeaLevel = c.num("pressure_msl"),
        pressureSurface = c.num("surface_pressure"),
    )

    val h = root.getJSONObject("hourly")
    val hourTimes = h.getJSONArray("time")
    val hours = (0 until hourTimes.length()).map { i ->
        Hour(
            time = LocalDateTime.parse(hourTimes.getString(i)),
            temp = h.numAt("temperature_2m", i),
            humidity = h.numAt("relative_humidity_2m", i),
            precipitation = h.numAt("precipitation", i),
            code = h.codeAt("weather_code", i),
            windSpeed = h.numAt("wind_speed_10m", i),
            windDirection = h.numAt("wind_direction_10m", i),
            windGusts = h.numAt("wind_gusts_10m", i),
            isDay = h.optJSONArray("is_day")?.optInt(i, 1) != 0,
            pressureSeaLevel = h.numAt("pressure_msl", i),
            pressureSurface = h.numAt("surface_pressure", i),
            uvIndex = h.numAt("uv_index", i),
        )
    }

    val d = root.getJSONObject("daily")
    val dayDates = d.getJSONArray("time")
    val days = (0 until dayDates.length()).map { i ->
        Day(
            date = LocalDate.parse(dayDates.getString(i)),
            code = d.codeAt("weather_code", i),
            tempMax = d.numAt("temperature_2m_max", i),
            tempMin = d.numAt("temperature_2m_min", i),
            precipitationSum = d.numAt("precipitation_sum", i),
            sunrise = d.timeAt("sunrise", i),
            sunset = d.timeAt("sunset", i),
            daylightSeconds = d.numAt("daylight_duration", i),
            uvIndexMax = d.numAt("uv_index_max", i),
            humidityMean = d.numAt("relative_humidity_2m_mean", i),
        )
    }

    val offset = if (root.has("utc_offset_seconds")) {
        runCatching { ZoneOffset.ofTotalSeconds(root.getInt("utc_offset_seconds")) }.getOrNull()
    } else {
        null
    }
    return Forecast(current, hours, days, root.num("latitude"), root.num("longitude"), offset)
}

/**
 * The sea temperature in a marine response, Celsius; NaN inland, where the
 * service sends null. Throws [org.json.JSONException] on a malformed response.
 */
fun parseSeaTemp(text: String): Double = JSONObject(text).getJSONObject("current").num("sea_surface_temperature")

// org.json's optDouble already turns a null or a missing key into NaN.
private fun JSONObject.num(key: String): Double = optDouble(key, Double.NaN)

private fun JSONObject.numAt(key: String, i: Int): Double =
    optJSONArray(key)?.optDouble(i, Double.NaN) ?: Double.NaN

private fun JSONObject.codeAt(key: String, i: Int): Int {
    val array: JSONArray = optJSONArray(key) ?: return NO_CODE
    return if (array.isNull(i)) NO_CODE else array.optInt(i, NO_CODE)
}

private fun JSONObject.timeAt(key: String, i: Int): LocalDateTime? {
    val array = optJSONArray(key) ?: return null
    if (array.isNull(i)) return null
    return array.optString(i).takeIf { it.isNotEmpty() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
}
