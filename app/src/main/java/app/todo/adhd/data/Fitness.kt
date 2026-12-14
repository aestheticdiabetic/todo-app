package app.todo.adhd.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A gym exercise. muscle is a Muscle id; sub is an optional sub-group; secondary is a comma list of Muscle ids. */
@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscle: String,
    val sub: String? = null,
    val secondary: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val secondaryList: List<String> get() = secondary?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
    fun inGroup(m: String) = muscle == m || m in secondaryList
}

/** One logged set. For timed exercises (planks), reps holds seconds. kg = 0 means bodyweight. */
@Entity(tableName = "sets")
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val epochDay: Long,
    val kg: Double,
    val reps: Int,
    val timed: Boolean = false,
    /** The OpenAthlete session task this set was logged in, if any. */
    val taskId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "weights")
data class WeightEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val kg: Double,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE") fun allFlow(): Flow<List<Exercise>>
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE") suspend fun all(): List<Exercise>
    @Query("SELECT * FROM exercises WHERE id = :id") suspend fun get(id: Long): Exercise?
    @Query("SELECT * FROM exercises WHERE id = :id") fun flow(id: Long): Flow<Exercise?>
    @Query("SELECT * FROM exercises WHERE name = :name COLLATE NOCASE LIMIT 1") suspend fun byName(name: String): Exercise?
    @Query("SELECT COUNT(*) FROM exercises") suspend fun count(): Int
    @Insert suspend fun insert(e: Exercise): Long
    @Update suspend fun update(e: Exercise)
    @Delete suspend fun delete(e: Exercise)
}

@Dao
interface SetDao {
    @Query("SELECT * FROM sets ORDER BY epochDay, id") fun allFlow(): Flow<List<WorkoutSet>>
    @Query("SELECT * FROM sets WHERE exerciseId = :exerciseId ORDER BY epochDay DESC, id DESC")
    fun forExerciseFlow(exerciseId: Long): Flow<List<WorkoutSet>>
    @Query("SELECT * FROM sets WHERE exerciseId = :exerciseId ORDER BY epochDay DESC, id DESC")
    suspend fun forExercise(exerciseId: Long): List<WorkoutSet>
    @Query("SELECT * FROM sets WHERE taskId = :taskId ORDER BY id") fun forTaskFlow(taskId: Long): Flow<List<WorkoutSet>>
    @Query("DELETE FROM sets WHERE exerciseId = :exerciseId") suspend fun deleteForExercise(exerciseId: Long)
    @Insert suspend fun insert(s: WorkoutSet): Long
    @Delete suspend fun delete(s: WorkoutSet)
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights ORDER BY epochDay, id") fun allFlow(): Flow<List<WeightEntry>>
    @Query("SELECT * FROM weights ORDER BY epochDay, id") suspend fun all(): List<WeightEntry>
    @Insert suspend fun insert(w: WeightEntry): Long
    @Delete suspend fun delete(w: WeightEntry)
}

/** Muscle groups, in the order the Fitness tab shows them. */
data class Muscle(val id: String, val label: String, val subs: List<String> = emptyList())

object Muscles {
    const val LEGS = "LEGS"
    const val BACK = "BACK"
    const val CHEST = "CHEST"
    const val SHOULDERS = "SHOULDERS"
    const val ARMS = "ARMS"
    const val CORE = "CORE"
    const val OTHER = "OTHER"

    const val QUADS = "Quads"
    const val HAMS = "Hamstrings & glutes"
    const val CALVES = "Calves & shins"
    const val BICEPS = "Biceps"
    const val TRICEPS = "Triceps"

    val all = listOf(
        Muscle(LEGS, "Legs", listOf(QUADS, HAMS, CALVES)),
        Muscle(BACK, "Back"),
        Muscle(CHEST, "Chest"),
        Muscle(SHOULDERS, "Shoulders"),
        Muscle(ARMS, "Arms", listOf(BICEPS, TRICEPS)),
        Muscle(CORE, "Core"),
    )
    /** Exercises the app could not place; shown only when there are some. */
    val other = Muscle(OTHER, "Unsorted")

    fun label(id: String) = (all + other).firstOrNull { it.id == id }?.label ?: id

    data class Guess(val muscle: String, val sub: String?, val secondary: List<String>)

