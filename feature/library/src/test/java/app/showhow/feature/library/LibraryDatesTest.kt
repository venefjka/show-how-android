package app.showhow.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LibraryDatesTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private fun at(y: Int, m: Int, d: Int, h: Int = 12, min: Int = 0) = ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()
    private val now = at(2026, 12, 9, 14, 32)

    @Test fun todayAndYesterdayShowTime() {
        assertEquals("Сегодня, 00:05", LibraryDates.format(at(2026, 12, 9, 0, 5), now, zone))
        assertEquals("Вчера, 19:05", LibraryDates.format(at(2026, 12, 8, 19, 5), now, zone))
    }

    @Test fun olderDatesUseGenitiveMonthAndYearWhenNeeded() {
        assertEquals("28 ноября", LibraryDates.format(at(2026, 11, 28), now, zone))
        assertEquals("3 марта 2025", LibraryDates.format(at(2025, 3, 3), now, zone))
    }
}
