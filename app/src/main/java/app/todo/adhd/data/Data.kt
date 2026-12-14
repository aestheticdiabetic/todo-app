package app.todo.adhd.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** A single to-do. Dated tasks have dueEpochDay; Someday tasks have someday = true. */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueEpochDay: Long? = null,
    val someday: Boolean = false,
    val somedayGroup: String? = null,
    val done: Boolean = false,
    val doneEpochDay: Long? = null,
    val sortOrder: Long = 0,
    /** If not done on its day: true = carry it to the next day, false = drop it. */
    val rollOver: Boolean = true,
    /** Set when this task was created by a recurring rule. */
    val ruleId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** TaskKind: null for an ordinary task, WEIGH_IN asks for a weight when ticked, SESSION came from OpenAthlete. */
    val kind: String? = null,
    /** Short label shown beside the title, e.g. Run or Gym. */
    val tag: String? = null,
    /** Longer text, e.g. an OpenAthlete session description. */
    val details: String? = null,
    /** OpenAthlete event UID, so each sync updates the same task. */
    val externalId: String? = null,
)

object TaskKind {
    const val WEIGH_IN = "WEIGH_IN"
    const val SESSION = "SESSION"
}

/** A recurring task. Instances are generated as ordinary Tasks for today and tomorrow. */
@Entity(tableName = "rules")
data class RecurringRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** "WEEKLY" (uses daysMask) or "MONTHLY" (uses dayOfMonth). */
    val kind: String,
    /** bit 0 = Monday ... bit 6 = Sunday */
    val daysMask: Int = 0,
    val dayOfMonth: Int = 1,
    val rollOver: Boolean = true,
    val startEpochDay: Long,
    val generatedThrough: Long,
    val active: Boolean = true,
    /** Copied onto each generated task as Task.kind (see TaskKind). */
    val taskKind: String? = null,
)

object MsgType {
    const val PLAN_TOMORROW = "PLAN_TOMORROW"
    const val SUMMARY = "SUMMARY"
    const val NUDGE = "NUDGE"
}

object DayMode {
    const val EVERYDAY = "EVERYDAY"
    const val WEEKDAYS = "WEEKDAYS"
    const val WEEKEND = "WEEKEND"
    const val CUSTOM = "CUSTOM"
}

object Trigger {
    const val AT_TIME = "AT_TIME"
    const val FIRST_UNLOCK = "FIRST_UNLOCK"
    const val INTERVAL = "INTERVAL"
}

@Entity(tableName = "schedules")
data class ReminderSchedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val msgType: String,
    val trigger: String,
    val enabled: Boolean = true,
    /** DayMode: EVERYDAY, WEEKDAYS, WEEKEND (both follow the user's weekend setting) or CUSTOM (uses daysMask). */
    val dayMode: String = DayMode.CUSTOM,
    val daysMask: Int = 0b1111111,
    /** Minutes after midnight. Used by AT_TIME and FIRST_UNLOCK ("after this time"). */
    val timeMin: Int = 21 * 60 + 30,
    val windowStartMin: Int = 9 * 60,
    val windowEndMin: Int = 17 * 60,
    val intervalMin: Int = 45,
    val onlyIfTasksRemain: Boolean = true,
    val pauseAfterTickMin: Int = 45,
    val lastFiredEpochDay: Long = -1,
)

@Dao
interface TaskDao {
    @Query(
        "SELECT * FROM tasks WHERE someday = 0 AND ((done = 0 AND dueEpochDay <= :today) " +
            "OR (done = 1 AND doneEpochDay = :today)) ORDER BY sortOrder, id"
    )
    fun todayFlow(today: Long): Flow<List<Task>>

    @Query(
        "SELECT * FROM tasks WHERE someday = 0 AND ((done = 0 AND dueEpochDay <= :today) " +
            "OR (done = 1 AND doneEpochDay = :today)) ORDER BY sortOrder, id"
    )
    suspend fun today(today: Long): List<Task>

