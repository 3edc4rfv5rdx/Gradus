package xx.gradus.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xx.gradus.AppSettings
import xx.gradus.Day
import xx.gradus.Forecast
import xx.gradus.NO_VALUE
import xx.gradus.R
import xx.gradus.WeatherViewModel
import xx.gradus.describeCode
import xx.gradus.moonNow
import xx.gradus.formatTemp
import xx.gradus.percent
import xx.gradus.placeNow
import xx.gradus.pressureIn
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The weather now, and the days ahead under it. */
@Composable
fun NowScreen(viewModel: WeatherViewModel, onRequestLocation: () -> Unit, onPickPlace: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val showSea by AppSettings.showSea.collectAsState()
    // The day whose hours are open as charts, as its epoch day so it survives rotation.
    var chartDay by rememberSaveable { mutableStateOf<Long?>(null) }
    ForecastFrame(viewModel, onRequestLocation, onPickPlace) { forecast ->
        item { TodayLine(forecast.utcOffset) }
        // NaN, and so no sea cell, inland and when Settings hides it.
        item { CurrentBlock(forecast, if (showSea) state.seaTemp else Double.NaN) }
        item { CurrentDetails(forecast) }
        val weekMin = forecast.days.minOfOrNull { it.tempMin }?.takeUnless { it.isNaN() } ?: Double.NaN
        val weekMax = forecast.days.maxOfOrNull { it.tempMax }?.takeUnless { it.isNaN() } ?: Double.NaN
        items(forecast.days, key = { it.date.toEpochDay() }) { day ->
            HorizontalDivider()
            DayRow(day, weekMin, weekMax) { chartDay = day.date.toEpochDay() }
        }
    }
    val forecast = state.forecast
    val day = chartDay?.let { forecast?.day(LocalDate.ofEpochDay(it)) }
    if (forecast != null && day != null) DayChartsDialog(forecast, day) { chartDay = null }
}

/**
 * Today in full over the weather, as the clock at the place reads it: the
 * phone's own zone when the forecast did not say the place's. Moves on each
 * minute; when the forecast was taken stands in the top bar.
 */
@Composable
private fun TodayLine(offset: ZoneOffset?) {
    var now by remember(offset) { mutableStateOf(placeNow(offset)) }
    LaunchedEffect(offset) {
        while (true) {
            now = placeNow(offset)
            delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
        }
    }
    Text(
        now.format(TodayFormat).replaceFirstChar { it.titlecase(Locale.getDefault()) },
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
    )
}

private const val MINUTE_MS = 60_000L

@Composable
private fun CurrentBlock(forecast: Forecast, seaTemp: Double) {
    val now = forecast.current
    val tempUnit by AppSettings.tempUnit.collectAsState()
    // Bottom-aligned, with an empty line under humidity the height of the feels-like
    // figure: so "feels like", "humidity" and the sky's first line stand on one line.
    val figure = MaterialTheme.typography.titleMedium
    // Intrinsic height, so the middle column can stretch to the block's full height.
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 16.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val long = formatTemp(now.temp, tempUnit).length >= LONG_TEMP_LENGTH
            TempText(now.temp, MaterialTheme.typography.displayLarge.copy(fontSize = if (long) LONG_TEMP_SIZE else TEMP_SIZE))
            // Two lines, so a long caption in another language does not push the figure off.
            Text(
                stringResource(R.string.feels_like),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Text(formatTemp(now.feelsLike, tempUnit), style = figure)
        }
        // Humidity sits between the two, small: a figure over its caption; the sea, by
        // the sea, the same way above it.
        Column(
            Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            if (!seaTemp.isNaN()) {
                // Half as large again as the figures around it: the sea is what one looks for here.
                // Lifted a little off humidity, so the two read as separate cells.
                ValueCell(stringResource(R.string.sea_temperature), Modifier.padding(bottom = SEA_LIFT)) {
                    TempText(seaTemp, figure.copy(fontSize = figure.fontSize * SEA_FIGURE_SCALE))
                }
            }
            ValueCell(stringResource(R.string.humidity)) {
                Text(percent(now.humidity)?.let { "$it%" } ?: NO_VALUE, style = figure)
            }
            Text("", style = figure)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            WeatherIcon(now.code, now.isDay, 88.dp)
            // Always two lines: the first stands level with "feels like" and "humidity",
            // a second word drops to the line of the figures; a one-word sky leaves it empty.
            Text(
                stringResource(describeCode(now.code)),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
            )
        }
    }
}

private val TEMP_SIZE = 72.sp

/** The current temperature's size from [LONG_TEMP_LENGTH] characters on: "+12°" on one line of a 360dp-wide screen. */
private val LONG_TEMP_SIZE = 56.sp
private const val LONG_TEMP_LENGTH = 4

