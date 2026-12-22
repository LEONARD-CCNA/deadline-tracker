package io.github.leonardccna.deadlines

import io.github.leonardccna.deadlines.model.Crunch
import io.github.leonardccna.deadlines.model.Group
import io.github.leonardccna.deadlines.model.countdown
import io.github.leonardccna.deadlines.model.crunches
import io.github.leonardccna.deadlines.model.dueLabel
import io.github.leonardccna.deadlines.model.groupOf
import io.github.leonardccna.deadlines.model.reminderText
import io.github.leonardccna.deadlines.model.reminderTimes
import io.github.leonardccna.deadlines.model.workload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate

class ScheduleTest {

    @Test
    fun `deadlines fall into the group a student would expect`() {
        fun group(due: java.time.Instant, done: Boolean = false) = groupOf(deadline(due = due, done = done), NOW, ZONE)
        assertEquals(Group.OVERDUE, group(later(minutes = -1)))
        assertEquals(Group.TODAY, group(at(2026, 12, 19, 23, 59)))
        assertEquals(Group.TOMORROW, group(at(2026, 12, 20, 0, 0)))
        assertEquals(Group.THIS_WEEK, group(at(2026, 12, 26, 23, 59)))
        assertEquals(Group.LATER, group(at(2026, 12, 27, 0, 0)))
        assertEquals(Group.DONE, group(later(minutes = -1), done = true))
    }

    @Test
    fun `today means today in Nairobi, not in UTC`() {
        // 01:00 on 20 December in Nairobi is still 19 December in UTC; it belongs under Tomorrow.
        assertEquals(Group.TOMORROW, groupOf(deadline(due = at(2026, 12, 20, 1, 0)), NOW, ZONE))
    }

    @Test
    fun `countdowns read naturally`() {
        assertEquals("due now", countdown(later(), NOW))
        assertEquals("in 45 min", countdown(later(minutes = 45), NOW))
        assertEquals("in 3 h", countdown(later(hours = 3), NOW))
        assertEquals("in 3 h 20 min", countdown(later(hours = 3, minutes = 20), NOW))
        assertEquals("in 1 day", countdown(later(days = 1), NOW))
        assertEquals("in 2 days 4 h", countdown(later(days = 2, hours = 4), NOW))
        assertEquals("in 12 days", countdown(later(days = 12, hours = 5), NOW))
        assertEquals("5 min late", countdown(later(minutes = -5), NOW))
        assertEquals("19 h late", countdown(later(hours = -19), NOW))
        assertEquals("3 days late", countdown(later(days = -3), NOW))
    }

    @Test
    fun `due labels name the day, and the year only when it differs`() {
        assertEquals("Today, 23:59", dueLabel(at(2026, 12, 19), NOW, ZONE))
        assertEquals("Tomorrow, 09:00", dueLabel(at(2026, 12, 20, 9, 0), NOW, ZONE))
        assertEquals("Yesterday, 17:00", dueLabel(at(2026, 12, 18, 17, 0), NOW, ZONE))
        assertEquals("Mon 21 Dec, 09:00", dueLabel(at(2026, 12, 21, 9, 0), NOW, ZONE))
        assertEquals("Fri 8 Jan 2027, 14:00", dueLabel(at(2027, 1, 8, 14, 0), NOW, ZONE))
    }

    @Test
    fun `the workload counts what is due each day and leaves out finished and past work`() {
        val days = workload(SAMPLE_DEADLINES, NOW, ZONE)
        assertEquals(14, days.size)
        assertEquals(LocalDate.of(2026, 12, 19), days.first().date)
        assertEquals(1, days[0].count) // Socket chat lab, tonight.
        assertEquals(1, days[2].count) // CAT 2 on Monday.
        assertEquals(15, days[2].weight)
        assertEquals(0, days[1].count)
        assertEquals(4, days.sumOf { it.count }) // Not the overdue report, the finished summary or anything past 1 Jan.
    }

    @Test
    fun `three deadlines within three days make a busy stretch`() {
        val found = crunches(SAMPLE_DEADLINES, NOW, ZONE)
        assertEquals(listOf(Crunch(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 23), 3)), found)
        assertEquals(3L, found.single().days)
    }

    @Test
    fun `overlapping busy stretches merge into one`() {
        val list = (1..6).map { day -> deadline(due = at(2026, 12, 20 + day, 9, 0)) }
        val found = crunches(list, NOW, ZONE)
        assertEquals(1, found.size)
        assertEquals(LocalDate.of(2026, 12, 21), found.single().start)
        assertEquals(LocalDate.of(2026, 12, 26), found.single().end)
        assertEquals(6, found.single().count)
    }

    @Test
    fun `spread-out deadlines, finished ones and far-off ones make no busy stretch`() {
        val spread = listOf(at(2026, 12, 21), at(2026, 12, 24), at(2026, 12, 27)).map { deadline(due = it) }
        assertTrue(crunches(spread, NOW, ZONE).isEmpty())
        val finished = (21..23).map { deadline(due = at(2026, 12, it), done = it == 22) }
        assertTrue(crunches(finished, NOW, ZONE).isEmpty())
        val farOff = (1..3).map { deadline(due = at(2027, 3, it)) }
        assertTrue(crunches(farOff, NOW, ZONE).isEmpty())
    }

    @Test
    fun `reminders come a day and three hours before, never in the past`() {
        val due = later(days = 2)
        assertEquals(listOf(due.minus(Duration.ofDays(1)), due.minus(Duration.ofHours(3))), reminderTimes(due, NOW))
        assertEquals(listOf(later(hours = 2)), reminderTimes(later(hours = 5), NOW)) // Too late for the day-before one.
        assertTrue(reminderTimes(later(hours = 2), NOW).isEmpty())
        assertTrue(reminderTimes(later(hours = -1), NOW).isEmpty())
    }

    @Test
    fun `reminder wording follows the time it is shown`() {
        assertEquals("due tomorrow, 12:00 (in 1 day)", reminderText(later(days = 1), NOW, ZONE))
        assertEquals("due today, 15:00 (in 3 h)", reminderText(later(hours = 3), NOW, ZONE))
        assertEquals("due Mon 21 Dec, 12:00 (in 2 days)", reminderText(later(days = 2), NOW, ZONE))
    }

    @Test
    fun `a reminder shown late says so`() {
        assertEquals("due today, 12:10 (in 10 min)", reminderText(later(minutes = 10), NOW, ZONE))
        assertEquals("was due today, 10:00 (2 h late)", reminderText(later(hours = -2), NOW, ZONE))
        assertEquals("was due yesterday, 12:00 (1 day late)", reminderText(later(days = -1), NOW, ZONE))
    }
}
