package xx.gradus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import xx.gradus.AppSettings
import xx.gradus.Day
import xx.gradus.Forecast
import xx.gradus.Hour
import xx.gradus.R
import xx.gradus.Scale
import xx.gradus.formatDegrees
import xx.gradus.niceScale
import xx.gradus.normalPressure
import xx.gradus.pressureValue
import xx.gradus.tempIn
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** How a series is drawn. */
private enum class Mark {
    LINE,
    DASHED,
    /** A line warm above zero and cold below, as the chart's zero band says; the chart marks zero. */
    TEMPERATURE,
    /** A bar per hour standing on zero. */
    BARS,
}

/** One series of a chart: the hour of the day against the value in the unit shown, NaN where the service left a gap. */
private class Series(val points: List<Pair<Float, Double>>, val color: Color, val mark: Mark = Mark.LINE)

/** Celsius either side of zero where the line is drawn in the plain colour: narrower than the figures' rounding, so the line turns warm or cold sooner. */
private const val ZERO_BAND = 0.3

/** The x axis runs from the day's first hour to its last. */
private const val LAST_HOUR = 23f

/** The hours marked under each chart, with a grid line over them. */
private val AXIS_HOURS = (0..23 step 3).toList()

/** How much nearer the screen's sides the charts stand than the title and the captions. */
private val CHART_EDGE_GAIN = 8.dp

private val CHART_HEIGHT = 96.dp

/** The temperature chart is taller: it is the one looked at first. */
private val TEMP_CHART_HEIGHT = 128.dp

/** The room one scale figure needs: a chart has as many steps as fit between its insets. */
private val TICK_PITCH = 24.dp
private val LABEL_WIDTH = 48.dp

/** Between a scale figure and the chart's edge. */
private val LABEL_GAP = 6.dp
private val LINE_WIDTH = 3.dp

/**
 * How far the top and bottom steps stand in from the chart's edges: half a
 * figure's height, so every figure centres on its line and none is pushed in
 * off it, and the figures stand evenly spaced.
 */
private val SCALE_INSET = 12.dp
private val GRID_WIDTH = 1.dp
private const val GRID_ALPHA = 0.45f
private val NOW_WIDTH = 2.dp
private val DASH = 6.dp
private val DASH_GAP = 4.dp
private const val GUSTS_ALPHA = 0.7f
/** The line a chart marks as its reference: zero on the temperature, the normal on the pressure. */
private val REFERENCE_WIDTH = 1.5.dp

/** On a dark background a series colour is lit to full and loses a little of its saturation, so it glows. */
private const val DARK_SATURATION = 0.85f

/** On a light one it is taken down to this brightness and its saturation kept, so it stays vivid and deep. */
private const val LIGHT_VALUE = 0.75f

/**
 * A series colour pushed away from the background in brightness and kept in
 * colour, so the lines stand out in either theme.
 */
@Composable
private fun bright(color: Color): Color {
    val dark = darkBackground()
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    if (dark) {
        hsv[1] *= DARK_SATURATION
        hsv[2] = 1f
    } else {
        hsv[2] = minOf(hsv[2], LIGHT_VALUE)
    }
    return Color(android.graphics.Color.HSVToColor(hsv)).copy(alpha = color.alpha)
}

@Composable
private fun darkBackground(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

private fun hueOf(color: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[0]
}

private val NowLilacDark = Color(0xFFB388FF)
private val NowLilacLight = Color(0xFF7E57C2)

/** Hue degrees within which the accent reads as the lilac too. */
private const val LILAC_CLASH_DEGREES = 30f

/**
 * The line at the current time: lilac, apart from the data's red, blue and
 * accent; in the text colour when the accent is itself near lilac.
 */
@Composable
private fun nowLineColor(): Color {
    val lilac = if (darkBackground()) NowLilacDark else NowLilacLight
    val apart = abs(hueOf(MaterialTheme.colorScheme.primary) - hueOf(lilac)).let { minOf(it, 360f - it) }
    return if (apart < LILAC_CLASH_DEGREES) MaterialTheme.colorScheme.onSurface else lilac
}

/** A bar's share of the room between two hours. */
private const val BAR_SHARE = 0.6f

/**
 * The forecast's days hour by hour, a swipe left or right to the next or the
 * previous one, opened on [day]. The title follows the page.
 */
@Composable
fun DayChartsDialog(forecast: Forecast, day: Day, onDismiss: () -> Unit) {
    val days = forecast.days
    val pager = rememberPagerState(initialPage = days.indexOf(day).coerceAtLeast(0)) { days.size }
    val shown = days.getOrNull(pager.currentPage) ?: day

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                    Text(
                        "${weekdayShort(shown.date)}, ${shown.date.format(DayTitleFormat)}",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                HorizontalPager(pager, Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) { page ->
                    DayCharts(forecast, days[page])
                }
            }
        }
    }
}

