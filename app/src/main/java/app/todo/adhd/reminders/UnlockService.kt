package app.todo.adhd.reminders

import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Trigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime

/**
 * Android only tells a running app about unlocks, so this service stays alive with a
 * silent, minimised notification and sends the morning summary on the first unlock
 * after each schedule's time.
 */
class UnlockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val unlocked = when (intent.action) {
                Intent.ACTION_USER_PRESENT -> true
                // With no lock screen set, the screen turning on is the "unlock".
                Intent.ACTION_SCREEN_ON -> !getSystemService(KeyguardManager::class.java).isKeyguardLocked
                else -> false
            }
            if (unlocked) scope.launch { onUnlock() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, Notifier.ONGOING_ID, Notifier.ongoing(this), type)
        return START_STICKY
    }

    private suspend fun onUnlock() = lock.withLock {
        Repo.init(this)
        val today = LocalDate.now()
        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        for (s in Repo.db.schedules().all()) {
            if (!s.enabled || s.trigger != Trigger.FIRST_UNLOCK) continue
            if (!ReminderScheduler.dayEnabled(Repo.effectiveMask(s), today)) continue
            if (nowMin < s.timeMin || s.lastFiredEpochDay == today.toEpochDay()) continue
            Notifier.post(this, s)
            Repo.db.schedules().update(s.copy(lastFiredEpochDay = today.toEpochDay()))
        }
    }

    override fun onDestroy() {
        running = false
        try { unregisterReceiver(receiver) } catch (_: Exception) { }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        @Volatile var running = false

        fun sync(ctx: Context, needed: Boolean) {
            val intent = Intent(ctx, UnlockService::class.java)
            if (needed && !running) {
                try { ContextCompat.startForegroundService(ctx, intent) } catch (_: Exception) { }
            } else if (!needed && running) {
                ctx.stopService(intent)
            }
        }
    }
}
