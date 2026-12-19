package io.github.leonardccna.deadlines

import io.github.leonardccna.deadlines.data.ReminderScheduler
import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Deadline
import io.github.leonardccna.deadlines.model.Kind
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Saturday 19 December 2026, noon in Nairobi. Every test runs at this moment. */
val ZONE: ZoneId = ZoneId.of("Africa/Nairobi")
val NOW: Instant = LocalDateTime.of(2026, 12, 19, 12, 0).atZone(ZONE).toInstant()
val CLOCK: Clock = Clock.fixed(NOW, ZONE)

/** A time in Nairobi, written the way people say it. */
fun at(year: Int, month: Int, day: Int, hour: Int = 23, minute: Int = 59): Instant =
    LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE).toInstant()

fun later(hours: Long = 0, minutes: Long = 0, days: Long = 0): Instant =
    NOW.plus(Duration.ofDays(days).plusHours(hours).plusMinutes(minutes))

fun deadline(
    title: String = "CAT 2",
    due: Instant = later(days = 3),
    unitId: Long? = null,
    kind: Kind = Kind.CAT,
    weight: Int? = null,
    done: Boolean = false,
    id: Long = 0,
) = Deadline(id = id, title = title, unitId = unitId, kind = kind, due = due, weight = weight, done = done)

/** The units and deadlines used for the screenshots and the UI tests: a believable week for a student. */
val SAMPLE_UNITS = listOf(
    CourseUnit(id = 1, code = "BSD 3204", name = "Software Testing", colour = 0),
    CourseUnit(id = 2, code = "BSD 3102", name = "Network Programming", colour = 1),
    CourseUnit(id = 3, code = "BSD 3205", name = "Advanced Software Engineering", colour = 2),
    CourseUnit(id = 4, code = "BSD 3101", name = "Artificial Intelligence", colour = 3),
)

val SAMPLE_DEADLINES = listOf(
    deadline("Unit test report", at(2026, 12, 18, 17, 0), unitId = 1, kind = Kind.ASSIGNMENT, weight = 10, id = 1),
    deadline("Socket chat lab", at(2026, 12, 19, 23, 59), unitId = 2, kind = Kind.ASSIGNMENT, weight = 5, id = 2),
    deadline("CAT 2", at(2026, 12, 21, 9, 0), unitId = 1, kind = Kind.CAT, weight = 15, id = 3),
    deadline("Design document", at(2026, 12, 22, 17, 0), unitId = 3, kind = Kind.PROJECT, weight = 20, id = 4),
    deadline("Search algorithms quiz", at(2026, 12, 23, 10, 0), unitId = 4, kind = Kind.CAT, weight = 10, id = 5),
    deadline("Group presentation", at(2027, 1, 8, 14, 0), unitId = 3, kind = Kind.PRESENTATION, weight = 10, id = 6),
    deadline("Final exam", at(2027, 1, 18, 9, 0), unitId = 2, kind = Kind.EXAM, weight = 60, id = 7),
    deadline("Reading summary", at(2026, 12, 17, 23, 59), unitId = 4, kind = Kind.ASSIGNMENT, weight = 5, done = true, id = 8),
)

/** Remembers what would have been scheduled, instead of touching WorkManager. */
class FakeReminders : ReminderScheduler {
    val scheduled = mutableMapOf<Long, Deadline>()
    val cancelled = mutableListOf<Long>()

    override fun schedule(deadline: Deadline) {
        scheduled[deadline.id] = deadline
    }

    override fun cancel(deadlineId: Long) {
        scheduled.remove(deadlineId)
        cancelled += deadlineId
    }
}
