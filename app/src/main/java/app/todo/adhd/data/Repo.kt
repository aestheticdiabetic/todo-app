package app.todo.adhd.data

import android.content.Context
import app.todo.adhd.reminders.ReminderScheduler
import app.todo.adhd.widget.Widgets
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class RepeatSpec(val kind: String, val daysMask: Int = 0, val dayOfMonth: Int = 1)

/** Single place for all data changes, so widgets and reminders always stay in step. */
object Repo {
    @Volatile private var dbInstance: AppDatabase? = null
    lateinit var app: Context
        private set
    private val maintenanceLock = Mutex()

    val db: AppDatabase get() = dbInstance!!

    @Synchronized
    fun init(context: Context) {
        if (dbInstance != null) return
        app = context.applicationContext
        dbInstance = AppDatabase.build(app)
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    fun prefs() = app.getSharedPreferences("todo_prefs", Context.MODE_PRIVATE)

    var lastTickAt: Long
        get() = prefs().getLong("lastTickAt", 0L)
        set(v) { prefs().edit().putLong("lastTickAt", v).apply() }

    /** Which days count as the weekend (bit 0 = Monday ... bit 6 = Sunday). Default Sat + Sun. */
    var weekendMask: Int
        get() = prefs().getInt("weekendMask", 0b1100000)
        set(v) { prefs().edit().putInt("weekendMask", v).apply() }

    val weekdayMask: Int get() = 0b1111111 and weekendMask.inv()

    /** The days a schedule actually runs on, after applying the weekend setting. */
    fun effectiveMask(s: ReminderSchedule): Int = when (s.dayMode) {
        DayMode.EVERYDAY -> 0b1111111
        DayMode.WEEKDAYS -> weekdayMask
        DayMode.WEEKEND -> weekendMask
        else -> s.daysMask
    }

    suspend fun setWeekend(mask: Int) {
        weekendMask = mask
        ReminderScheduler.rescheduleAll(app)
    }

    /** Default reminder schedules, created on first launch. All of them can be edited or deleted. */
    suspend fun seedIfNeeded() {
        if (prefs().getBoolean("seeded", false)) return
        val dao = db.schedules()
        if (dao.all().isEmpty()) {
            dao.insert(ReminderSchedule(name = "Plan tomorrow", msgType = MsgType.PLAN_TOMORROW,
                trigger = Trigger.AT_TIME, dayMode = DayMode.EVERYDAY, timeMin = 21 * 60 + 30))
            dao.insert(ReminderSchedule(name = "Morning summary", msgType = MsgType.SUMMARY,
                trigger = Trigger.FIRST_UNLOCK, dayMode = DayMode.WEEKDAYS, timeMin = 6 * 60))
            dao.insert(ReminderSchedule(name = "Weekend morning summary", msgType = MsgType.SUMMARY,
                trigger = Trigger.FIRST_UNLOCK, dayMode = DayMode.WEEKEND, timeMin = 8 * 60 + 30))
            dao.insert(ReminderSchedule(name = "Extra nudges", msgType = MsgType.NUDGE,
                trigger = Trigger.INTERVAL, daysMask = 0b0010101, windowStartMin = 9 * 60,
                windowEndMin = 17 * 60, intervalMin = 45, pauseAfterTickMin = 45))
        }
        prefs().edit().putBoolean("seeded", true).apply()
    }

    /** Runs at startup, after boot and just after midnight. */
    suspend fun runMaintenance() = maintenanceLock.withLock {
        seedIfNeeded()
        val today = today()
        db.tasks().dropMissed(today)
        for (rule in db.rules().active()) generate(rule, today)
    }

    private suspend fun generate(rule: RecurringRule, today: Long) {
        // Never back-fill missed days: only today and tomorrow are created.
        val from = maxOf(rule.startEpochDay, rule.generatedThrough + 1, today)
        val through = today + 1
        var day = from
        while (day <= through) {
            if (matches(rule, LocalDate.ofEpochDay(day)) && db.tasks().countForRule(rule.id, day) == 0) {
                db.tasks().insert(Task(title = rule.title, dueEpochDay = day, rollOver = rule.rollOver,
                    ruleId = rule.id, sortOrder = db.tasks().maxOrder() + 1))
            }
            day++
        }
        if (through > rule.generatedThrough) db.rules().update(rule.copy(generatedThrough = through))
    }

    fun matches(rule: RecurringRule, date: LocalDate): Boolean = when (rule.kind) {
        "MONTHLY" -> date.dayOfMonth == minOf(rule.dayOfMonth, date.lengthOfMonth())
        else -> rule.daysMask and (1 shl (date.dayOfWeek.value - 1)) != 0
    }

    suspend fun addTask(
        title: String, dueEpochDay: Long?, someday: Boolean, group: String?,
        rollOver: Boolean, repeat: RepeatSpec?,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        if (repeat != null && dueEpochDay != null && !someday) {
            val id = db.rules().insert(RecurringRule(title = clean, kind = repeat.kind,
                daysMask = repeat.daysMask, dayOfMonth = repeat.dayOfMonth, rollOver = rollOver,
                startEpochDay = dueEpochDay, generatedThrough = dueEpochDay - 1))
            db.rules().get(id)?.let { generate(it, today()) }
        } else {
            db.tasks().insert(Task(title = clean, dueEpochDay = if (someday) null else dueEpochDay,
                someday = someday, somedayGroup = if (someday) group else null, rollOver = rollOver,
                sortOrder = db.tasks().maxOrder() + 1))
        }
        afterChange()
    }

    suspend fun toggleDone(t: Task) {
        if (t.done) {
            db.tasks().update(t.copy(done = false, doneEpochDay = null))
        } else {
            db.tasks().update(t.copy(done = true, doneEpochDay = today()))
            lastTickAt = System.currentTimeMillis()
        }
        afterChange()
    }

    suspend fun update(t: Task) { db.tasks().update(t); afterChange() }

    suspend fun delete(t: Task) { db.tasks().delete(t); afterChange() }

    suspend fun moveToToday(t: Task) {
        db.tasks().update(t.copy(someday = false, somedayGroup = null, dueEpochDay = today(),
            sortOrder = db.tasks().maxOrder() + 1))
        afterChange()
    }

    /** Saves a new order; the list is in display order. */
    suspend fun reorder(ordered: List<Task>) {
        db.tasks().updateAll(ordered.mapIndexed { i, t -> t.copy(sortOrder = i.toLong()) })
        afterChange()
    }

    suspend fun stopRepeating(t: Task) {
        val ruleId = t.ruleId ?: return
        db.rules().get(ruleId)?.let { db.rules().update(it.copy(active = false)) }
        db.tasks().deleteFutureForRule(ruleId, today())
        db.tasks().update(t.copy(ruleId = null))
        afterChange()
    }

    suspend fun saveSchedule(s: ReminderSchedule) {
        if (s.id == 0L) db.schedules().insert(s) else db.schedules().update(s)
        ReminderScheduler.rescheduleAll(app)
    }

    suspend fun deleteSchedule(s: ReminderSchedule) {
        ReminderScheduler.cancel(app, s.id)
        db.schedules().delete(s)
        ReminderScheduler.rescheduleAll(app)
    }

    suspend fun afterChange() {
        Widgets.updateAll(app)
        ReminderScheduler.rescheduleAll(app)
    }
}
