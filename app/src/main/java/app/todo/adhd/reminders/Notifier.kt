package app.todo.adhd.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.todo.adhd.R
import app.todo.adhd.data.MsgType
import app.todo.adhd.data.ReminderSchedule
import app.todo.adhd.data.Repo
import app.todo.adhd.ui.MainActivity
import app.todo.adhd.ui.QuickAddActivity
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

object Notifier {
    const val CH_REMINDERS = "reminders"
    const val CH_BACKGROUND = "background"
    const val ONGOING_ID = 1

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Plan-tomorrow prompts, morning summaries and nudges"
            })
        nm.createNotificationChannel(
            NotificationChannel(CH_BACKGROUND, "Background (silent)", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Keeps the first-unlock morning summary working"
                setShowBadge(false)
            })
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun ongoing(ctx: Context): Notification =
        NotificationCompat.Builder(ctx, CH_BACKGROUND)
            .setSmallIcon(R.drawable.ic_check)
            .setContentText("Watching for your morning unlock")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openApp(ctx))
            .build()

    private fun plural(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"

    /** Builds and shows the notification for a schedule. Returns false if it was skipped. */
    suspend fun post(ctx: Context, s: ReminderSchedule): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false

        val today = Repo.today()
        val todays = Repo.db.tasks().today(today)
        val remaining = todays.filter { !it.done }
        val carried = remaining.count { (it.dueEpochDay ?: today) < today }

        val builder = NotificationCompat.Builder(ctx, CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_check)
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        when (s.msgType) {
            MsgType.PLAN_TOMORROW -> {
                val tomorrow = LocalDate.now().plusDays(1)
                val count = Repo.db.tasks().countDue(tomorrow.toEpochDay())
                val dayName = tomorrow.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                builder.setContentTitle("Anything to add for tomorrow?")
                    .setContentText("$dayName has ${plural(count, "task", "tasks")} so far")
                val add = PendingIntent.getActivity(ctx, 1,
                    QuickAddActivity.intent(ctx, whenChoice = "tomorrow"),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                builder.addAction(0, "+ Add for tomorrow", add)
            }
            MsgType.SUMMARY -> {
                if (s.onlyIfTasksRemain && remaining.isEmpty()) return false
                val title = if (remaining.isEmpty()) "Nothing on today’s list yet"
                            else "Good morning: ${plural(remaining.size, "thing", "things")} on today’s list"
                builder.setContentTitle(title)
                if (carried > 0) builder.setContentText("Including $carried carried over")
                else if (remaining.isNotEmpty()) builder.setContentText("First up: ${remaining.first().title}")
            }
            else -> { // NUDGE
                if (s.onlyIfTasksRemain && remaining.isEmpty()) return false
                builder.setContentTitle("${plural(remaining.size, "thing", "things")} left today")
                remaining.firstOrNull()?.let { builder.setContentText("Next up: ${it.title}") }
            }
        }
        try {
            NotificationManagerCompat.from(ctx).notify(1000 + s.id.toInt(), builder.build())
        } catch (_: SecurityException) { return false }
        return true
    }
}
