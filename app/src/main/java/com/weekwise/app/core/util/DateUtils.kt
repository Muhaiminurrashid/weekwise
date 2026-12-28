package com.weekwise.app.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object DateUtils {
    fun todayEpochDay(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zoneId).toEpochDay()

    fun nowEpochMs(): Long = Instant.now().toEpochMilli()

    fun formatShortDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay)
            .format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))

    fun formatShortDayName(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay)
            .format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))

    fun formatRelativeDate(epochDay: Long, today: Long = todayEpochDay()): String {
        return when (epochDay) {
            today -> "Today"
            today - 1 -> "Yesterday"
            today + 1 -> "Tomorrow"
            else -> formatShortDate(epochDay)
        }
    }

    fun formatDateRange(startEpochDay: Long, endEpochDay: Long): String {
        val start = LocalDate.ofEpochDay(startEpochDay)
        val end = LocalDate.ofEpochDay(endEpochDay)
        val locale = Locale.getDefault()
        val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
        return if (start.year == end.year) {
            val dayMonthFormatter = DateTimeFormatter.ofPattern("MMM d", locale)
            "${start.format(dayMonthFormatter)} – ${end.format(shortDateFormatter)}"
        } else {
            "${start.format(shortDateFormatter)} – ${end.format(shortDateFormatter)}"
        }
    }

    fun dayOfWeekDisplayName(dayOfWeek: DayOfWeek): String =
        dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())

    fun computeCycleStartEpochDay(
        preferredStartDay: DayOfWeek,
        referenceDate: LocalDate = LocalDate.now()
    ): Long {
        var date = referenceDate
        while (date.dayOfWeek != preferredStartDay) {
            date = date.minusDays(1)
        }
        return date.toEpochDay()
    }
}
