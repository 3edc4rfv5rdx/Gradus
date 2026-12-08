package xx.gradus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class MorningNoticeTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 8)

    private fun hour(day: LocalDate, h: Int, temp: Double = 5.0, rain: Double = 0.0, code: Int = 3, gusts: Double = 5.0) = Hour(
        time = day.atTime(h, 0), temp = temp, humidity = 80.0, precipitation = rain, code = code,
        windSpeed = 3.0, windDirection = 0.0, windGusts = gusts, isDay = h in 8..16,
        pressureSeaLevel = 1013.0, pressureSurface = 1000.0, uvIndex = 0.0,
    )

    private fun day(date: LocalDate, max: Double) = Day(
        date = date, code = 3, tempMax = max, tempMin = 0.0, precipitationSum = 0.0, sunrise = null, sunset = null,
        daylightSeconds = 30000.0, uvIndexMax = 1.0, humidityMean = 80.0,
    )

    private fun forecast(hours: List<Hour>, todayMax: Double = 6.0, tomorrowMax: Double = 6.0): Forecast {
        val current = Current(
            time = today.atTime(8, 30), temp = 5.0, feelsLike = 3.0, humidity = 80.0, precipitation = 0.0, code = 3,
            windSpeed = 3.0, windDirection = 0.0, windGusts = 5.0, isDay = true, pressureSeaLevel = 1013.0, pressureSurface = 1000.0,
        )
        val days = listOf(day(today, todayMax), day(today.plusDays(1), tomorrowMax))
        return Forecast(current, hours, days, 46.0, 30.0, null)
    }

    /** A plain day: two days of hours, dry, mild and calm. */
    private fun plainHours() = (0..23).map { hour(today, it) } + (0..23).map { hour(today.plusDays(1), it) }

    private val now: LocalDateTime = today.atTime(8, 40)

    @Test
    fun aPlainDaySaysNothing() {
        assertTrue(morningNotice(forecast(plainHours()), now).isEmpty)
    }

    @Test
    fun firstWetHourFromNowOn() {
        val hours = plainHours().map {
            when (it.time) {
                today.atTime(6, 0) -> it.copy(precipitation = 2.0, code = 61)
                today.atTime(14, 0) -> it.copy(precipitation = 0.4, code = 71)
                today.atTime(16, 0) -> it.copy(precipitation = 1.0, code = 61)
                else -> it
            }
        }
        assertEquals(Falling.SNOW to today.atTime(14, 0), morningNotice(forecast(hours), now).falling)
    }

    @Test
    fun theCurrentHourCounts() {
        val hours = plainHours().map { if (it.time == today.atTime(8, 0)) it.copy(precipitation = 0.1, code = 80) else it }
        assertEquals(Falling.RAIN to today.atTime(8, 0), morningNotice(forecast(hours), now).falling)
    }

    @Test
    fun frostIsTheNightsLowBelowZeroAsRounded() {
        val cold = plainHours().map { if (it.time == today.plusDays(1).atTime(5, 0)) it.copy(temp = -2.3) else it }
        assertEquals(-2.3, morningNotice(forecast(cold), now).frost!!, 0.0)
        val nearZero = plainHours().map { if (it.time == today.plusDays(1).atTime(5, 0)) it.copy(temp = -0.4) else it }
        assertNull(morningNotice(forecast(nearZero), now).frost)
        // Past nine tomorrow is no longer the night.
        val lateMorning = plainHours().map { if (it.time == today.plusDays(1).atTime(9, 0)) it.copy(temp = -3.0) else it }
        assertNull(morningNotice(forecast(lateMorning), now).frost)
    }

    @Test
    fun strongGustsForTheRestOfToday() {
        val hours = plainHours().map { if (it.time == today.atTime(15, 0)) it.copy(windGusts = 18.2) else it }
        assertEquals(18.2, morningNotice(forecast(hours), now).gusts!!, 0.0)
        val earlier = plainHours().map { if (it.time == today.atTime(3, 0)) it.copy(windGusts = 20.0) else it }
        assertNull(morningNotice(forecast(earlier), now).gusts)
    }

    @Test
    fun sharpChangeOfTheHighEitherWay() {
        assertEquals(-8.0, morningNotice(forecast(plainHours(), todayMax = 10.0, tomorrowMax = 2.0), now).tomorrowChange!!, 0.0)
        assertEquals(7.0, morningNotice(forecast(plainHours(), todayMax = 1.0, tomorrowMax = 8.0), now).tomorrowChange!!, 0.0)
        assertNull(morningNotice(forecast(plainHours(), todayMax = 1.0, tomorrowMax = 7.9), now).tomorrowChange)
        assertNull(morningNotice(forecast(plainHours(), todayMax = Double.NaN, tomorrowMax = 20.0), now).tomorrowChange)
    }
}
