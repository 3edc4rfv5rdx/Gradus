package xx.gradus.ui

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import xx.gradus.AppSettings
import xx.gradus.Day
import xx.gradus.MoonPass
import xx.gradus.NO_VALUE
import xx.gradus.PressureUnit
import xx.gradus.TempUnit
import xx.gradus.R
import xx.gradus.WindDirectionStyle
import xx.gradus.WindUnit
import xx.gradus.compassPoint
import xx.gradus.formatTemp
import xx.gradus.hoursMinutes
import xx.gradus.roundedTemp
import xx.gradus.sunProgress
import xx.gradus.windIn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

// ---------- Colours ----------

val WarmText = Color(0xFFE53935)
val ColdText = Color(0xFF2196F3)
private val SunArcColor = Color(0xFFFFB300)

/** Above zero red, below it blue, zero itself in the plain text colour — as the reading is rounded. */
@Composable
fun tempColor(celsius: Double): Color {
    val t = roundedTemp(celsius) ?: return LocalContentColor.current
    return when {
        t > 0 -> WarmText
        t < 0 -> ColdText
        else -> LocalContentColor.current
    }
}

// ---------- Text ----------

@Composable
fun TempText(celsius: Double, style: TextStyle, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    val unit by AppSettings.tempUnit.collectAsState()
    Text(formatTemp(celsius, unit), style = style, color = tempColor(celsius), modifier = modifier, textAlign = textAlign)
}

@Composable
fun windUnitLabel(unit: WindUnit): String = stringResource(windUnitRes(unit))

/** The wind unit's name, for text made outside a composable. */
fun windUnitRes(unit: WindUnit): Int = when (unit) {
    WindUnit.MS -> R.string.unit_ms
    WindUnit.KMH -> R.string.unit_kmh
}

@Composable
fun tempUnitLabel(unit: TempUnit): String = stringResource(
    when (unit) {
        TempUnit.CELSIUS -> R.string.unit_celsius
        TempUnit.FAHRENHEIT -> R.string.unit_fahrenheit
    },
)

@Composable
fun pressureUnitLabel(unit: PressureUnit): String = stringResource(
    when (unit) {
        PressureUnit.HPA -> R.string.unit_hpa
        PressureUnit.MMHG -> R.string.unit_mmhg
    },
)

/** "4" or "4–7" when the gusts are stronger than the wind itself. */
fun windSpeedText(unit: WindUnit, speed: Double, gusts: Double): String {
    val s = windIn(unit, speed) ?: return NO_VALUE
    val g = windIn(unit, gusts)
    return if (g != null && g > s) "$s–$g" else "$s"
}

@Composable
fun daylightText(seconds: Double): String {
    val (h, m) = hoursMinutes(seconds) ?: return NO_VALUE
    return stringResource(R.string.hours_minutes, h, m)
}

/** A sum of rain or snow in mm, one decimal in the user's notation. */
@Composable
fun precipitationText(mm: Double): String =
    if (mm.isNaN()) NO_VALUE else "${String.format(Locale.getDefault(), "%.1f", mm)} ${stringResource(R.string.unit_mm)}"

/** When the forecast was fetched: the time if today, the date otherwise. */
fun fetchedTimeText(fetchedAt: Long): String = DateUtils.formatSameDayTime(
    fetchedAt,
    System.currentTimeMillis(),
    java.text.DateFormat.SHORT,
    java.text.DateFormat.SHORT,
).toString()

val HourFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private val WeekdayFormat: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

/** Two letters in every language: "Mo" as narrow as "пн", so the week's column holds them all. */
private const val WEEKDAY_LETTERS = 2

/** The weekday as the week list writes it: "Fr", "Пт". */
fun weekdayShort(date: LocalDate): String =
    date.format(WeekdayFormat).take(WEEKDAY_LETTERS).replaceFirstChar { it.titlecase(Locale.getDefault()) }

