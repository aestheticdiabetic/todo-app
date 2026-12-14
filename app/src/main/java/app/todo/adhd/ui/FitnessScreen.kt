package app.todo.adhd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.Exercise
import app.todo.adhd.data.Muscles
import app.todo.adhd.data.Repo
import app.todo.adhd.data.WeightStats
import app.todo.adhd.data.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** "90 kg × 5", "BW × 6" or "45 s". */
fun setLabel(s: WorkoutSet): String = when {
    s.timed && s.kg > 0 -> "${fmtKg(s.kg)} kg · ${s.reps} s"
    s.timed -> "${s.reps} s"
    s.kg > 0 -> "${fmtKg(s.kg)} kg × ${s.reps}"
    else -> "BW × ${s.reps}"
}

/** Heaviest set, then most reps. */
fun best(sets: List<WorkoutSet>): WorkoutSet? =
    sets.maxWithOrNull(compareBy<WorkoutSet>({ it.kg }, { it.reps }))

@Composable
fun FitnessScreen(modifier: Modifier, onWeight: () -> Unit, onGroup: (String) -> Unit, onExercise: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    val today = rememberToday()
    val exercises by remember { Repo.db.exercises().allFlow() }.collectAsState(initial = emptyList())
    val sets by remember { Repo.db.sets().allFlow() }.collectAsState(initial = emptyList())
    val weights by remember { Repo.db.weights().allFlow() }.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }

    val byExercise = sets.groupBy { it.exerciseId }
    val recent = sets.sortedByDescending { it.createdAt }.map { it.exerciseId }.distinct().take(5)
        .mapNotNull { id -> exercises.firstOrNull { it.id == id } }

    LazyColumn(
        modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Fitness", color = C.Ink, fontSize = 30.sp, fontWeight = FontWeight.SemiBold) }
        item {
            Row(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(C.Surface2)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = C.Muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search ${exercises.size} exercises", color = C.Muted, fontSize = 15.sp)
                    BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = TextStyle(color = C.Ink, fontSize = 15.sp, fontFamily = Lexend),
                        cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
                }
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = C.Muted)
                }
            }
        }

        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            val hits = exercises.filter { it.name.lowercase().contains(q) }
            items(hits, key = { "s" + it.id }) { e -> ExerciseRow(e, byExercise[e.id]) { onExercise(e.id) } }
            if (hits.none { it.name.equals(query.trim(), ignoreCase = true) }) item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                        val name = query.trim()
                        scope.launch(Dispatchers.IO) {
                            val e = Repo.exerciseFor(name)
                            launch(Dispatchers.Main) { query = ""; onExercise(e.id) }
                        }
                    }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Add, null, tint = C.Accent)
                    Spacer(Modifier.width(10.dp))
                    Text("Add “${query.trim()}” as a new exercise", color = C.Accent, fontSize = 15.sp)
                }
            }
            return@LazyColumn
        }

        item {
            val avg = WeightStats.current(weights, today)
            val change = WeightStats.change(weights, today)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.Surface).clickable(onClick = onWeight)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Body weight · 7-day avg", color = C.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    change?.let { Text((if (it <= 0) "−" else "+") + fmtKg(kotlin.math.abs(it).round1()) + " kg",
                        color = C.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                    if (avg != null) {
                        Text(fmtKg(avg.kg.round1()), color = C.Ink, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                        Text(" kg", color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 5.dp))
                    } else Text("No weigh-ins yet", color = C.Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    MiniBars(weights.filter { it.epochDay in (today - 6)..today }.groupBy { it.epochDay }
                        .mapValues { e -> e.value.map { it.kg }.average() }, today)
                }
            }
        }

        val groups = Muscles.all + if (exercises.any { it.muscle == Muscles.OTHER }) listOf(Muscles.other) else emptyList()
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                groups.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { m ->
                            val count = exercises.count { it.inGroup(m.id) }
                            Column(
                                Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(18.dp)).background(C.Surface)
                                    .clickable { onGroup(m.id) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(m.label, color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (m.subs.isNotEmpty()) m.subs.joinToString(" · ") { it.substringBefore(" &") }
                                     else "$count exercises", color = C.Muted, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionLabel("Recent", Modifier.padding(top = 4.dp)) }
            items(recent, key = { "r" + it.id }) { e -> ExerciseRow(e, byExercise[e.id], compact = true) { onExercise(e.id) } }
        }
    }
}

fun Double.round1() = Math.round(this * 10) / 10.0

