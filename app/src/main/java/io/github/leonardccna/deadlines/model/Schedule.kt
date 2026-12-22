package io.github.leonardccna.deadlines.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The rules behind the home screen, kept free of Android so they can be tested on a plain JVM with a fixed clock.
 */

/** The groups the list is shown in, in order. */
enum class Group(val title: String) {
    OVERDUE("Overdue"),
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    THIS_WEEK("Next 7 days"),
    LATER("Later"),
    DONE("Done"),
}

fun groupOf(deadline: Deadline, now: Instant, zone: ZoneId): Group {
    if (deadline.done) return Group.DONE
    if (deadline.due.isBefore(now)) return Group.OVERDUE
    val today = now.atZone(zone).toLocalDate()
    val day = deadline.due.atZone(zone).toLocalDate()
    return when {
        day == today -> Group.TODAY
        day == today.plusDays(1) -> Group.TOMORROW
        !day.isAfter(today.plusDays(7)) -> Group.THIS_WEEK
        else -> Group.LATER
    }
}

/**
 * How long until something is due, the way a student would say it: "in 3 h 20 min", "in 2 days 4 h", "5 h late".
 */
fun countdown(due: Instant, now: Instant): String {
    val late = due.isBefore(now)
    val minutes = Duration.between(if (late) due else now, if (late) now else due).toMinutes()
    if (minutes < 1) return if (late) "just now" else "due now"
    val days = minutes / (24 * 60)
    val hours = (minutes / 60) % 24
    val mins = minutes % 60
    val span = when {
        minutes < 60 -> "$mins min"
        days == 0L -> if (mins == 0L) "$hours h" else "$hours h $mins min"
        days < 7 -> {
            val d = if (days == 1L) "1 day" else "$days days"
            if (hours == 0L) d else "$d $hours h"
        }
        else -> "$days days"
    }
    return if (late) "$span late" else "in $span"
}

private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
private val DAY_YEAR = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK)

/** "Today, 23:59", "Tomorrow, 09:00", "Fri 26 Dec, 17:00", with the year only when it isn't this year. */
fun dueLabel(due: Instant, now: Instant, zone: ZoneId): String {
    val at = due.atZone(zone)
    val today = now.atZone(zone).toLocalDate()
    val day = when (at.toLocalDate()) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> if (at.year == today.year) at.format(DAY) else at.format(DAY_YEAR)
    }
    return "$day, ${at.format(TIME)}"
}

/** How much is due on one day: the number of deadlines and their combined weight. */
data class DayLoad(val date: LocalDate, val count: Int, val weight: Int)

/** The next [days] days from today, each with what's due on it. Done work doesn't count. */
fun workload(deadlines: List<Deadline>, now: Instant, zone: ZoneId, days: Int = 14): List<DayLoad> {
    val today = now.atZone(zone).toLocalDate()
    val open = deadlines.filter { !it.done && !it.due.isBefore(now) }.groupBy { it.due.atZone(zone).toLocalDate() }
    return (0 until days).map { offset ->
        val date = today.plusDays(offset.toLong())
        val due = open[date].orEmpty()
        DayLoad(date, due.size, due.sumOf { it.weight ?: 0 })
    }
}

/** A stretch of [Crunch.days] days with [Crunch.count] deadlines in it. */
data class Crunch(val start: LocalDate, val end: LocalDate, val count: Int) {
    val days: Long get() = ChronoUnit.DAYS.between(start, end) + 1
}

/**
 * Stretches in the next [horizonDays] days where at least [threshold] unfinished deadlines fall within [windowDays]
 * days of each other. Overlapping stretches are merged, so a busy fortnight is one warning, not five.
 */
fun crunches(
    deadlines: List<Deadline>,
    now: Instant,
    zone: ZoneId,
    windowDays: Int = 3,
    threshold: Int = 3,
    horizonDays: Int = 30,
): List<Crunch> {
    val today = now.atZone(zone).toLocalDate()
    val dates = deadlines
        .filter { !it.done && !it.due.isBefore(now) }
        .map { it.due.atZone(zone).toLocalDate() }
        .filter { !it.isAfter(today.plusDays(horizonDays.toLong())) }
        .sorted()
    // Every window of [windowDays] days, starting at a deadline, that holds at least [threshold] of them...
    val windows = mutableListOf<Pair<LocalDate, LocalDate>>()
    var end = 0
    for (start in dates.indices) {
        if (end < start) end = start
        while (end + 1 < dates.size && ChronoUnit.DAYS.between(dates[start], dates[end + 1]) < windowDays) end++
        if (end - start + 1 >= threshold) windows += dates[start] to dates[end]
    }
    // ...merged where they overlap.
    val merged = mutableListOf<Pair<LocalDate, LocalDate>>()
    for (window in windows) {
        val last = merged.lastOrNull()
        if (last != null && !window.first.isAfter(last.second)) {
            merged[merged.lastIndex] = last.first to maxOf(last.second, window.second)
        } else {
            merged += window
        }
    }
    return merged.map { (first, last) -> Crunch(first, last, dates.count { !it.isBefore(first) && !it.isAfter(last) }) }
}

/** When to remind: a day before and three hours before, skipping times that have already passed. */
val REMINDER_OFFSETS: List<Duration> = listOf(Duration.ofDays(1), Duration.ofHours(3))

fun reminderTimes(due: Instant, now: Instant, offsets: List<Duration> = REMINDER_OFFSETS): List<Instant> =
    offsets.map { due.minus(it) }.filter { it.isAfter(now) }

/**
 * The words in a reminder, from the time it's actually shown. Android can deliver one late, after the phone was off
 * or in battery saver, so "due in 3 hours" can't be assumed: by then it might be due in ten minutes, or overdue.
 */
fun reminderText(due: Instant, now: Instant, zone: ZoneId): String {
    val label = dueLabel(due, now, zone)
    val day = if (label.startsWith("To") || label.startsWith("Yes")) label.replaceFirstChar { it.lowercase() } else label
    return if (due.isBefore(now)) "was due $day (${countdown(due, now)})" else "due $day (${countdown(due, now)})"
}