    /** Best guess at where an exercise belongs, from its name. The user can change it. */
    fun guess(name: String): Guess {
        val n = " " + name.lowercase().replace('-', ' ') + " "
        fun has(vararg words: String) = words.any { n.contains(it) }
        return when {
            has("plank", "crunch", "sit up", " abs", " ab ", "hollow", "dead bug", "pallof", "russian twist",
                "leg raise", "knee raise", "ab wheel", "rollout", "side bend", "bird dog") -> Guess(CORE, null, emptyList())
            has("calf", "calves", "tibialis", "shin") -> Guess(LEGS, CALVES, emptyList())
            has("leg curl", "hamstring", "nordic") -> Guess(LEGS, HAMS, emptyList())
            has("romanian", " rdl", "stiff leg", "good morning", "hip thrust", "glute", "bridge", "kettlebell swing") ->
                Guess(LEGS, HAMS, listOf(BACK))
            has("deadlift") -> Guess(LEGS, HAMS, listOf(BACK))
            has("squat", "lunge", "step up", "step down", "leg press", "leg extension", "wall sit", "pistol", "box jump") ->
                Guess(LEGS, QUADS, emptyList())
            has("overhead press", "shoulder press", "military press", "arnold", "lateral raise", "front raise",
                "rear delt", "face pull", "upright row", "shoulder") -> Guess(SHOULDERS, null, listOf(ARMS))
            has("bench", "push up", "press up", "chest", " fly", " flye", "pec ", "incline", "decline") -> Guess(CHEST, null, listOf(ARMS))
            has("dip") -> Guess(ARMS, TRICEPS, listOf(CHEST))
            has("pull up", "chin up", "pulldown", "pull down", " row", "lat ", "back extension", "shrug", "superman") ->
                Guess(BACK, null, if (has("pull up", "chin up", " row", "pulldown")) listOf(ARMS) else emptyList())
            has("curl", "bicep") -> Guess(ARMS, BICEPS, emptyList())
            has("tricep", "skull", "pushdown", "push down", "kickback", "close grip") -> Guess(ARMS, TRICEPS, emptyList())
            else -> Guess(OTHER, null, emptyList())
        }
    }

    /** A starting library, so search works before anything has been logged. */
    val starter = listOf(
        "Back squat", "Front squat", "Goblet squat", "Bulgarian split squat", "Walking lunge", "Leg press",
        "Leg extension", "Dumbbell step-up", "Eccentric step-down",
        "Trap bar deadlift", "Barbell Romanian deadlift", "Dumbbell single leg deadlift", "Hip thrust", "Leg curl",
        "Nordic hamstring curl", "Barbell standing calf raise", "Dumbbell single leg calf raise", "Tibialis raise",
        "Pull-up", "Chin-up", "Lat pulldown", "Barbell row", "Seated cable row", "Single arm dumbbell row", "Back extension",
        "Bench press", "Incline dumbbell press", "Push-up", "Dip",
        "Overhead press", "Dumbbell shoulder press", "Lateral raise", "Face pull",
        "Barbell curl", "Dumbbell curl", "Hammer curl", "Tricep pushdown", "Overhead tricep extension",
        "Front plank", "Weighted front plank", "Side plank", "Copenhagen plank", "Hanging leg raise", "Dead bug", "Pallof press",
    )
}

/** Body-weight maths. The shown weight is the mean of every entry in the last 7 days (today included). */
object WeightStats {
    data class Avg(val kg: Double, val count: Int, val endDay: Long)

    private fun window(entries: List<WeightEntry>, endDay: Long): List<WeightEntry> =
        entries.filter { it.epochDay in (endDay - 6)..endDay }

    /** Last 7 days' average; if there are no entries in that time, the last known average. */
    fun current(entries: List<WeightEntry>, today: Long): Avg? {
        val w = window(entries, today)
        if (w.isNotEmpty()) return Avg(w.map { it.kg }.average(), w.size, today)
        val last = entries.filter { it.epochDay <= today }.maxByOrNull { it.epochDay } ?: return null
        val lw = window(entries, last.epochDay)
        return Avg(lw.map { it.kg }.average(), lw.size, last.epochDay)
    }

    /** Change against the 7 days before the current window, or null if there are no entries then. */
    fun change(entries: List<WeightEntry>, today: Long): Double? {
        val now = current(entries, today) ?: return null
        val prev = window(entries, now.endDay - 7)
        if (prev.isEmpty()) return null
        return now.kg - prev.map { it.kg }.average()
    }

    /** One point per day that has entries (mean of that day), plus the rolling 7-day average for that day. */
    data class Point(val day: Long, val kg: Double, val avg: Double)

    fun series(entries: List<WeightEntry>, fromDay: Long, toDay: Long): List<Point> =
        entries.filter { it.epochDay in fromDay..toDay }.groupBy { it.epochDay }.toSortedMap().map { (day, list) ->
            Point(day, list.map { it.kg }.average(), window(entries, day).map { it.kg }.average())
        }
}