// ---------- Wind ----------

/**
 * The wind's direction as the user chose to see it — an arrow along the way the
 * air moves, or the compass letters of where it comes from — then the speed.
 */
@Composable
fun WindView(
    direction: Double,
    speedText: String,
    style: WindDirectionStyle,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    arrowSize: Dp = 16.dp,
) {
    val point = compassPoint(direction)
    val letters = stringArrayResource(R.array.compass_points)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (point >= 0) {
            // The direction in a pill of the accent colour, so it stands apart from the speed.
            val scheme = MaterialTheme.colorScheme
            Box(
                Modifier
                    .background(scheme.primary, RoundedCornerShape(50))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides scheme.onPrimary) {
                    when (style) {
                        WindDirectionStyle.ARROW -> WindArrow(direction, arrowSize)
                        WindDirectionStyle.LETTERS -> Text(
                            letters[point],
                            style = textStyle,
                            color = scheme.onPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        Text(speedText, style = textStyle, maxLines = 1, softWrap = false)
    }
}


/** Drawn pointing up, then turned to where the wind goes: half a turn from where it comes from. */
@Composable
fun WindArrow(fromDegrees: Double, size: Dp) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(size).rotate((fromDegrees + 180.0).toFloat())) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.5f, 0f)
            lineTo(w * 0.9f, h * 0.85f)
            lineTo(w * 0.5f, h * 0.65f)
            lineTo(w * 0.1f, h * 0.85f)
            close()
        }
        drawPath(path, color)
    }
}

// ---------- Sun and moon ----------

/** Whether the sun rides the arc on [day] at [now], the place's local time: from just before sunrise to sunset. */
fun sunOnArc(day: Day, now: LocalDateTime): Boolean = sunProgressAt(day, now) != null

private fun sunProgressAt(day: Day, now: LocalDateTime): Float? =
    sunProgress(now.minuteOfEpoch(), day.sunrise?.minuteOfEpoch(), day.sunset?.minuteOfEpoch())

/**
 * Sunrise and sunset under an arc, the day's length inside it, and the sun on
 * the arc where it stands now. [now] is the place's local time.
 */
@Composable
fun SunArc(day: Day, now: LocalDateTime, modifier: Modifier = Modifier) {
    SkyArc(
        sunProgressAt(day, now),
        day.sunrise,
        day.sunset,
        SunArcColor,
        modifier,
        inside = { Text(daylightText(day.daylightSeconds), style = MaterialTheme.typography.bodyMedium) },
    ) { at -> drawSun(at) }
}

/**
 * The moon's pass at night, in the sun arc's place: moonrise and moonset under
 * the arc, the moon a plain disc on it where it stands now, and its phase large
 * inside, where the sun's arc has the day's length.
 */
@Composable
fun MoonArc(pass: MoonPass, elongation: Double, southern: Boolean, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurface
    SkyArc(
        pass.progress,
        pass.rise,
        pass.set,
        MaterialTheme.colorScheme.onSurfaceVariant,
        modifier,
        inside = {
            Canvas(Modifier.size(MOON_PHASE_SIZE)) {
                drawMoonPhase(center, size.minDimension / 2, elongation, southern, color)
            }
        },
    ) { at -> drawCircle(color, MOON_ON_ARC_RADIUS.toPx(), at) }
}

/**
 * An arc from rise to set with both times under it, the way so far drawn in
 * [trail] and [body] drawn where it stands at [progress]; [inside] shown under
 * the arc's top. Nothing rides the arc while [progress] is null.
 */
