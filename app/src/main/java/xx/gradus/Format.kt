package xx.gradus

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Numbers as the screens write them. Free of Android, so the tests can run them;
 * the words around them (units, compass letters) are string resources and are
 * joined on in the UI.
 */

/** How old a forecast may be before opening the app fetches a new one. */
const val STALE_AFTER_MS = 15 * 60 * 1000L

/** No data yet, too old, or the clock went back past the fetch. */
fun isStale(fetchedAt: Long, now: Long): Boolean =
    fetchedAt <= 0L || now < fetchedAt || now - fetchedAt >= STALE_AFTER_MS

/** The dash every missing value is written as. */
const val NO_VALUE = "—"

/**
 * Whole degrees Celsius; null for a value the service did not send. Celsius
 * whatever unit is shown: the colour says above or below freezing.
 */
fun roundedTemp(celsius: Double): Int? = if (celsius.isNaN()) null else celsius.roundToInt()

/** The data always comes in Celsius; Fahrenheit is worked out for display. */
enum class TempUnit { CELSIUS, FAHRENHEIT }

/**
 * "+3°", "−2°", "0°" in Celsius, the sign spelled out and a true minus rather
 * than a hyphen; in Fahrenheit, where zero means nothing in particular, a plus
 * would only be noise and is left off: "37°", "−4°".
 */
fun formatTemp(celsius: Double, unit: TempUnit): String = formatDegrees(tempIn(unit, celsius), unit)

/** Celsius in [unit], unrounded; NaN stays NaN. */
fun tempIn(unit: TempUnit, celsius: Double): Double = when (unit) {
    TempUnit.CELSIUS -> celsius
    TempUnit.FAHRENHEIT -> celsius * 9 / 5 + 32
}

/** A difference of [celsius] degrees in [unit]: Fahrenheit degrees are smaller. */
fun tempDeltaIn(unit: TempUnit, celsius: Double): Double = when (unit) {
    TempUnit.CELSIUS -> celsius
    TempUnit.FAHRENHEIT -> celsius * 9 / 5
}

/** A temperature already in [unit], written as [formatTemp] writes it. */
fun formatDegrees(degrees: Double, unit: TempUnit): String {
    if (degrees.isNaN()) return NO_VALUE
    val t = degrees.roundToInt()
    return when {
        t < 0 -> "−${-t}°"
        t > 0 && unit == TempUnit.CELSIUS -> "+$t°"
        else -> "$t°"
    }
}

enum class WindUnit(val perMs: Double) { MS(1.0), KMH(3.6) }

/** How many hours one row of the hourly list covers; the windows start at 0, 3, 6 … o'clock. */
enum class HourStep(val hours: Int) { ONE(1), THREE(3) }

/**
 * Pressure units, each with the reading it is customarily given as: hPa reduced
 * to sea level, as in synoptic reports, and mmHg at the place's own height, as
 * the post-Soviet forecasts give it (about 745 rather than 760 in a city 150 m up).
 */
enum class PressureUnit { HPA, MMHG }

private const val MMHG_PER_HPA = 0.750062

/** The pressure to show in [unit], whole; null for a missing value. */
fun pressureIn(unit: PressureUnit, seaLevelHpa: Double, surfaceHpa: Double): Int? {
    val value = pressureValue(unit, seaLevelHpa, surfaceHpa)
    return if (value.isNaN()) null else value.roundToInt()
}

/** The pressure in [unit], unrounded: the reading the unit is given as, converted; NaN for a missing value. */
fun pressureValue(unit: PressureUnit, seaLevelHpa: Double, surfaceHpa: Double): Double = when (unit) {
    PressureUnit.HPA -> seaLevelHpa
    PressureUnit.MMHG -> surfaceHpa * MMHG_PER_HPA
}

/** Standard pressure at sea level, hPa. */
private const val NORMAL_HPA = 1013.25

/**
 * The normal pressure in [unit]: the standard at sea level, and for the reading
 * at the place's height the same carried up by the ratio of a reading at the
 * place to its sea-level one, so a city 150 m up has its normal near 746 mmHg,
 * not 760; NaN for a missing reading.
 */
