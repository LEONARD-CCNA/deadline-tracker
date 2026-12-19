package io.github.leonardccna.deadlines

import io.github.leonardccna.deadlines.model.Group
import io.github.leonardccna.deadlines.model.Kind
import io.github.leonardccna.deadlines.ui.EditForm
import io.github.leonardccna.deadlines.ui.Field
import io.github.leonardccna.deadlines.ui.homeState
import io.github.leonardccna.deadlines.ui.toDeadline
import io.github.leonardccna.deadlines.ui.toForm
import io.github.leonardccna.deadlines.ui.unitCodeError
import io.github.leonardccna.deadlines.ui.validate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ScreenLogicTest {

    @Test
    fun `the home screen groups deadlines in order, soonest first`() {
        val state = homeState(SAMPLE_DEADLINES, SAMPLE_UNITS, NOW, ZONE)
        assertEquals(listOf(Group.OVERDUE, Group.TODAY, Group.THIS_WEEK, Group.LATER, Group.DONE), state.sections.map { it.group })
        assertEquals(listOf("CAT 2", "Design document", "Search algorithms quiz"), state.sections[2].items.map { it.title })
        assertEquals(listOf("Group presentation", "Final exam"), state.sections[3].items.map { it.title })
    }

    @Test
    fun `each row is worded for the screen`() {
        val cat = homeState(SAMPLE_DEADLINES, SAMPLE_UNITS, NOW, ZONE).sections.flatMap { it.items }.first { it.title == "CAT 2" }
        assertEquals("BSD 3204", cat.unitCode)
        assertEquals("Software Testing", cat.unitName)
        assertEquals("CAT", cat.kind)
        assertEquals("Mon 21 Dec, 09:00", cat.due)
        assertEquals("in 1 day 21 h", cat.countdown)
        assertEquals(15, cat.weight)
    }

    @Test
    fun `next up is the soonest unfinished deadline that isn't already late`() {
        val state = homeState(SAMPLE_DEADLINES, SAMPLE_UNITS, NOW, ZONE)
        assertEquals("Socket chat lab", state.nextUp?.title)
        assertEquals(1, state.crunches.size)
    }

    @Test
    fun `with nothing saved the home screen is empty, not loading`() {
        val state = homeState(emptyList(), emptyList(), NOW, ZONE)
        assertTrue(state.empty)
        assertNull(state.nextUp)
    }

    @Test
    fun `a deadline whose unit was removed still shows, without a unit`() {
        val state = homeState(listOf(deadline(unitId = 99)), SAMPLE_UNITS, NOW, ZONE)
        assertNull(state.sections.single().items.single().unitCode)
    }

    private val valid = EditForm(title = "CAT 2", date = LocalDate.of(2026, 12, 21), time = LocalTime.of(9, 0), weight = "15")

    @Test
    fun `a complete form has no errors`() {
        assertTrue(validate(valid, NOW, ZONE).isEmpty())
    }

    @Test
    fun `every problem is reported at once, in words a student can act on`() {
        val errors = validate(EditForm(title = "  ", date = null, weight = "150"), NOW, ZONE)
        assertEquals(setOf(Field.TITLE, Field.DATE, Field.WEIGHT), errors.keys)
        assertEquals("Pick the day it's due.", errors[Field.DATE])
    }

    @Test
    fun `a new deadline can't be in the past, but an old one can still be edited`() {
        val past = valid.copy(date = LocalDate.of(2026, 12, 19), time = LocalTime.of(11, 0))
        assertEquals(setOf(Field.DATE), validate(past, NOW, ZONE).keys)
        assertTrue(validate(past.copy(id = 7), NOW, ZONE).isEmpty())
    }

    @Test
    fun `titles over 80 characters and weights outside 0 to 100 are refused`() {
        assertEquals(setOf(Field.TITLE), validate(valid.copy(title = "x".repeat(81)), NOW, ZONE).keys)
        assertTrue(validate(valid.copy(weight = "0"), NOW, ZONE).isEmpty())
        assertTrue(validate(valid.copy(weight = ""), NOW, ZONE).isEmpty())
        assertEquals(setOf(Field.WEIGHT), validate(valid.copy(weight = "101"), NOW, ZONE).keys)
    }

    @Test
    fun `a form becomes a deadline and back without losing anything`() {
        val d = valid.copy(id = 4, unitId = 1, kind = Kind.EXAM, notes = " Bring a calculator ", done = true).toDeadline(ZONE)
        assertEquals(at(2026, 12, 21, 9, 0), d.due)
        assertEquals(15, d.weight)
        assertEquals("Bring a calculator", d.notes)
        val back = d.toForm(ZONE)
        assertEquals(LocalDate.of(2026, 12, 21), back.date)
        assertEquals(LocalTime.of(9, 0), back.time)
        assertEquals("15", back.weight)
        assertEquals(Kind.EXAM, back.kind)
        assertTrue(back.done)
    }

    @Test
    fun `unit codes are checked`() {
        assertNull(unitCodeError("BSD 3204"))
        assertNull(unitCodeError("ics2101"))
        assertEquals("Enter the unit code, like BSD 3204.", unitCodeError(" "))
        assertEquals("Use 2 to 12 letters, digits and spaces.", unitCodeError("B"))
        assertEquals("Use 2 to 12 letters, digits and spaces.", unitCodeError("BSD-3204"))
        assertEquals("Use 2 to 12 letters, digits and spaces.", unitCodeError("BSD 3204 EXTRA"))
    }
}
