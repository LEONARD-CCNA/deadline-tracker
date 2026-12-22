package io.github.leonardccna.deadlines

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import io.github.leonardccna.deadlines.data.AppDatabase
import io.github.leonardccna.deadlines.reminders.MarkDoneReceiver
import io.github.leonardccna.deadlines.reminders.ReminderWorker
import io.github.leonardccna.deadlines.reminders.WorkReminderScheduler
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(AndroidJUnit4::class)
class RemindersTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        db = AppDatabase.inMemory(context)
        (context as DeadlinesApp).container = AppContainer(db, CLOCK, ZONE, FakeReminders())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun jobs(id: Long): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosByTag(WorkReminderScheduler.tag(id)).get()

    @Test
    fun aDeadlineGetsTwoRemindersWithTheRightDelays() {
        val scheduler = WorkReminderScheduler(context, CLOCK)
        scheduler.schedule(deadline(id = 7, due = later(days = 2)))
        val pending = jobs(7).filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(2, pending.size)
        val delays = pending.map { Duration.ofMillis(it.initialDelayMillis) }.sorted()
        assertEquals(listOf(Duration.ofDays(1), Duration.ofHours(45)), delays)
    }

    @Test
    fun rescheduleReplacesAndCancelClears() {
        val scheduler = WorkReminderScheduler(context, CLOCK)
        scheduler.schedule(deadline(id = 7, due = later(days = 2)))
        scheduler.schedule(deadline(id = 7, due = later(hours = 5)))
        val pending = jobs(7).filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(listOf(Duration.ofHours(2)), pending.map { Duration.ofMillis(it.initialDelayMillis) })
        scheduler.cancel(7)
        assertTrue(jobs(7).none { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun noRemindersForADeadlineTooCloseOrPast() {
        val scheduler = WorkReminderScheduler(context, CLOCK)
        scheduler.schedule(deadline(id = 8, due = later(hours = 2)))
        scheduler.schedule(deadline(id = 9, due = later(hours = -1)))
        assertTrue(jobs(8).isEmpty())
        assertTrue(jobs(9).isEmpty())
    }

    private fun runWorker(id: Long, offset: Duration): ListenableWorker.Result = runBlocking {
        TestListenableWorkerBuilder<ReminderWorker>(context)
            .setInputData(workDataOf(WorkReminderScheduler.KEY_ID to id, WorkReminderScheduler.KEY_OFFSET_MINUTES to offset.toMinutes()))
            .build()
            .doWork()
    }

    private fun notifications() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    @Test
    fun theReminderSaysWhatIsDueAndWhen() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val id = runBlocking { (context as DeadlinesApp).container.repository.save(deadline(title = "CAT 2", due = later(hours = 3))) }
        assertEquals(ListenableWorker.Result.success(), runWorker(id, Duration.ofHours(3)))
        val shown = notifications().single()
        assertEquals("CAT 2", shadowOf(shown).contentTitle.toString())
        assertEquals("CAT, due today, 15:00 (in 3 h)", shadowOf(shown).contentText.toString())
    }

    @Test
    fun aReminderDeliveredLateDoesntPretendThereIsTimeLeft() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val id = runBlocking { (context as DeadlinesApp).container.repository.save(deadline(title = "CAT 2", due = later(hours = -2))) }
        runWorker(id, Duration.ofHours(3))
        assertEquals("CAT, was due today, 10:00 (2 h late)", shadowOf(notifications().single()).contentText.toString())
    }

    @Test
    fun markDoneFinishesTheDeadlineAndClearsTheNotification() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val repository = (context as DeadlinesApp).container.repository
        val id = runBlocking { repository.save(deadline(title = "CAT 2", due = later(hours = 3))) }
        runWorker(id, Duration.ofHours(3))
        assertEquals("Mark done", notifications().single().actions.single().title.toString())
        runBlocking { MarkDoneReceiver.markDone(context, id) }
        assertTrue(runBlocking { repository.get(id) }!!.done)
        assertTrue(notifications().isEmpty())
        runBlocking { MarkDoneReceiver.markDone(context, 12345) } // deleted meanwhile: nothing to do, no crash
    }

    @Test
    fun finishedOrDeletedDeadlinesStayQuiet() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val repository = (context as DeadlinesApp).container.repository
        val done = runBlocking { repository.save(deadline(title = "Done already", done = true)) }
        assertEquals(ListenableWorker.Result.success(), runWorker(done, Duration.ofDays(1)))
        assertEquals(ListenableWorker.Result.success(), runWorker(12345, Duration.ofDays(1)))
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun withoutPermissionNothingIsShownAndNothingCrashes() {
        shadowOf(context as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val id = runBlocking { (context as DeadlinesApp).container.repository.save(deadline()) }
        assertEquals(ListenableWorker.Result.success(), runWorker(id, Duration.ofHours(3)))
        assertTrue(notifications().isEmpty())
    }
}
