package app.todo.adhd.data

import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/** One event from the OpenAthlete calendar feed. */
data class FeedEvent(
    val uid: String,
    val epochDay: Long,
    val summary: String,
    val description: String,
    val categories: List<String>,
)

/** One exercise of a planned strength session. seconds is set instead of reps for timed holds. */
data class PlannedExercise(
    val name: String,
    val sets: Int,
    val reps: Int?,
    val seconds: Int?,
    val kg: Double?,
    val restSeconds: Int?,
)

object OpenAthlete {
    /** How far ahead sessions are added to the list. Further ones arrive as the days pass. */
    const val DAYS_AHEAD = 7

    data class SyncResult(val added: Int, val updated: Int, val removed: Int)

    fun fetch(url: String): String {
        val conn = URL(url.trim()).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "text/calendar")
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("OpenAthlete answered $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** Parses an iCalendar file into events (RFC 5545 line unfolding and text unescaping). */
    fun parse(ics: String): List<FeedEvent> {
        val lines = mutableListOf<String>()
        for (raw in ics.split("\r\n", "\n")) {
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && lines.isNotEmpty()) {
                lines[lines.size - 1] = lines.last() + raw.substring(1)
            } else lines.add(raw)
        }
        val out = mutableListOf<FeedEvent>()
        var props: MutableMap<String, String>? = null
        for (line in lines) {
            when {
                line == "BEGIN:VEVENT" -> props = mutableMapOf()
                line == "END:VEVENT" -> {
                    props?.let { p -> toEvent(p)?.let(out::add) }
                    props = null
                }
                props != null -> {
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val name = line.substring(0, colon).substringBefore(';').uppercase()
                        props[name] = line.substring(colon + 1)
                    }
                }
            }
        }
        return out
    }

    private fun toEvent(p: Map<String, String>): FeedEvent? {
        val uid = p["UID"] ?: return null
        val start = p["DTSTART"]?.take(8) ?: return null
        val day = try {
            LocalDate.of(start.substring(0, 4).toInt(), start.substring(4, 6).toInt(), start.substring(6, 8).toInt()).toEpochDay()
        } catch (_: Exception) { return null }
        return FeedEvent(
            uid = uid,
            epochDay = day,
            summary = unescape(p["SUMMARY"] ?: "Session"),
            description = unescape(p["DESCRIPTION"] ?: ""),
            categories = splitCategories(p["CATEGORIES"] ?: ""),
        )
    }

    private fun splitCategories(v: String): List<String> {
        val parts = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < v.length) {
            val c = v[i]
            if (c == '\\' && i + 1 < v.length) { sb.append(v[i + 1]); i += 2; continue }
            if (c == ',') { parts.add(sb.toString().trim()); sb.clear() } else sb.append(c)
            i++
        }
        if (sb.isNotBlank()) parts.add(sb.toString().trim())
        return parts.filter { it.isNotEmpty() }
    }

    fun unescape(v: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < v.length) {
            val c = v[i]
            if (c == '\\' && i + 1 < v.length) {
                when (val n = v[i + 1]) {
                    'n', 'N' -> sb.append('\n')
                    else -> sb.append(n)
                }
                i += 2
            } else { sb.append(c); i++ }
        }
        return sb.toString()
    }

    /** Short tag for the list: Run, Gym, Ride and so on. Null for notes. */
    fun tagFor(categories: List<String>): String? {
        val kind = categories.firstOrNull()?.lowercase() ?: ""
        val sport = categories.getOrNull(1)?.lowercase() ?: ""
        if (kind == "note") return null
        if (kind == "race") return "Race"
        return when {
            "weight" in sport || "strength" in sport -> "Gym"
            "trail" in sport -> "Trail run"
            "run" in sport -> "Run"
            "ride" in sport || "cycl" in sport || "bike" in sport -> "Ride"
            "swim" in sport -> "Swim"
            "walk" in sport || "hik" in sport -> "Walk"
            sport.isNotBlank() -> categories[1]
            else -> "Session"
        }
    }

    /**
     * Reads the exercises of a strength session from its description. OpenAthlete writes them under
     * "Workout:" as "- 4 ×" blocks holding "  - Trap bar deadlift · 5 reps · RPE 7" and "  - Recovery · 2 min 30",
     * or as single lines for sets that differ.
     */
    fun exercises(description: String?): List<PlannedExercise> {
        if (description.isNullOrBlank()) return emptyList()
        val all = description.split("\n")
        val start = all.indexOfFirst { it.trim().equals("Workout:", ignoreCase = true) }
        if (start < 0) return emptyList()
        val body = all.drop(start + 1).takeWhile { it.isNotBlank() }

        data class Acc(var sets: Int, val reps: Int?, val seconds: Int?, val kg: Double?, var rest: Int?)
        val order = mutableListOf<String>()
        val acc = mutableMapOf<String, Acc>()
        var repeat = 1
        var inBlock = false
        var lastName: String? = null
        val repeatRe = Regex("""^(\d+)\s*×.*$""")
        for (raw in body) {
            val indent = raw.length - raw.trimStart().length
            val text = raw.trim().removePrefix("-").trim()
            if (indent == 0) {
                val m = repeatRe.matchEntire(text)
                if (m != null) { repeat = m.groupValues[1].toInt(); inBlock = true; lastName = null; continue }
                inBlock = false
            }
            val parts = text.split(" · ").map { it.trim() }
            val name = parts.firstOrNull() ?: continue
            var reps: Int? = null
            var seconds: Int? = null
            var kg: Double? = null
            for (part in parts.drop(1)) {
                Regex("""^(\d+)\s*reps?$""").matchEntire(part)?.let { reps = it.groupValues[1].toInt() }
                Regex("""^([\d.]+)\s*kg$""").matchEntire(part)?.let { kg = it.groupValues[1].toDoubleOrNull() }
                durationSeconds(part)?.let { seconds = it }
            }
            val isRest = name.equals("Recovery", true) || name.equals("Rest", true)
            if (isRest) {
                if (seconds != null) lastName?.let { acc[it]?.rest = seconds }
                continue
            }
            if (reps == null && seconds == null) continue // not a strength step (e.g. a run interval)
            val sets = if (inBlock) repeat else 1
            val existing = acc[name]
            if (existing == null) {
                order.add(name)
                acc[name] = Acc(sets, reps, if (reps == null) seconds else null, kg, null)
            } else existing.sets += sets
            lastName = name
        }
        return order.map { n -> acc.getValue(n).let { PlannedExercise(n, it.sets, it.reps, it.seconds, it.kg, it.rest) } }
    }

    /** "45 s", "2 min", "2 min 30", "1 h" → seconds. */
    private fun durationSeconds(part: String): Int? {
        Regex("""^(\d+)\s*s$""").matchEntire(part)?.let { return it.groupValues[1].toInt() }
        Regex("""^(\d+)\s*min(?:\s+(\d+))?$""").matchEntire(part)?.let {
            return it.groupValues[1].toInt() * 60 + (it.groupValues[2].toIntOrNull() ?: 0)
        }
        Regex("""^(\d+)\s*h(?:\s+(\d+))?$""").matchEntire(part)?.let {
            return it.groupValues[1].toInt() * 3600 + (it.groupValues[2].toIntOrNull() ?: 0) * 60
        }
        return null
    }

    /** The description without the "Open in OpenAthlete" link line, for showing in the app. */
    fun readable(description: String?): String =
        description?.lines()?.filterNot { it.startsWith("Open in OpenAthlete") }?.joinToString("\n")?.trim() ?: ""

    /** Adds and updates session tasks from the feed. Done tasks are never changed. */
    suspend fun sync(db: AppDatabase, ics: String, today: Long): SyncResult {
        val events = parse(ics)
        val horizon = today + DAYS_AHEAD
        val seen = mutableSetOf<String>()
        var added = 0; var updated = 0; var removed = 0
        val tasks = db.tasks()
        for (e in events) {
            val tag = tagFor(e.categories) ?: continue
            if (e.epochDay < today || e.epochDay > horizon) continue
            seen.add(e.uid)
            val existing = tasks.byExternalId(e.uid)
            if (existing == null) {
                tasks.insert(Task(title = e.summary, dueEpochDay = e.epochDay, rollOver = false, kind = TaskKind.SESSION,
                    tag = tag, details = e.description, externalId = e.uid, sortOrder = tasks.maxOrder() + 1))
                added++
            } else if (!existing.done) {
                val next = existing.copy(title = e.summary, dueEpochDay = e.epochDay, tag = tag, details = e.description)
                if (next != existing) { tasks.update(next); updated++ }
            }
        }
        // Sessions removed from the plan, or moved past the window, come off the list until they are due.
        for (t in tasks.openExternal(today)) {
            if (t.externalId !in seen) { tasks.delete(t); removed++ }
        }
        return SyncResult(added, updated, removed)
    }
}
