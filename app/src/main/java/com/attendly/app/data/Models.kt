package com.attendly.app.data

import java.time.LocalDate
import java.time.YearMonth

/** One calendar day inside an event. */
data class DayEntry(
    val marked: Boolean = false,
    val note: String? = null,
) {
    val hasNote: Boolean get() = !note.isNullOrBlank()
    val isEmpty: Boolean get() = !marked && !hasNote
}

/** A receipt / image / document stored privately on the phone for an event. */
data class DocItem(
    val id: String,
    val name: String,
    val fileName: String,
    val mime: String,
    val size: Long,
    val addedAt: Long,
) {
    val isImage: Boolean get() = mime.startsWith("image/")
    val isPdf: Boolean get() = mime == "application/pdf"
    val extension: String get() = name.substringAfterLast('.', "").uppercase().take(4)
}

data class Event(
    val id: String,
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val createdAt: Long,
    val days: Map<LocalDate, DayEntry> = emptyMap(),
    val docs: List<DocItem> = emptyList(),
) {
    fun attendedIn(month: YearMonth): List<LocalDate> =
        days.filter { it.value.marked && YearMonth.from(it.key) == month }.keys.sorted()

    fun attendedInYear(year: Int): Int =
        days.count { it.value.marked && it.key.year == year }

    val totalAttended: Int get() = days.count { it.value.marked }
    val notesCount: Int get() = days.count { it.value.hasNote }
    val lastAttended: LocalDate? get() = days.filter { it.value.marked }.keys.maxOrNull()
}

/** The app's calendar covers Jan 2026 – Dec 2036. */
object CalendarRange {
    const val MIN_YEAR = 2026
    const val MAX_YEAR = 2036
    const val MONTH_COUNT = (MAX_YEAR - MIN_YEAR + 1) * 12

    val first: YearMonth = YearMonth.of(MIN_YEAR, 1)
    val last: YearMonth = YearMonth.of(MAX_YEAR, 12)

    fun pageOf(month: YearMonth): Int =
        ((month.year - MIN_YEAR) * 12 + month.monthValue - 1).coerceIn(0, MONTH_COUNT - 1)

    fun monthAt(page: Int): YearMonth = first.plusMonths(page.toLong())

    fun clamp(month: YearMonth): YearMonth = when {
        month.isBefore(first) -> first
        month.isAfter(last) -> last
        else -> month
    }

    val years: List<Int> = (MIN_YEAR..MAX_YEAR).toList()
}
