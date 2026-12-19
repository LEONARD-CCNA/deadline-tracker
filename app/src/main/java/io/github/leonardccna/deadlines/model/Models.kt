package io.github.leonardccna.deadlines.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/** What kind of work is due. */
enum class Kind(val label: String) {
    ASSIGNMENT("Assignment"),
    CAT("CAT"),
    EXAM("Exam"),
    PROJECT("Project"),
    PRESENTATION("Presentation"),
}

/** A course unit, as the university calls them: "BSD 3204 Software Testing". */
@Entity(tableName = "units", indices = [Index(value = ["code"], unique = true)])
data class CourseUnit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    /** Index into the unit colour palette, so every deadline from one unit carries the same colour. */
    val colour: Int,
)

@Entity(
    tableName = "deadlines",
    foreignKeys = [
        ForeignKey(entity = CourseUnit::class, parentColumns = ["id"], childColumns = ["unitId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("unitId"), Index("due")],
)
data class Deadline(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val unitId: Long?,
    val kind: Kind,
    val due: Instant,
    /** Share of the unit's final mark, in percent, if known. */
    val weight: Int?,
    val notes: String = "",
    val done: Boolean = false,
)

const val MAX_TITLE = 80
const val UNIT_COLOURS = 6