fun normalPressure(unit: PressureUnit, seaLevelHpa: Double, surfaceHpa: Double): Double =
    pressureValue(unit, NORMAL_HPA, NORMAL_HPA * surfaceHpa / seaLevelHpa)

/** What the wind's direction is shown as. */
enum class WindDirectionStyle { ARROW, LETTERS }

/** Wind speed in [unit], whole numbers; null for a missing value. */
fun windIn(unit: WindUnit, metresPerSecond: Double): Int? =
    if (metresPerSecond.isNaN()) null else (metresPerSecond * unit.perMs).roundToInt()

/**
 * A chart's scale: from [bottom] to [top] in steps of [step], each a round
 * value, the range just wide enough for the values it was made for.
 */
data class Scale(val bottom: Double, val top: Double, val step: Double) {
    val ticks: List<Double> get() {
        val count = ((top - bottom) / step).roundToInt()
        return (0..count).map { bottom + it * step }
    }
}

/** The steps a scale may take within a power of ten; 3 so a frost reads −6, −3, 0, +3. */
private val SCALE_STEPS = doubleArrayOf(1.0, 2.0, 3.0, 5.0, 10.0)

/**
 * The smallest round step, no finer than [minStep], that covers [lo]..[hi] in
 * at most [maxIntervals] steps, the ends moved out to the steps either side.
 * A flat range is widened by a step each way, so its line has room.
 */
fun niceScale(lo: Double, hi: Double, minStep: Double, maxIntervals: Int = 4): Scale {
    require(lo.isFinite() && hi.isFinite() && lo <= hi && minStep > 0) { "bad range $lo..$hi by $minStep" }
    var magnitude = minStep
    while (true) {
        for (m in SCALE_STEPS) {
            val step = m * magnitude
            if (step < minStep) continue
            var bottom = floor(lo / step + SCALE_EPSILON) * step
            var top = ceil(hi / step - SCALE_EPSILON) * step
            if (top <= bottom) {
                bottom -= step
                top += step
            }
            if ((top - bottom) / step <= maxIntervals + SCALE_EPSILON) return Scale(bottom, top, step)
        }
        magnitude *= 10
    }
}

/** Slack against floating-point noise, so 0.3 / 0.1 counts as 3 steps, not 3.0000000000000004. */
private const val SCALE_EPSILON = 1e-9

/**
 * The eight-point compass sector the wind blows from: 0 north, 1 north-east,
 * on clockwise to 7 north-west. -1 for a missing direction.
 */
fun compassPoint(degrees: Double): Int {
    if (degrees.isNaN()) return -1
    return Math.floorMod((degrees / 45.0).roundToInt(), 8)
}

/** A percentage, whole; null for a missing value. */
fun percent(value: Double): Int? = if (value.isNaN()) null else value.roundToInt().coerceIn(0, 100)

/** Daylight split into hours and minutes, rounded to the minute; null for a missing value. */
fun hoursMinutes(seconds: Double): Pair<Int, Int>? {
    if (seconds.isNaN() || seconds < 0) return null
    val minutes = (seconds / 60).roundToInt()
    return minutes / 60 to minutes % 60
}

/** How long before sunrise the sun already takes the arc, waiting at its start. */
const val SUN_LEAD_MINUTES = 15

/**
 * How far the sun is along today's arc, 0 at sunrise and 1 at sunset, and 0 in
 * the [SUN_LEAD_MINUTES] before sunrise; null earlier, after sunset, or on a
 * day without both.
 */
fun sunProgress(nowMinute: Long, sunriseMinute: Long?, sunsetMinute: Long?): Float? {
    if (sunriseMinute == null || sunsetMinute == null || sunsetMinute <= sunriseMinute) return null
    if (nowMinute < sunriseMinute - SUN_LEAD_MINUTES || nowMinute > sunsetMinute) return null
    if (nowMinute < sunriseMinute) return 0f
    return (nowMinute - sunriseMinute).toFloat() / (sunsetMinute - sunriseMinute)
}
