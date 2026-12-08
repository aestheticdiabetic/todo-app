package app.todo.adhd

import android.app.Application
import app.todo.adhd.data.Repo
import app.todo.adhd.reminders.Notifier
import app.todo.adhd.reminders.ReminderScheduler
import app.todo.adhd.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TodoApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Notifier.createChannels(this)
        scope.launch {
            Repo.runMaintenance()
            Widgets.updateAll(this@TodoApp)
            ReminderScheduler.rescheduleAll(this@TodoApp)
        }
    }
}
