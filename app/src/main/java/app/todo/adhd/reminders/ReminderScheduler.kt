package app.todo.adhd.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.todo.adhd.data.ReminderSchedule
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Trigger
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object ReminderScheduler {
    const val ACTION_FIRE = "app.todo.adhd.FIRE"
    const val ACTION_MAINTENANCE = "app.todo.adhd.MAINTENANCE"
    const val EXTRA_ID = "scheduleId"
    private const val MAINTENANCE_CODE = 999_999

    fun dayEnabled(mask: Int, date: LocalDate) = mask and (1 shl (date.dayOfWeek.value - 1)) != 0

    private fun at(date: LocalDate, minutes: Int): LocalDateTime =
        date.atTime(minutes / 60, minutes % 60)

    /** Next time an AT_TIME or INTERVAL schedule should fire, or null. FIRST_UNLOCK is event-driven. */
    fun nextFire(s: ReminderSchedule, now: LocalDateTime, lastTickAt: Long): LocalDateTime? {
        when (s.trigger) {
            Trigger.AT_TIME -> {
                for (d in 0..7) {
                    val date = now.toLocalDate().plusDays(d.toLong())
                    if (!dayEnabled(Repo.effectiveMask(s), date)) continue
                    val t = at(date, s.timeMin)
                    if (t.isAfter(now)) return t
                }
            }
            Trigger.INTERVAL -> {
                val pausedUntil = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(lastTickAt + s.pauseAfterTickMin * 60_000L), ZoneId.systemDefault())
                val earliest = if (pausedUntil.isAfter(now)) pausedUntil else now
                val step = s.intervalMin.coerceAtLeast(5)
                for (d in 0..7) {
                    val date = now.toLocalDate().plusDays(d.toLong())
                    if (!dayEnabled(Repo.effectiveMask(s), date)) continue
                    var m = s.windowStartMin
                    while (m <= s.windowEndMin) {
                        val t = at(date, m)
                        if (t.isAfter(earliest)) return t
                        m += step
                    }
                }
            }
        }
        return null
    }

    private fun firePending(ctx: Context, id: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(ctx, id.toInt(),
            Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_ID, id),
            flags or PendingIntent.FLAG_IMMUTABLE)

    fun cancel(ctx: Context, id: Long) {
        val pi = firePending(ctx, id, PendingIntent.FLAG_NO_CREATE) ?: return
        ctx.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    private fun setAlarm(ctx: Context, whenMillis: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pi)
        }
    }

    suspend fun rescheduleAll(ctx: Context) {
        Repo.init(ctx)
        val now = LocalDateTime.now()
        val schedules = Repo.db.schedules().all()
        val lastTick = Repo.lastTickAt
        for (s in schedules) {
            cancel(ctx, s.id)
            if (!s.enabled) continue
            val next = nextFire(s, now, lastTick) ?: continue
            val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            firePending(ctx, s.id, PendingIntent.FLAG_UPDATE_CURRENT)?.let { setAlarm(ctx, millis, it) }
        }
        scheduleMaintenance(ctx)
        UnlockService.sync(ctx, schedules.any { it.enabled && it.trigger == Trigger.FIRST_UNLOCK })
    }

    private fun scheduleMaintenance(ctx: Context) {
        val next = LocalDate.now().plusDays(1).atTime(0, 1)
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(ctx, MAINTENANCE_CODE,
            Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_MAINTENANCE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setAlarm(ctx, millis, pi)
    }
}
