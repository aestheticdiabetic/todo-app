package app.todo.adhd.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.todo.adhd.data.Repo
import app.todo.adhd.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try { block() } catch (_: Throwable) { } finally { pending.finish() }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync {
        Repo.init(context)
        when (intent.action) {
            ReminderScheduler.ACTION_FIRE -> {
                val id = intent.getLongExtra(ReminderScheduler.EXTRA_ID, -1)
                Repo.db.schedules().get(id)?.let { s ->
                    if (s.enabled && ReminderScheduler.dayEnabled(Repo.effectiveMask(s), java.time.LocalDate.now())) {
                        Notifier.post(context, s)
                    }
                }
            }
            ReminderScheduler.ACTION_MAINTENANCE -> {
                Repo.runMaintenance(sync = false)
                Widgets.updateAll(context)
            }
        }
        ReminderScheduler.rescheduleAll(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync {
        Repo.init(context)
        Repo.runMaintenance(sync = false)
        Widgets.updateAll(context)
        ReminderScheduler.rescheduleAll(context)
    }
}