/**
 * One day hour by hour: temperature, precipitation, empty on a dry day, wind with
 * its gusts, humidity, pressure and the UV index, each a small chart over the same hours, in
 * the units picked in Settings. On today a line marks the current reading's time.
 */
@Composable
private fun DayCharts(forecast: Forecast, day: Day) {
    val tempUnit by AppSettings.tempUnit.collectAsState()
    val windUnit by AppSettings.windUnit.collectAsState()
    val pressureUnit by AppSettings.pressureUnit.collectAsState()
    val hours = remember(forecast, day) { forecast.hoursOf(day.date) }
    val now = forecast.current.time
    val nowAt = if (now.toLocalDate() == day.date) hourOfDay(now) else null
    fun series(of: (Hour) -> Double) = hours.map { hourOfDay(it.time) to of(it) }
    val line = bright(MaterialTheme.colorScheme.primary)

    // The charts take the screen's edges closer; the title and the captions keep their usual margin.
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp - CHART_EDGE_GAIN, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Chart(
            "${stringResource(R.string.temperature)}, ${tempUnitLabel(tempUnit)}",
            listOf(Series(series { tempIn(tempUnit, it.temp) }, line, Mark.TEMPERATURE)),
            nowAt,
            minStep = 1.0,
            height = TEMP_CHART_HEIGHT,
            reference = tempIn(tempUnit, 0.0),
            zeroBand = tempIn(tempUnit, -ZERO_BAND)..tempIn(tempUnit, ZERO_BAND),
        ) { formatDegrees(it, tempUnit) }
        Chart(
            "${stringResource(R.string.precipitation)}, ${stringResource(R.string.unit_mm)}",
            listOf(Series(series { it.precipitation }, bright(RainText), Mark.BARS)),
            nowAt,
            minStep = 0.1,
        ) { String.format(Locale.getDefault(), "%.1f", it) }
        // The gusts dashed and paler, under the wind's own line.
        Chart(
            "${stringResource(R.string.wind_and_gusts)}, ${windUnitLabel(windUnit)}",
            listOf(
                Series(series { it.windGusts * windUnit.perMs }, line.copy(alpha = GUSTS_ALPHA), Mark.DASHED),
                Series(series { it.windSpeed * windUnit.perMs }, line),
            ),
            nowAt,
            minStep = 1.0,
        ) { "${it.roundToInt()}" }
        Chart(
            "${stringResource(R.string.humidity)}, %",
            listOf(Series(series { it.humidity }, line)),
            nowAt,
            minStep = 5.0,
        ) { "${it.roundToInt()}" }
        Chart(
            "${stringResource(R.string.pressure)}, ${pressureUnitLabel(pressureUnit)}",
            listOf(Series(series { pressureValue(pressureUnit, it.pressureSeaLevel, it.pressureSurface) }, line)),
            nowAt,
            minStep = 1.0,
            reference = normalPressure(pressureUnit, forecast.current.pressureSeaLevel, forecast.current.pressureSurface),
        ) { "${it.roundToInt()}" }
        Chart(
            stringResource(R.string.uv_index),
            listOf(Series(series { it.uvIndex }, line)),
            nowAt,
            minStep = 1.0,
        ) { "${it.roundToInt()}" }
    }
}

/** The date after the short weekday: "Fr, 4 December", "Пт, 4 декабря". */
private val DayTitleFormat: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())

private fun hourOfDay(time: LocalDateTime): Float = time.hour + time.minute / 60f

/** Where [v] falls on a chart [h] high, the ends [inset] from its edges. */
private fun scaleY(v: Double, scale: Scale, h: Float, inset: Float): Float =
    (inset + (1 - (v - scale.bottom) / (scale.top - scale.bottom)) * (h - 2 * inset)).toFloat()

/**
 * A caption, the chart on a scale of round steps with each step's figure beside
 * it, the hours under it. A [reference], in the unit shown, is marked bolder
 * than the steps when it falls on the scale. With a [zeroBand], a TEMPERATURE
 * line is plain inside it and warm or cold outside. Bars count from zero, up to a
 * step at least, so a chart of nothing but zeros stands empty on zero.
 */
