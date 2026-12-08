package xx.gradus

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * What the morning notification says, worked out from the forecast. Free of
 * Android, so the tests can run it; the words are joined on where it is posted.
 */

/** What falls, as the notification names it. */
enum class Falling { RAIN, SLEET, SNOW }

/** An hour's precipitation counts from this much, mm. */
private const val WET_MM = 0.1

/** The night watched for frost: from this hour today … */
private const val NIGHT_FROM_HOUR = 18

/** … to this hour tomorrow. */
private const val NIGHT_UNTIL_HOUR = 9

/** Gusts worth a word, m/s. */
private const val STRONG_GUSTS_MS = 15.0

/** A change in the daily high worth a word, Celsius. */
private const val SHARP_CHANGE_C = 7.0

/** The facts for one morning; each null when there is nothing to say of it. */
data class MorningNotice(
    /** What falls first for the rest of today, and the hour it starts. */
    val falling: Pair<Falling, LocalDateTime>?,
    /** The night's low, Celsius, when it is below zero as rounded. */
    val frost: Double?,
    /** The strongest gust for the rest of today, m/s, when it is strong. */
    val gusts: Double?,
    /** Tomorrow's high less today's, Celsius, when the change is sharp. */
    val tomorrowChange: Double?,
) {
    val isEmpty: Boolean get() = falling == null && frost == null && gusts == null && tomorrowChange == null
}

/** The notice at [now], the place's time. */
fun morningNotice(forecast: Forecast, now: LocalDateTime): MorningNotice {
    val today = now.toLocalDate()
    val ahead = forecast.hoursOf(today).filter { !it.time.isBefore(now.truncatedTo(ChronoUnit.HOURS)) }
    val wet = ahead.firstOrNull { it.precipitation >= WET_MM }
    val nightFrom = today.atTime(NIGHT_FROM_HOUR, 0)
    val nightUntil = today.plusDays(1).atTime(NIGHT_UNTIL_HOUR, 0)
    val nightLow = forecast.hours
        .filter { !it.time.isBefore(nightFrom) && it.time.isBefore(nightUntil) }
        .map { it.temp }
        .filterNot { it.isNaN() }
        .minOrNull()
    val gust = ahead.map { it.windGusts }.filterNot { it.isNaN() }.maxOrNull()
    // NaN on either side makes the difference NaN, and NaN is never sharp.
    val change = (forecast.day(today.plusDays(1))?.tempMax ?: Double.NaN) - (forecast.day(today)?.tempMax ?: Double.NaN)
    return MorningNotice(
        falling = wet?.let { fallingOf(it.code) to it.time },
        frost = nightLow?.takeIf { it.roundToInt() < 0 },
        gusts = gust?.takeIf { it >= STRONG_GUSTS_MS },
        tomorrowChange = change.takeIf { abs(it) >= SHARP_CHANGE_C },
    )
}

/** Snow and sleet by their codes; anything else that leaves water, a shower or a storm, is rain. */
private fun fallingOf(code: Int): Falling = when (skyOf(code)) {
    Sky.SNOW -> Falling.SNOW
    Sky.SLEET -> Falling.SLEET
    else -> Falling.RAIN
}