@Composable
private fun SkyArc(
    progress: Float?,
    rise: LocalDateTime?,
    set: LocalDateTime?,
    trail: Color,
    modifier: Modifier,
    inside: @Composable () -> Unit,
    body: DrawScope.(Offset) -> Unit,
) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(SUN_ARC_WIDTH).height(SUN_ARC_WIDTH / 2), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = 3.dp.toPx()
                // Half an ellipse: its ends over the outer ends of the times under it, its top
                // low enough to leave room above for the rays of the sun riding on it.
                val radiusX = size.width / 2 - stroke / 2
                val radiusY = size.height - 13.dp.toPx()
                val center = Offset(size.width / 2, size.height)
                fun arc(color: Color, sweep: Float) = drawArc(
                    color = color,
                    startAngle = 180f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radiusX, center.y - radiusY),
                    size = Size(radiusX * 2, radiusY * 2),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                arc(track, 180f)
                if (progress != null) {
                    arc(trail, 180f * progress)
                    // Parametric, as drawArc lays an angle out on an ellipse, so the body stays on the line.
                    val a = Math.toRadians(180.0 + 180.0 * progress)
                    this.body(Offset(center.x + radiusX * cos(a).toFloat(), center.y + radiusY * sin(a).toFloat()))
                }
            }
            inside()
        }
        Row(Modifier.width(SUN_ARC_WIDTH), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(rise?.format(HourFormat) ?: NO_VALUE, style = MaterialTheme.typography.bodyLarge)
            Text(set?.format(HourFormat) ?: NO_VALUE, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The sun with its rays round [at], 12dp to the rays' tips. */
private fun DrawScope.drawSun(at: Offset) {
    drawCircle(SunArcColor, radius = 6.dp.toPx(), center = at)
    repeat(SUN_RAYS) { i ->
        val ray = Math.toRadians(i * 360.0 / SUN_RAYS)
        val dx = cos(ray).toFloat()
        val dy = sin(ray).toFloat()
        drawLine(
            SunArcColor,
            Offset(at.x + dx * 8.5f.dp.toPx(), at.y + dy * 8.5f.dp.toPx()),
            Offset(at.x + dx * 12.dp.toPx(), at.y + dy * 12.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * The moon's disc of radius [r] outlined, its lit part filled: the limb on the
 * sun's side and the terminator, an ellipse whose half-width follows the phase.
 * Lit on the right while waxing as the northern hemisphere sees it, mirrored
 * south of the equator.
 */
private fun DrawScope.drawMoonPhase(c: Offset, r: Float, elongation: Double, southern: Boolean, color: Color) {
    val stroke = 1.5f.dp.toPx()
    val inner = r - stroke / 2
    drawCircle(color, inner, c, style = Stroke(stroke))
    val waxing = elongation < 180
    val side = if (waxing != southern) 1f else -1f
    // 1 at new moon, where the terminator lies on the lit limb; -1 at full, on the far one.
    val k = cos(Math.toRadians(elongation)).toFloat()
    val lit = Path().apply {
        for (i in 0..MOON_STEPS) {
            val t = Math.toRadians(-90.0 + 180.0 * i / MOON_STEPS)
            val x = c.x + side * inner * cos(t).toFloat()
            val y = c.y + inner * sin(t).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        for (i in MOON_STEPS downTo 0) {
            val t = Math.toRadians(-90.0 + 180.0 * i / MOON_STEPS)
            lineTo(c.x + side * inner * k * cos(t).toFloat(), c.y + inner * sin(t).toFloat())
        }
        close()
    }
    drawPath(lit, color)
}

private const val MOON_STEPS = 24

/** The moon on the arc: as large as the sun's disc. */
private val MOON_ON_ARC_RADIUS = 6.dp

/** The phase inside the moon's arc, as large as fits under it. */
private val MOON_PHASE_SIZE = 36.dp

/** The sun arc's width; the Now screen keeps this much room for it between wind and pressure. */
val SUN_ARC_WIDTH = 112.dp

private fun LocalDateTime.minuteOfEpoch(): Long =
    ChronoUnit.MINUTES.between(LocalDateTime.of(1970, 1, 1, 0, 0), this)

private const val SUN_RAYS = 8

// ---------- Temperature range ----------

private val TEMP_BAR_HEIGHT = 8.dp
private val ZERO_MARK_WIDTH = 2.dp
private val ZERO_MARK_OVERHANG = 2.dp

/**
 * One day's low to high on the week's common scale: the bar, filled grey, spans
 * the coldest to the warmest of the whole week, and the day's own range is
 * coloured over it by the rounded figures: all blue when the high is below zero, all red when the low is above it, split at zero when it spans it; a thin black mark crosses the bar at zero.
 */
@Composable
fun TempRangeBar(min: Double, max: Double, weekMin: Double, weekMax: Double, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.height(TEMP_BAR_HEIGHT + ZERO_MARK_OVERHANG * 2)) {
        val overhang = ZERO_MARK_OVERHANG.toPx()
        val barHeight = TEMP_BAR_HEIGHT.toPx()
        val r = CornerRadius(barHeight / 2)
        drawRoundRect(track, topLeft = Offset(0f, overhang), size = Size(size.width, barHeight), cornerRadius = r)
        if (min.isNaN() || max.isNaN() || weekMin.isNaN() || weekMax.isNaN()) return@Canvas
        val span = (weekMax - weekMin).takeIf { it > 0 } ?: 1.0
        val start = ((min - weekMin) / span).toFloat().coerceIn(0f, 1f) * size.width
        val end = ((max - weekMin) / span).toFloat().coerceIn(0f, 1f) * size.width
        val width = (end - start).coerceAtLeast(barHeight)
        val left = start.coerceAtMost(size.width - width)
        val zero = (((0.0 - weekMin) / span).toFloat().coerceIn(0f, 1f) * size.width).coerceIn(left, left + width)
        val segment = Path().apply {
            addRoundRect(RoundRect(left, overhang, left + width, overhang + barHeight, r))
        }
        val cold = (roundedTemp(min) ?: 0) < 0
        val warm = (roundedTemp(max) ?: 0) > 0
        clipPath(segment) {
            when {
                cold && warm -> {
                    drawRect(ColdText, topLeft = Offset(left, overhang), size = Size(zero - left, barHeight))
                    drawRect(WarmText, topLeft = Offset(zero, overhang), size = Size(left + width - zero, barHeight))
                }
                cold -> drawRect(ColdText, topLeft = Offset(left, overhang), size = Size(width, barHeight))
                warm -> drawRect(WarmText, topLeft = Offset(left, overhang), size = Size(width, barHeight))
                else -> drawRect(neutral, topLeft = Offset(left, overhang), size = Size(width, barHeight))
            }
        }
        val markWidth = ZERO_MARK_WIDTH.toPx()
        if (weekMin <= 0.0 && weekMax >= 0.0) {
            val x = (((0.0 - weekMin) / span).toFloat() * size.width - markWidth / 2).coerceIn(0f, size.width - markWidth)
            drawRect(Color.Black, topLeft = Offset(x, 0f), size = Size(markWidth, size.height))
        }
    }
}

// ---------- Precipitation ----------

/** Rain or snow under this much is not worth a mention. */
private const val NOTABLE_PRECIPITATION_MM = 0.1

/**
 * "1,3 mm" on the accent colour, as the wind's letters are; a plain grey "0"
 * centred in the column when it stays dry; nothing when the service sent no amount.
 */
@Composable
fun PrecipitationPill(mm: Double) {
    if (mm.isNaN()) return
    if (mm < NOTABLE_PRECIPITATION_MM) {
        Text(
            "0",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        )
        return
    }
    Text(
        precipitationText(mm),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// ---------- Layout ----------

/**
 * A value over its caption, as the cells under the big temperature are laid out:
 * the caption centred under the value, the pair placed in the cell by [alignment].
 */
@Composable
fun ValueCell(
    caption: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    value: @Composable () -> Unit,
) {
    Column(
        modifier.padding(horizontal = 4.dp).wrapContentWidth(alignment),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        value()
        Text(
            caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
