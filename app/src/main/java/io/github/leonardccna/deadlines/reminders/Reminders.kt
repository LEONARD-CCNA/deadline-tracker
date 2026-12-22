package io.github.leonardccna.deadlines.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.leonardccna.deadlines.DeadlinesApp
import io.github.leonardccna.deadlines.MainActivity
import io.github.leonardccna.deadlines.R
import io.github.leonardccna.deadlines.data.ReminderScheduler
import io.github.leonardccna.deadlines.model.Deadline
import io.github.leonardccna.deadlines.model.REMINDER_OFFSETS
import io.github.leonardccna.deadlines.model.reminderText
import io.github.leonardccna.deadlines.model.reminderTimes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration

/**
 * Reminders through WorkManager, which keeps them across reboots and app updates. Each deadline gets one job per
 * reminder, all tagged with the deadline's id so they can be cancelled together.
 */
class WorkReminderScheduler(
    private val context: Context,
    private val clock: Clock,
    private val offsets: List<Duration> = REMINDER_OFFSETS,
) : ReminderScheduler {

    override fun schedule(deadline: Deadline) {
        val work = WorkManager.getInstance(context)
        work.cancelAllWorkByTag(tag(deadline.id))
        val now = clock.instant()
        val upcoming = reminderTimes(deadline.due, now, offsets).toSet()
        for (offset in offsets) {
            val at = deadline.due.minus(offset)
            if (at !in upcoming) continue
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(Duration.between(now, at))
                .setInputData(workDataOf(KEY_ID to deadline.id, KEY_OFFSET_MINUTES to offset.toMinutes()))
                .addTag(tag(deadline.id))
                .build()
            work.enqueueUniqueWork("${tag(deadline.id)}-${offset.toMinutes()}", ExistingWorkPolicy.REPLACE, request)
        }
    }

    override fun cancel(deadlineId: Long) {
        WorkManager.getInstance(context).cancelAllWorkByTag(tag(deadlineId))
    }

    companion object {
        const val KEY_ID = "deadlineId"
        const val KEY_OFFSET_MINUTES = "offsetMinutes"
        fun tag(deadlineId: Long) = "deadline-$deadlineId"
    }
}

/** Fires one reminder. Looks the deadline up first, so a deadline finished or deleted since stays quiet. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(WorkReminderScheduler.KEY_ID, -1)
        val container = (applicationContext as DeadlinesApp).container
        val deadline = container.repository.get(id) ?: return Result.success()
        if (deadline.done) return Result.success()
        val text = reminderText(deadline.due, container.clock.instant(), container.zone)
        Notifications.show(applicationContext, deadline, "${deadline.kind.label}, $text")
        return Result.success()
    }
}

/** The "Mark done" button on a reminder: finishes the deadline without opening the app. */
class MarkDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(WorkReminderScheduler.KEY_ID, -1)
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                markDone(context.applicationContext, id)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        /** Goes through the repository, so the deadline's other reminder is cancelled too. */
        suspend fun markDone(context: Context, id: Long) {
            val repository = (context as DeadlinesApp).container.repository
            repository.get(id)?.let { if (!it.done) repository.setDone(it, true) }
            NotificationManagerCompat.from(context).cancel(id.toInt())
        }
    }
}

object Notifications {
    const val CHANNEL = "reminders"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = context.getString(R.string.channel_description)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Android 13 and later ask the user before an app may notify. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun canNotify(context: Context): Boolean =
        !needsPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    @SuppressLint("MissingPermission") // Checked by canNotify just above.
    fun show(context: Context, deadline: Deadline, text: String) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            deadline.id.toInt(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val done = PendingIntent.getBroadcast(
            context,
            deadline.id.toInt(),
            Intent(context, MarkDoneReceiver::class.java).putExtra(WorkReminderScheduler.KEY_ID, deadline.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(deadline.title)
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, context.getString(R.string.mark_done), done)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(deadline.id.toInt(), notification)
    }
}
