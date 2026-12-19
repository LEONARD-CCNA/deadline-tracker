package io.github.leonardccna.deadlines.data

import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Deadline
import io.github.leonardccna.deadlines.model.UNIT_COLOURS
import kotlinx.coroutines.flow.Flow

/** Sets and clears the reminders for a deadline. The app uses WorkManager; tests use a recording fake. */
interface ReminderScheduler {
    fun schedule(deadline: Deadline)
    fun cancel(deadlineId: Long)
}

class DuplicateUnitException(val code: String) : Exception("There's already a unit called $code.")

/**
 * The one place that changes deadlines, so reminders always follow: saving a deadline (re)schedules its reminders,
 * finishing or deleting it cancels them.
 */
class Repository(private val db: AppDatabase, private val reminders: ReminderScheduler) {
    val deadlines: Flow<List<Deadline>> = db.deadlines().observeAll()
    val units: Flow<List<CourseUnit>> = db.units().observeAll()

    suspend fun get(id: Long): Deadline? = db.deadlines().get(id)

    /** Adds a new deadline, or replaces one with the same id. Returns its id. */
    suspend fun save(deadline: Deadline): Long {
        val id = if (deadline.id == 0L) db.deadlines().insert(deadline) else deadline.id.also { db.deadlines().update(deadline) }
        val saved = deadline.copy(id = id)
        if (saved.done) reminders.cancel(id) else reminders.schedule(saved)
        return id
    }

    suspend fun setDone(deadline: Deadline, done: Boolean) {
        save(deadline.copy(done = done))
    }

    /** Deletes a deadline and returns it, so the screen can offer to undo. */
    suspend fun delete(deadline: Deadline): Deadline {
        db.deadlines().delete(deadline)
        reminders.cancel(deadline.id)
        return deadline
    }

    /** Puts back a deadline that was just deleted, with the same id, and its reminders. */
    suspend fun restore(deadline: Deadline) {
        db.deadlines().insert(deadline)
        if (!deadline.done) reminders.schedule(deadline)
    }

    /** Adds a unit, giving it the next colour. Unit codes are unique, ignoring case. */
    suspend fun addUnit(code: String, name: String): CourseUnit {
        val tidy = code.trim().replace(Regex("\\s+"), " ").uppercase()
        if (db.units().byCode(tidy) != null) throw DuplicateUnitException(tidy)
        val unit = CourseUnit(code = tidy, name = name.trim(), colour = db.units().count() % UNIT_COLOURS)
        return unit.copy(id = db.units().insert(unit))
    }
}
