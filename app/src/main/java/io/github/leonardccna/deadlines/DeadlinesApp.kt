package io.github.leonardccna.deadlines

import android.app.Application
import android.content.Context
import io.github.leonardccna.deadlines.data.AppDatabase
import io.github.leonardccna.deadlines.data.ReminderScheduler
import io.github.leonardccna.deadlines.data.Repository
import io.github.leonardccna.deadlines.reminders.Notifications
import io.github.leonardccna.deadlines.reminders.WorkReminderScheduler
import java.time.Clock
import java.time.ZoneId

/** Everything the screens need, built once. Tests build their own with an in-memory database and a fixed clock. */
class AppContainer(
    val database: AppDatabase,
    val clock: Clock,
    val zone: ZoneId,
    reminders: ReminderScheduler,
) {
    val repository = Repository(database, reminders)

    companion object {
        fun create(context: Context): AppContainer {
            val clock = Clock.systemDefaultZone()
            return AppContainer(AppDatabase.open(context), clock, ZoneId.systemDefault(), WorkReminderScheduler(context, clock))
        }
    }
}

class DeadlinesApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.create(this)
        Notifications.createChannel(this)
    }
}