@Composable
private fun MiniBars(byDay: Map<Long, Double>, today: Long) {
    val vals = byDay.values
    val lo = (vals.minOrNull() ?: 0.0) - 0.3
    val hi = (vals.maxOrNull() ?: 1.0) + 0.1
    Row(Modifier.height(34.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        for (d in (today - 6)..today) {
            val v = byDay[d]
            val h = if (v == null) 3.dp else (4 + ((v - lo) / (hi - lo) * 30)).dp
            Box(Modifier.width(6.dp).height(h).clip(RoundedCornerShape(2.dp)).background(if (v == null) C.Track else C.Accent))
        }
    }
}

@Composable
private fun ExerciseRow(e: Exercise, sets: List<WorkoutSet>?, compact: Boolean = false, onClick: () -> Unit) {
    val b = best(sets.orEmpty())
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (compact) 44.dp else 54.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(e.name, color = C.Ink, fontSize = if (compact) 14.sp else 15.sp)
                if (!compact) Text(Muscles.label(e.muscle) + (e.sub?.let { " · $it" } ?: ""), color = C.Muted, fontSize = 12.sp)
            }
            Text(b?.let { "Best " + setLabel(it) } ?: "", color = C.Muted, fontSize = 13.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Track))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupScreen(muscle: String, onBack: () -> Unit, onExercise: (Long) -> Unit) {
    val group = (Muscles.all + Muscles.other).first { it.id == muscle }
    val exercises by remember { Repo.db.exercises().allFlow() }.collectAsState(initial = emptyList())
    val sets by remember { Repo.db.sets().allFlow() }.collectAsState(initial = emptyList())
    var sub by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    val byExercise = sets.groupBy { it.exerciseId }
    val shown = exercises.filter { it.inGroup(muscle) && (sub == null || (it.muscle == muscle && it.sub == sub)) }
        .sortedByDescending { byExercise[it.id]?.maxOfOrNull { s -> s.createdAt } ?: 0L }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        BackHeader(group.label, "${shown.size} exercises", onBack) {
            IconButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add exercise", tint = C.Ink) }
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp)) {
            if (group.subs.isNotEmpty()) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    val colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Soft, selectedLabelColor = C.Accent,
                        labelColor = C.Ink)
                    FilterChip(selected = sub == null, onClick = { sub = null }, label = { Text("All") }, colors = colors)
                    group.subs.forEach { s -> FilterChip(selected = sub == s, onClick = { sub = s }, label = { Text(s) }, colors = colors) }
                }
            }
            if (shown.isEmpty()) item {
                Text("No exercises here yet. Tap + to add one.", color = C.Muted, fontSize = 15.sp, modifier = Modifier.padding(vertical = 16.dp))
            }
            items(shown, key = { it.id }) { e -> ExerciseRow(e, byExercise[e.id]) { onExercise(e.id) } }
        }
    }
    if (adding) ExerciseDialog(existing = null, defaultMuscle = muscle, defaultSub = sub, onDone = { adding = false })
}

