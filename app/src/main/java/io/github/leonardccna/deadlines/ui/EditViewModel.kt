package io.github.leonardccna.deadlines.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leonardccna.deadlines.data.DuplicateUnitException
import io.github.leonardccna.deadlines.data.Repository
import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Deadline
import io.github.leonardccna.deadlines.model.Kind
import io.github.leonardccna.deadlines.model.MAX_TITLE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class Field { TITLE, DATE, WEIGHT }

data class EditForm(
    val id: Long = 0,
    val title: String = "",
    val unitId: Long? = null,
    val kind: Kind = Kind.ASSIGNMENT,
    val date: LocalDate? = null,
    val time: LocalTime = LocalTime.of(23, 59),
    val weight: String = "",
    val notes: String = "",
    val done: Boolean = false,
    val errors: Map<Field, String> = emptyMap(),
) {
    val isNew: Boolean get() = id == 0L

    fun dueAt(zone: ZoneId): Instant? = date?.atTime(time)?.atZone(zone)?.toInstant()
}

fun EditForm.toDeadline(zone: ZoneId): Deadline = Deadline(
    id = id,
    title = title.trim(),
    unitId = unitId,
    kind = kind,
    due = dueAt(zone)!!,
    weight = weight.trim().toIntOrNull(),
    notes = notes.trim(),
    done = done,
)

fun Deadline.toForm(zone: ZoneId): EditForm {
    val at = due.atZone(zone)
    return EditForm(
        id = id,
        title = title,
        unitId = unitId,
        kind = kind,
        date = at.toLocalDate(),
        time = at.toLocalTime().withSecond(0).withNano(0),
        weight = weight?.toString() ?: "",
        notes = notes,
        done = done,
    )
}

/** What's wrong with the form, field by field, in words a student can act on. Empty when it can be saved. */
fun validate(form: EditForm, now: Instant, zone: ZoneId): Map<Field, String> {
    val errors = mutableMapOf<Field, String>()
    val title = form.title.trim()
    if (title.isEmpty()) errors[Field.TITLE] = "Give it a name, like \"CAT 2\" or \"Lab report\"."
    else if (title.length > MAX_TITLE) errors[Field.TITLE] = "Keep the name under $MAX_TITLE characters."
    val due = form.dueAt(zone)
    if (due == null) errors[Field.DATE] = "Pick the day it's due."
    else if (form.isNew && due.isBefore(now)) errors[Field.DATE] = "That time has already passed. Pick a later one."
    val weight = form.weight.trim()
    if (weight.isNotEmpty() && (weight.toIntOrNull() ?: -1) !in 0..100) {
        errors[Field.WEIGHT] = "Enter a percentage from 0 to 100, or leave it empty."
    }
    return errors
}

/** Checks a new unit's code: two to twelve letters, digits and spaces, like "BSD 3204". */
fun unitCodeError(code: String): String? {
    val tidy = code.trim()
    return when {
        tidy.isEmpty() -> "Enter the unit code, like BSD 3204."
        tidy.length > 12 || tidy.length < 2 || !tidy.all { it.isLetterOrDigit() || it == ' ' } ->
            "Use 2 to 12 letters, digits and spaces."
        else -> null
    }
}

class EditViewModel(
    private val repository: Repository,
    private val clock: Clock,
    private val zone: ZoneId,
    private val deadlineId: Long,
) : ViewModel() {

    private val _form = MutableStateFlow(EditForm())
    val form: StateFlow<EditForm> = _form.asStateFlow()

    val units: StateFlow<List<CourseUnit>> =
        repository.units.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (deadlineId > 0) {
            viewModelScope.launch { repository.get(deadlineId)?.let { _form.value = it.toForm(zone) } }
        }
    }

    /** Changes the form and clears the error on the fields that changed. */
    fun edit(change: (EditForm) -> EditForm) {
        _form.update { old ->
            val new = change(old)
            val cleared = old.errors.filterKeys { field ->
                when (field) {
                    Field.TITLE -> new.title == old.title
                    Field.DATE -> new.date == old.date && new.time == old.time
                    Field.WEIGHT -> new.weight == old.weight
                }
            }
            new.copy(errors = cleared)
        }
    }

    /** Saves if the form is valid. Returns false, with the errors shown, if it isn't. */
    suspend fun save(): Boolean {
        val form = _form.value
        val errors = validate(form, clock.instant(), zone)
        if (errors.isNotEmpty()) {
            _form.value = form.copy(errors = errors)
            return false
        }
        repository.save(form.toDeadline(zone))
        return true
    }

    /** Adds a unit and selects it. Returns an error message, or null if it was added. */
    suspend fun addUnit(code: String, name: String): String? {
        unitCodeError(code)?.let { return it }
        return try {
            val unit = repository.addUnit(code, name)
            edit { it.copy(unitId = unit.id) }
            null
        } catch (e: DuplicateUnitException) {
            e.message
        }
    }
}