private const val SEA_FIGURE_SCALE = 1.5f

/** The gap between the sea cell and humidity under it. */
private val SEA_LIFT = 12.dp

/**
 * How far the details row slides up under the temperature block. The arc is
 * taller than wind and pressure beside it, which leaves room above them; the
 * temperature and the sky drop into it, and humidity, in the middle, ends just
 * above the arc's top.
 */
private val DETAILS_OVERLAP = 12.dp

/** The wind's and the pressure's shares of the room beside the arc. */
private const val WIND_WEIGHT = 1.1f
private const val PRESSURE_WEIGHT = 0.9f

/** Lays the content out [by] higher than it would sit, and takes that much less room. */
private fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx().coerceAtMost(placeable.height)
    layout(placeable.width, placeable.height - shift) { placeable.place(0, -shift) }
}

/**
 * Wind on the left, the sky arc in the middle, pressure on the right, level
 * with the times under the arc. The arc carries one body and its own times:
 * the moon's pass at night while it is up and Settings shows it, today's sun
 * otherwise.
 */
@Composable
private fun CurrentDetails(forecast: Forecast) {
    val now = forecast.current
    val today = forecast.day(now.time.toLocalDate())
    val windUnit by AppSettings.windUnit.collectAsState()
    val windStyle by AppSettings.windDirection.collectAsState()
    val pressureUnit by AppSettings.pressureUnit.collectAsState()
    val showMoon by AppSettings.showMoon.collectAsState()
    val moon = remember(forecast, showMoon) { if (showMoon) moonNow(forecast) else null }
    // The moon takes the arc only while the sun is off it; a day without sun times counts as night.
    val moonPass = moon?.pass?.takeUnless { today != null && sunOnArc(today, now.time) }
    // A size down from the week's figures, so wind with gusts, "ПдС 5–14", fits beside the arc.
    val value = MaterialTheme.typography.titleLarge
    Row(
        Modifier.pullUp(DETAILS_OVERLAP).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        // Bare figures and bare captions, one short line each, level with the times
        // under the arc; the units are the ones picked in Settings.
        // Wind, with its direction and gusts, gets the wider side and keeps to its
        // left edge; that moves the arc and the short pressure figure a little right.
        ValueCell(stringResource(R.string.wind), Modifier.weight(WIND_WEIGHT), Alignment.Start) {
            WindView(now.windDirection, windSpeedText(windUnit, now.windSpeed, now.windGusts), windStyle, value)
        }
        // A day without a sunrise and a sunset still keeps the middle, so the sides stay put.
        Box(Modifier.width(SUN_ARC_WIDTH), contentAlignment = Alignment.Center) {
            when {
                moon != null && moonPass != null -> MoonArc(moonPass, moon.elongation, southern = forecast.latitude < 0)
                today != null -> SunArc(today, now.time)
            }
        }
        ValueCell(stringResource(R.string.pressure), Modifier.weight(PRESSURE_WEIGHT)) {
            Text(
                pressureIn(pressureUnit, now.pressureSeaLevel, now.pressureSurface)?.toString() ?: NO_VALUE,
                style = value,
            )
        }
    }
}

/** "Fri, 27 November 2026, 14:35", "пт, 27 ноября 2026, 14:35". */
private val TodayFormat: DateTimeFormatter get() =
    DateTimeFormatter.ofPattern("EEE, d MMMM yyyy, HH:mm", Locale.getDefault())

/** The week's low and high with their bar: room for two figures like "−12°" and a gap between. */
private val TEMP_BLOCK_WIDTH = 112.dp

@Composable
private fun DayRow(day: Day, weekMin: Double, weekMax: Double, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(Modifier.width(44.dp)) {
            Text(
                weekdayShort(day.date),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        WeatherIcon(day.code, isDay = true, size = 36.dp)
        // The low and the high large over the ends of a short bar, the block centred in the room left.
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Column(Modifier.width(TEMP_BLOCK_WIDTH)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TempText(day.tempMin, MaterialTheme.typography.headlineSmall)
                    TempText(day.tempMax, MaterialTheme.typography.headlineSmall)
                }
                TempRangeBar(day.tempMin, day.tempMax, weekMin, weekMax, Modifier.fillMaxWidth().padding(top = 2.dp))
            }
        }
        Text(
            percent(day.humidityMean)?.let { "$it%" } ?: NO_VALUE,
            Modifier.width(40.dp),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        // Start-aligned, so the humidity sits midway between the high and the amount.
        Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterStart) {
            PrecipitationPill(day.precipitationSum)
        }
    }
}