@Composable
private fun Chart(
    caption: String,
    series: List<Series>,
    nowAt: Float?,
    minStep: Double,
    height: Dp = CHART_HEIGHT,
    reference: Double? = null,
    zeroBand: ClosedFloatingPointRange<Double>? = null,
    label: (Double) -> String,
) {
    val values = series.flatMap { s -> s.points.map { it.second } }.filterNot { it.isNaN() }
    val bars = series.any { it.mark == Mark.BARS }
    val lo = values.minOrNull()?.let { if (bars) minOf(it, 0.0) else it }
    val hi = values.maxOrNull()?.let { if (bars) maxOf(it, minStep) else it }
    val scale = if (lo != null && hi != null) {
        niceScale(lo, hi, minStep, maxIntervals = ((height - SCALE_INSET * 2) / TICK_PITCH).toInt().coerceAtLeast(1))
    } else {
        null
    }
    val ticks = scale?.ticks.orEmpty()
    // The text colour, faded: a theme's outline tones all but vanish on its background.
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = GRID_ALPHA)
    val nowColor = nowLineColor()
    val referenceColor = MaterialTheme.colorScheme.onSurface
    val warm = bright(WarmText)
    val cold = bright(ColdText)
    val figures = MaterialTheme.typography.bodyLarge
    Column {
        Text(caption, Modifier.padding(start = CHART_EDGE_GAIN), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.padding(top = 4.dp).height(height)) {
            // Each step's figure centred on its line, right-aligned against the chart.
            Layout(
                content = { for (t in ticks) Text(label(t), style = figures) },
                modifier = Modifier.width(LABEL_WIDTH).fillMaxHeight(),
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(Constraints()) }
                val h = constraints.maxHeight
                layout(constraints.maxWidth, h) {
                    if (scale != null) {
                        placeables.forEachIndexed { i, p ->
                            val y = scaleY(ticks[i], scale, h.toFloat(), SCALE_INSET.toPx()) - p.height / 2f
                            p.place(constraints.maxWidth - p.width - LABEL_GAP.roundToPx(), y.roundToInt())
                        }
                    }
                }
            }
            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                val w = size.width
                val h = size.height
                val gridPx = GRID_WIDTH.toPx()
                val inset = SCALE_INSET.toPx()
                for (hour in AXIS_HOURS) {
                    val x = hour / LAST_HOUR * w
                    drawLine(grid, Offset(x, 0f), Offset(x, h), gridPx)
                }
                if (scale == null) {
                    drawLine(grid, Offset(0f, 0f), Offset(w, 0f), gridPx)
                    drawLine(grid, Offset(0f, h), Offset(w, h), gridPx)
                } else {
                    fun y(v: Double) = scaleY(v, scale, h, inset)
                    for (t in ticks) drawLine(grid, Offset(0f, y(t)), Offset(w, y(t)), gridPx)
                    if (reference != null && reference >= scale.bottom && reference <= scale.top) {
                        drawLine(referenceColor, Offset(0f, y(reference)), Offset(w, y(reference)), REFERENCE_WIDTH.toPx())
                    }
                    for (s in series) {
                        if (s.mark == Mark.BARS) {
                            val barWidth = w / LAST_HOUR * BAR_SHARE
                            val floor = y(0.0)
                            for ((t, v) in s.points) {
                                if (v.isNaN() || v <= 0) continue
                                val left = (t / LAST_HOUR * w - barWidth / 2).coerceIn(0f, w - barWidth)
                                val top = y(v)
                                drawRect(s.color, Offset(left, top), Size(barWidth, floor - top))
                            }
                            continue
                        }
                        val path = Path()
                        var drawing = false
                        for ((t, v) in s.points) {
                            if (v.isNaN()) {
                                drawing = false
                                continue
                            }
                            val x = t / LAST_HOUR * w
                            if (drawing) path.lineTo(x, y(v)) else path.moveTo(x, y(v))
                            drawing = true
                        }
                        val effect = if (s.mark == Mark.DASHED) {
                            PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH_GAP.toPx()))
                        } else {
                            null
                        }
                        val stroke = Stroke(LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)
                        if (s.mark == Mark.TEMPERATURE && zeroBand != null) {
                            // Hard stops: warm down to the band, plain through it, cold below.
                            val warmEnd = (y(zeroBand.endInclusive) / h).coerceIn(0f, 1f)
                            val coldStart = (y(zeroBand.start) / h).coerceIn(0f, 1f)
                            val brush = Brush.verticalGradient(
                                0f to warm, warmEnd to warm,
                                warmEnd to referenceColor, coldStart to referenceColor,
                                coldStart to cold, 1f to cold,
                                startY = 0f,
                                endY = h,
                            )
                            drawPath(path, brush, style = stroke)
                        } else {
                            drawPath(path, s.color, style = stroke)
                        }
                    }
                }
                if (nowAt != null) {
                    val x = (nowAt / LAST_HOUR).coerceIn(0f, 1f) * w
                    drawLine(nowColor, Offset(x, 0f), Offset(x, h), NOW_WIDTH.toPx())
                }
            }
        }
        HourAxis(Modifier.padding(start = LABEL_WIDTH))
    }
}

/** The marked hours, each centred under its grid line and kept inside the chart's width. */
@Composable
private fun HourAxis(modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyMedium
    Layout(
        content = { for (hour in AXIS_HOURS) Text("$hour", style = style) },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val w = constraints.maxWidth
        layout(w, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.forEachIndexed { i, p ->
                val x = (AXIS_HOURS[i] / LAST_HOUR * w - p.width / 2f).roundToInt()
                p.place(x.coerceIn(0, (w - p.width).coerceAtLeast(0)), 0)
            }
        }
    }
}
