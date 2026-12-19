package io.github.leonardccna.deadlines

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.leonardccna.deadlines.data.AppDatabase
import io.github.leonardccna.deadlines.data.DuplicateUnitException
import io.github.leonardccna.deadlines.data.Repository
import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Kind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import io.github.leonardccna.deadlines.ui.EditViewModel
import io.github.leonardccna.deadlines.ui.Field
import io.github.leonardccna.deadlines.ui.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DataTest {
    private lateinit var db: AppDatabase
    private lateinit var reminders: FakeReminders
    private lateinit var repository: Repository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        reminders = FakeReminders()
        repository = Repository(db, reminders)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun savingADeadlineSchedulesItsReminders() = runBlocking {
        val id = repository.save(deadline(title = "Lab report"))
        assertEquals("Lab report", repository.get(id)?.title)
        assertEquals("Lab report", reminders.scheduled[id]?.title)
    }

    @Test
    fun movingADeadlineReschedulesAndFinishingItCancels() = runBlocking {
        val id = repository.save(deadline())
        val moved = repository.get(id)!!.copy(due = later(days = 5))
        repository.save(moved)
        assertEquals(later(days = 5), reminders.scheduled[id]?.due)

        repository.setDone(repository.get(id)!!, true)
        assertTrue(repository.get(id)!!.done)
        assertNull(reminders.scheduled[id])
        assertTrue(id in reminders.cancelled)

        repository.setDone(repository.get(id)!!, false) // Unticked: the reminders come back.
        assertEquals(id, reminders.scheduled[id]?.id)
    }

    @Test
    fun aDeletedDeadlineCanBeRestoredWithItsIdAndReminders() = runBlocking {
        val id = repository.save(deadline(title = "Design document"))
        val removed = repository.delete(repository.get(id)!!)
        assertNull(repository.get(id))
        assertNull(reminders.scheduled[id])
        repository.restore(removed)
        assertEquals("Design document", repository.get(id)?.title)
        assertEquals(id, reminders.scheduled[id]?.id)
    }

    @Test
    fun deadlinesComeBackInDueOrder() = runBlocking {
        repository.save(deadline(title = "Later", due = later(days = 9)))
        repository.save(deadline(title = "Sooner", due = later(days = 1)))
        assertEquals(listOf("Sooner", "Later"), repository.deadlines.first().map { it.title })
    }

    @Test
    fun unitCodesAreTidiedUniqueAndColouredInTurn() = runBlocking {
        val first = repository.addUnit(" bsd   3204 ", " Software Testing ")
        assertEquals("BSD 3204", first.code)
        assertEquals("Software Testing", first.name)
        assertEquals(0, first.colour)
        assertEquals(1, repository.addUnit("BSD 3102", "Network Programming").colour)
        val duplicate = runCatching { repository.addUnit("Bsd 3204", "") }.exceptionOrNull()
        assertTrue(duplicate is DuplicateUnitException)
        assertEquals("There's already a unit called BSD 3204.", duplicate?.message)
    }

    @Test
    fun theHomeScreenFollowsTheDatabase() = runTest {
        SAMPLE_UNITS.forEach { db.units().insert(it) }
        SAMPLE_DEADLINES.forEach { db.deadlines().insert(it) }
        val vm = HomeViewModel(repository, CLOCK, ZONE, ticks = flowOf(Unit))
        val state = vm.state.first { !it.loading }
        assertEquals("Socket chat lab", state.nextUp?.title)
        assertEquals(5, state.sections.size)

        vm.setDone(2, true)
        val after = vm.state.first { s -> s.sections.any { it.items.any { item -> item.id == 2L && item.done } } }
        assertEquals("CAT 2", after.nextUp?.title)
    }

    @Test
    fun theEditScreenShowsErrorsAndSavesOnlyWhenValid() = runTest {
        val vm = EditViewModel(repository, CLOCK, ZONE, deadlineId = 0)
        assertFalse(vm.save())
        assertEquals(setOf(Field.TITLE, Field.DATE), vm.form.value.errors.keys)

        vm.edit { it.copy(title = "CAT 2") }
        assertEquals(setOf(Field.DATE), vm.form.value.errors.keys) // Typing a title clears its error.

        vm.edit { it.copy(date = LocalDate.of(2026, 12, 21), time = LocalTime.of(9, 0), kind = Kind.CAT, weight = "15") }
        assertTrue(vm.save())
        val saved = repository.deadlines.first().single()
        assertEquals("CAT 2", saved.title)
        assertEquals(at(2026, 12, 21, 9, 0), saved.due)
        assertEquals(15, saved.weight)
    }

    @Test
    fun editingLoadsTheDeadlineAndKeepsItsId() = runTest {
        val id = repository.save(deadline(title = "Final exam", kind = Kind.EXAM, due = at(2027, 1, 18, 9, 0)))
        val vm = EditViewModel(repository, CLOCK, ZONE, deadlineId = id)
        val form = vm.form.first { it.id == id }
        assertEquals("Final exam", form.title)
        assertEquals(LocalTime.of(9, 0), form.time)
        vm.edit { it.copy(title = "Final exam (room 4)") }
        assertTrue(vm.save())
        assertEquals(listOf("Final exam (room 4)"), repository.deadlines.first().map { it.title })
    }

    @Test
    fun addingAUnitFromTheEditScreenSelectsIt() = runTest {
        val vm = EditViewModel(repository, CLOCK, ZONE, deadlineId = 0)
        assertEquals("Use 2 to 12 letters, digits and spaces.", vm.addUnit("B", ""))
        assertNull(vm.addUnit("BSD 3204", "Software Testing"))
        val unit: CourseUnit = repository.units.first().single()
        assertEquals(unit.id, vm.form.value.unitId)
        assertEquals("There's already a unit called BSD 3204.", vm.addUnit("bsd 3204", ""))
    }
}
