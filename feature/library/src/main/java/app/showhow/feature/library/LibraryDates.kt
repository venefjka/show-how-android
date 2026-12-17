package app.showhow.feature.library

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Row dates as in Figma S02: «Сегодня, 14:20», «Вчера, 19:05», «28 ноября», «3 марта 2025». */
object LibraryDates {
    private val ru = Locale.forLanguageTag("ru")
    private val time = DateTimeFormatter.ofPattern("HH:mm", ru)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", ru)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)

    fun format(epochMs: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val at = Instant.ofEpochMilli(epochMs).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val day: LocalDate = at.toLocalDate()
        return when {
            day == today -> "Сегодня, ${time.format(at)}"
            day == today.minusDays(1) -> "Вчера, ${time.format(at)}"
            day.year == today.year -> dayMonth.format(at)
            else -> dayMonthYear.format(at)
        }
    }
}
