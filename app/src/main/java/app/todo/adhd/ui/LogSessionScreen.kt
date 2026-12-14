package app.todo.adhd.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.Exercise
import app.todo.adhd.data.OpenAthlete
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Task
import app.todo.adhd.data.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun restLabel(s: Int): String = when {
    s >= 60 && s % 60 == 0 -> "${s / 60} min"
    s >= 60 -> "${s / 60} min ${s % 60}"
    else -> "$s s"
}

/** Logs an OpenAthlete strength session one exercise at a time, with the planned sets pre-filled. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogSessionScreen(taskId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var task by remember { mutableStateOf<Task?>(null) }
    var exercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var lastSets by remember { mutableStateOf<Map<Long, WorkoutSet>>(emptyMap()) }
    val plan = remember(task?.details) { OpenAthlete.exercises(task?.details) }
    val logged by remember { Repo.db.sets().forTaskFlow(taskId) }.collectAsState(initial = emptyList())
    var index by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(taskId) {
        withContext(Dispatchers.IO) {
            val t = Repo.db.tasks().get(taskId)
            val p = OpenAthlete.exercises(t?.details)
            val ex = p.map { Repo.exerciseFor(it.name) }
            // The most recent set of each exercise from earlier sessions, for "last time" and pre-filling.
            val last = ex.associate { e -> e.id to Repo.db.sets().forExercise(e.id).firstOrNull { it.taskId != taskId } }
                .filterValues { it != null }.mapValues { it.value!! }
            withContext(Dispatchers.Main) { task = t; exercises = ex; lastSets = last }
        }
    }

    val t = task
    if (t == null || plan.isEmpty() || exercises.size != plan.size) {
        Column(Modifier.fillMaxSize().background(C.Bg)) {
            BackHeader(t?.title ?: "Session", onBack = onBack)
            if (t != null && plan.isEmpty()) Text("This session has no exercises to log.", color = C.Muted,
                modifier = Modifier.padding(20.dp))
        }
        return
    }

    val i = index.coerceIn(0, plan.lastIndex)
    val p = plan[i]
    val ex = exercises[i]
    val done = logged.filter { it.exerciseId == ex.id }
    val last = lastSets[ex.id]
    val timed = p.seconds != null
    val prev = done.lastOrNull()
    var kg by remember(ex.id, done.size) {
        mutableStateOf(fmtKg(prev?.kg ?: last?.kg ?: p.kg ?: 0.0))
    }
    var reps by remember(ex.id, done.size) {
        mutableStateOf((prev?.reps ?: p.reps ?: p.seconds ?: last?.reps ?: 8).toString())
    }
    val allPlannedDone = done.size >= p.sets
    val isLast = i == plan.lastIndex

    Column(Modifier.fillMaxSize().background(C.Bg).imePadding()) {
        BackHeader(t.title, "Exercise ${i + 1} of ${plan.size}", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                t.tag?.let { Row(Modifier.padding(bottom = 6.dp)) { Tag(it) } }
                Text(ex.name, color = C.Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                val planText = buildList {
                    add("Plan ${p.sets} × " + (p.reps?.toString() ?: p.seconds?.let { "$it s" } ?: "?"))
                    p.restSeconds?.let { add("rest ${restLabel(it)}") }
                    last?.let { add("last time ${setLabel(it)}") }
                }.joinToString(" · ")
                Text(planText, color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                done.forEach { s ->
                    Box(Modifier.height(38.dp).clip(RoundedCornerShape(12.dp)).background(C.Surface2).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center) {
                        Text(setLabel(s) + " ✓", color = C.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(Modifier.height(38.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.Accent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text("Set ${done.size + 1}" + if (allPlannedDone) " (extra)" else "", color = C.Accent, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold)
                }
            }

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.Surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Stepper("Weight, kg", kg, { kg = it }, 2.5, decimals = true)
                Stepper(if (timed) "Seconds" else "Reps", reps, { reps = it }, if (timed) 5.0 else 1.0, decimals = false)
            }

            Button(
                onClick = {
                    val r = reps.toIntOrNull() ?: return@Button
                    val k = parseNumber(kg) ?: 0.0
                    scope.launch(Dispatchers.IO) { Repo.logSet(ex.id, k, r, timed, taskId) }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp),
                colors = if (allPlannedDone) ButtonDefaults.buttonColors(containerColor = C.Surface2, contentColor = C.Ink)
                         else ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = C.OnAccent),
            ) { Text("Log set ${done.size + 1}", fontSize = 17.sp, fontWeight = FontWeight.Bold) }

            plan.getOrNull(i + 1)?.let { n ->
                Text("Next: ${n.name}, ${n.sets} × ${n.reps ?: n.seconds?.let { "$it s" } ?: "?"}" +
                    (lastSets[exercises[i + 1].id]?.let { ", last ${setLabel(it)}" } ?: ""), color = C.Muted, fontSize = 13.sp)
            }
        }

        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { index = i - 1 }, enabled = i > 0,
                modifier = Modifier.height(52.dp), shape = RoundedCornerShape(26.dp), border = BorderStroke(1.dp, C.Track),
            ) { Text("Back", color = if (i > 0) C.Ink else C.Muted) }
            Button(
                onClick = {
                    if (isLast) {
                        scope.launch(Dispatchers.IO) {
                            val fresh = Repo.db.tasks().get(taskId)
                            if (fresh != null && !fresh.done) Repo.toggleDone(fresh)
                            withContext(Dispatchers.Main) { onBack() }
                        }
                    } else index = i + 1
                },
                modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(26.dp),
                colors = if (allPlannedDone) ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = C.OnAccent)
                         else ButtonDefaults.buttonColors(containerColor = C.Surface2, contentColor = C.Ink),
            ) { Text(if (isLast) "Finish session" else "Next exercise", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}