    @Query("SELECT * FROM tasks WHERE someday = 0 AND done = 0 AND dueEpochDay > :today ORDER BY dueEpochDay, sortOrder, id")
    fun upcomingFlow(today: Long): Flow<List<Task>>

    @Query("SELECT COUNT(*) FROM tasks WHERE someday = 0 AND done = 0 AND dueEpochDay = :day")
    suspend fun countDue(day: Long): Int

    @Query("SELECT * FROM tasks WHERE someday = 1 AND done = 0 ORDER BY somedayGroup, sortOrder, id")
    fun somedayFlow(): Flow<List<Task>>

    @Query("SELECT DISTINCT somedayGroup FROM tasks WHERE someday = 1 AND somedayGroup IS NOT NULL")
    suspend fun somedayGroups(): List<String>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): Task?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM tasks")
    suspend fun maxOrder(): Long

    @Query("SELECT COUNT(*) FROM tasks WHERE ruleId = :ruleId AND dueEpochDay = :day")
    suspend fun countForRule(ruleId: Long, day: Long): Int

    @Query("DELETE FROM tasks WHERE someday = 0 AND done = 0 AND rollOver = 0 AND dueEpochDay < :today")
    suspend fun dropMissed(today: Long)

    @Query("DELETE FROM tasks WHERE ruleId = :ruleId AND done = 0 AND dueEpochDay > :today")
    suspend fun deleteFutureForRule(ruleId: Long, today: Long)

    @Query("SELECT * FROM tasks WHERE externalId = :uid LIMIT 1")
    suspend fun byExternalId(uid: String): Task?

    @Query("SELECT * FROM tasks WHERE externalId IS NOT NULL AND done = 0 AND dueEpochDay >= :today")
    suspend fun openExternal(today: Long): List<Task>

    @Query("UPDATE tasks SET kind = :kind WHERE ruleId = :ruleId AND done = 0")
    suspend fun setKindForRule(ruleId: Long, kind: String?)

    @Insert suspend fun insert(t: Task): Long
    @Update suspend fun update(t: Task)
    @Update suspend fun updateAll(ts: List<Task>)
    @Delete suspend fun delete(t: Task)
}

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules WHERE active = 1") suspend fun active(): List<RecurringRule>
    @Query("SELECT * FROM rules WHERE id = :id") suspend fun get(id: Long): RecurringRule?
    @Insert suspend fun insert(r: RecurringRule): Long
    @Update suspend fun update(r: RecurringRule)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY id") fun allFlow(): Flow<List<ReminderSchedule>>
    @Query("SELECT * FROM schedules ORDER BY id") suspend fun all(): List<ReminderSchedule>
    @Query("SELECT * FROM schedules WHERE id = :id") suspend fun get(id: Long): ReminderSchedule?
    @Insert suspend fun insert(s: ReminderSchedule): Long
    @Update suspend fun update(s: ReminderSchedule)
    @Delete suspend fun delete(s: ReminderSchedule)
}

@Database(
    entities = [Task::class, RecurringRule::class, ReminderSchedule::class,
        Exercise::class, WorkoutSet::class, WeightEntry::class],
    version = 2, exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao
    abstract fun rules(): RuleDao
    abstract fun schedules(): ScheduleDao
    abstract fun exercises(): ExerciseDao
    abstract fun sets(): SetDao
    abstract fun weights(): WeightDao

    companion object {
        /** Adds the fitness tables and the new task columns. Existing tasks, rules and reminders are kept. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `kind` TEXT")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `tag` TEXT")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `details` TEXT")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `externalId` TEXT")
                db.execSQL("ALTER TABLE `rules` ADD COLUMN `taskKind` TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS `exercises` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `muscle` TEXT NOT NULL, `sub` TEXT, `secondary` TEXT, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `sets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`exerciseId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `kg` REAL NOT NULL, `reps` INTEGER NOT NULL, " +
                    "`timed` INTEGER NOT NULL, `taskId` INTEGER, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `weights` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`epochDay` INTEGER NOT NULL, `kg` REAL NOT NULL, `createdAt` INTEGER NOT NULL)")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "todo.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
