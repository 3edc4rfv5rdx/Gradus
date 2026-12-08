package xx.gradus

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ScheduleTest {

    private fun at(day: Int, hour: Int, minute: Int) = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test
    fun laterInTheSameEvenHour() {
        assertEquals(at(8, 0, 35), nextFetchTime(at(8, 0, 10), spread = 5))
    }

    @Test
    fun pastTheMinuteMovesTwoHoursOn() {
        assertEquals(at(8, 2, 35), nextFetchTime(at(8, 0, 50), spread = 5))
        assertEquals(at(8, 2, 35), nextFetchTime(at(8, 0, 35), spread = 5))
    }

    @Test
    fun anOddHourWaitsForTheNextEvenOne() {
        assertEquals(at(8, 4, 30), nextFetchTime(at(8, 3, 10), spread = 0))
    }

    @Test
    fun overMidnight() {
        assertEquals(at(9, 0, 55), nextFetchTime(at(8, 23, 59), spread = 25))
    }
}