@Composable
fun ExerciseScreen(exerciseId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val exercise by remember { Repo.db.exercises().flow(exerciseId) }.collectAsState(initial = null)
    val sets by remember { Repo.db.sets().forExerciseFlow(exerciseId) }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf(false) }
    val e = exercise ?: run {
        Box(Modifier.fillMaxSize().background(C.Bg))
        return
    }
    val last = sets.firstOrNull()
    val timed = last?.timed ?: false
    var kg by remember(last?.id) { mutableStateOf(last?.let { fmtKg(it.kg) } ?: "0") }
    var reps by remember(last?.id) { mutableStateOf(last?.reps?.toString() ?: if (timed) "30" else "8") }

    LazyColumn(Modifier.fillMaxSize().background(C.Bg), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            BackHeader(e.name, Muscles.label(e.muscle) + (e.sub?.let { " · $it" } ?: ""), onBack) {
                IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, contentDescription = "Edit exercise", tint = C.Ink) }
            }
        }
        val days = sets.groupBy { it.epochDay }.toSortedMap()
        if (days.size >= 2) item {
            val first = days.firstKey()
            val span = maxOf(1L, days.lastKey() - first).toFloat()
            val bests = days.map { (d, list) -> d to best(list)!! }
            val useReps = bests.all { it.second.kg == 0.0 }
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.Surface)
                .padding(16.dp)) {
                Text(if (useReps) (if (timed) "Longest hold" else "Most reps") else "Heaviest set", color = C.Muted, fontSize = 13.sp)
                TrendChart(
                    xs = bests.map { (it.first - first) / span },
                    dots = emptyList(),
                    line = bests.map { if (useReps) it.second.reps.toDouble() else it.second.kg },
                    modifier = Modifier.padding(top = 8.dp), height = 140.dp,
                )
            }
        }
        item {
            Column(
                Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.Surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Stepper("kg", kg, { kg = it }, 2.5, decimals = true)
                Stepper(if (timed) "seconds" else "reps", reps, { reps = it }, if (timed) 5.0 else 1.0, decimals = false)
                Button(
                    onClick = {
                        val k = parseNumber(kg) ?: 0.0
                        val r = reps.toIntOrNull() ?: return@Button
                        scope.launch(Dispatchers.IO) { Repo.logSet(e.id, k, r, timed, null) }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = C.OnAccent),
                ) { Text("Log set", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        if (sets.isEmpty()) item {
            Text("Nothing logged yet.", color = C.Muted, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp))
        }
        days.entries.reversed().forEach { (day, list) ->
            item(key = "h$day") {
                SectionLabel(LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy")),
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp))
            }
            items(list.sortedBy { it.id }, key = { "s" + it.id }) { s ->
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(setLabel(s), color = C.Ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { scope.launch(Dispatchers.IO) { Repo.deleteSet(s) } }) {
                        Icon(Icons.Filled.Close, contentDescription = "Delete set", tint = C.Muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
    if (editing) ExerciseDialog(existing = e, defaultMuscle = e.muscle, defaultSub = e.sub, onDone = { deleted ->
        editing = false
        if (deleted) onBack()
    })
}

/** Add or edit an exercise: name, main group, sub-group, and other groups it should also appear under. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseDialog(existing: Exercise?, defaultMuscle: String, defaultSub: String?, onDone: (deleted: Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var muscle by remember { mutableStateOf(if (defaultMuscle == Muscles.OTHER && existing == null) Muscles.LEGS else defaultMuscle) }
    var sub by remember { mutableStateOf(defaultSub) }
    var secondary by remember { mutableStateOf(existing?.secondaryList?.toSet() ?: emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Soft, selectedLabelColor = C.Accent, labelColor = C.Ink)

    AlertDialog(
        onDismissRequest = { onDone(false) },
        containerColor = C.Surface,
        title = { Text(if (existing == null) "New exercise" else "Edit exercise", color = C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") })
                SectionLabel("Muscle group")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Muscles.all.forEach { m ->
                        FilterChip(selected = muscle == m.id, onClick = { muscle = m.id; sub = null; secondary = secondary - m.id },
                            label = { Text(m.label) }, colors = colors)
                    }
                }
                val subs = Muscles.all.firstOrNull { it.id == muscle }?.subs.orEmpty()
                if (subs.isNotEmpty()) {
                    SectionLabel("Part")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subs.forEach { s -> FilterChip(selected = sub == s, onClick = { sub = if (sub == s) null else s },
                            label = { Text(s) }, colors = colors) }
                    }
                }
                SectionLabel("Also show under")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Muscles.all.filter { it.id != muscle }.forEach { m ->
                        FilterChip(selected = m.id in secondary,
                            onClick = { secondary = if (m.id in secondary) secondary - m.id else secondary + m.id },
                            label = { Text(m.label) }, colors = colors)
                    }
                }
                if (existing != null) TextButton(onClick = { confirmDelete = true }) { Text("Delete exercise", color = C.Amber) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                val e = (existing ?: Exercise(name = "", muscle = muscle)).copy(
                    name = name.trim(), muscle = muscle, sub = sub, secondary = secondary.joinToString(",").ifEmpty { null })
                scope.launch(Dispatchers.IO) { Repo.saveExercise(e) }
                onDone(false)
            }) { Text("Save", color = C.Accent) }
        },
        dismissButton = { TextButton(onClick = { onDone(false) }) { Text("Cancel", color = C.Muted) } },
    )
    if (confirmDelete && existing != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        containerColor = C.Surface,
        title = { Text("Delete ${existing.name}?", color = C.Ink) },
        text = { Text("Its logged sets are deleted too. This can't be undone.", color = C.Muted) },
        confirmButton = {
            TextButton(onClick = {
                scope.launch(Dispatchers.IO) { Repo.deleteExercise(existing) }
                confirmDelete = false
                onDone(true)
            }) { Text("Delete", color = C.Amber) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = C.Muted) } },
    )
}
