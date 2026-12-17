package app.todo.adhd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.OpenAthlete
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Task
import app.todo.adhd.data.TaskKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Today's date as epoch-day, refreshed every minute so the list flips over at midnight. */
@Composable
fun rememberToday(): Long {
    var today by remember { mutableLongStateOf(Repo.today()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000); today = Repo.today() }
    }
    return today
}

/** "Gym · 45 min · 7 exercises" style summary for an OpenAthlete task (the type is named in words, not a badge). */
fun sessionMeta(t: Task): String {
    val parts = mutableListOf<String>()
    t.details?.lines()?.firstOrNull { it.startsWith("Duration:") }?.let { parts.add(it.removePrefix("Duration:").trim()) }
    t.details?.lines()?.firstOrNull { it.startsWith("Distance:") }?.let { parts.add(it.removePrefix("Distance:").trim()) }
    val n = OpenAthlete.exercises(t.details).size
    if (n > 0) parts.add("$n exercises")
    return (listOf(t.tag ?: "From OpenAthlete") + parts).joinToString(" · ")
}

/**
 * Background for a task block: sessions get their Run/Gym/... hue, tasks you added get the theme accent,
 * both washed over [base] at the same [strength] so every row reads with equal weight.
 */
fun taskTint(t: Task, base: Color, strength: Float = 0.13f): Color =
    (if (t.kind == TaskKind.SESSION) SessionTint.over(t.tag, base, strength) else null)
        ?: C.Accent.copy(alpha = strength).compositeOver(base)

fun isLoggable(t: Task) = t.kind == TaskKind.SESSION && OpenAthlete.exercises(t.details).isNotEmpty()

@Composable
fun TodayScreen(modifier: Modifier, onOpenSession: (Long) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = rememberToday()
    val tasksFromDb by remember(today) { Repo.db.tasks().todayFlow(today) }.collectAsState(initial = emptyList())
    val upcomingAll by remember(today) { Repo.db.tasks().upcomingFlow(today) }.collectAsState(initial = emptyList())
    // The Upcoming section only looks one day ahead: tomorrow's tasks, and its count matches that.
    val upcoming = upcomingAll.filter { it.dueEpochDay == today + 1 }

    // Local copy of the open tasks so dragging is smooth; synced from the database whenever not dragging.
    var list by remember { mutableStateOf(listOf<Task>()) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(tasksFromDb) { if (!dragging) list = tasksFromDb.filter { !it.done } }
    val doneTasks = tasksFromDb.filter { it.done }

    val total = tasksFromDb.size
    val doneCount = doneTasks.size
    var showUpcoming by remember { mutableStateOf(false) }
    var showDone by remember { mutableStateOf(false) }
    var weighIn by remember { mutableStateOf<Task?>(null) }
    var sessionInfo by remember { mutableStateOf<Task?>(null) }

    fun tick(t: Task) {
        if (!t.done && t.kind == TaskKind.WEIGH_IN) { weighIn = t; return }
        scope.launch(Dispatchers.IO) { Repo.toggleDone(t) }
    }
    fun open(t: Task) {
        when {
            isLoggable(t) -> onOpenSession(t.id)
            t.kind == TaskKind.SESSION -> sessionInfo = t
            else -> ctx.startActivity(QuickAddActivity.intent(ctx, taskId = t.id))
        }
    }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = list.indexOfFirst { it.id == from.key }
        val toIdx = list.indexOfFirst { it.id == to.key }
        if (fromIdx >= 0 && toIdx >= 0) {
            list = list.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
        }
    }

    Box(modifier.fillMaxSize().background(C.Bg)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "header") {
                Box(Modifier.fillMaxWidth()) {
                    ContourLines(Modifier.matchParentSize().padding(bottom = 0.dp))
                    Column(Modifier.padding(top = 32.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Column(Modifier.weight(1f)) {
                                Text(LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
                                    color = C.Muted, fontSize = 13.sp)
                                Text("Today", color = C.Ink, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (total > 0) Text("$doneCount of $total done", color = C.Muted, fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 6.dp))
                        }
                        if (total > 0) {
                            LinearProgressIndicator(
                                progress = { doneCount.toFloat() / total },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                color = C.Accent, trackColor = C.Surface2, drawStopIndicator = {},
                            )
                        }
                    }
                }
            }

            if (list.isEmpty()) {
                item(key = "empty") {
                    Text(
                        if (doneCount > 0) "All done for today." else "Nothing here yet. Tap Add, or the mic, to put something on today’s list.",
                        color = C.Muted, fontSize = 16.sp, modifier = Modifier.padding(vertical = 12.dp))
                }
            }

            items(list, key = { it.id }) { t ->
                ReorderableItem(reorderState, key = t.id) { isDragging ->
                    val handle: @Composable () -> Unit = {
                        IconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(
                                onDragStarted = { dragging = true },
                                onDragStopped = {
                                    dragging = false
                                    val snapshot = list
                                    scope.launch(Dispatchers.IO) { Repo.reorder(snapshot) }
                                },
                            ),
                        ) { Icon(Icons.Filled.DragIndicator, contentDescription = "Drag to reorder", tint = C.Outline) }
                    }
                    if (t.id == list.first().id) {
                        Column {
                            NextUpCard(t, today, isDragging, onDone = { tick(t) }, onOpen = { open(t) }, handle = handle)
                            if (list.size > 1) SectionLabel("Later today", Modifier.padding(top = 20.dp, bottom = 4.dp))
                        }
                    } else {
                        TaskRow(t, today, isDragging, onToggle = { tick(t) }, onOpen = { open(t) }, handle = handle)
                    }
                }
            }

            if (doneTasks.isNotEmpty()) {
                item(key = "done-header") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showDone = !showDone }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel("${doneTasks.size} done", Modifier.weight(1f))
                        Icon(if (showDone) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = C.Muted)
                    }
                }
                if (showDone) items(doneTasks, key = { "d" + it.id }) { t ->
                    TaskRow(t, today, false, onToggle = { tick(t) }, onOpen = { open(t) }, handle = {})
                }
            }

            if (upcoming.isNotEmpty()) {
                item(key = "upcoming-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { showUpcoming = !showUpcoming }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel("Tomorrow (${upcoming.size})", Modifier.weight(1f))
                        Icon(if (showUpcoming) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = C.Muted)
                    }
                }
                if (showUpcoming) {
                    items(upcoming, key = { "u" + it.id }) { t ->
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp)).background(taskTint(t, C.Bg)).clickable { open(t) }
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(t.title, color = C.Ink, fontSize = 15.sp)
                            if (t.kind == TaskKind.SESSION) Text(sessionMeta(t), color = C.Muted, fontSize = 12.sp, maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingActionButton(
                onClick = { ctx.startActivity(QuickAddActivity.intent(ctx, voice = true)) },
                containerColor = C.Surface2, contentColor = C.Ink, shape = RoundedCornerShape(28.dp),
            ) { Icon(Icons.Filled.Mic, contentDescription = "Add by voice") }
            FloatingActionButton(
                onClick = { ctx.startActivity(QuickAddActivity.intent(ctx)) },
                containerColor = C.Accent, contentColor = C.OnAccent, shape = RoundedCornerShape(28.dp),
            ) { Icon(Icons.Filled.Add, contentDescription = "Add task") }
        }
    }

    weighIn?.let { t ->
        WeighInDialog(
            onSave = { kg -> weighIn = null; scope.launch(Dispatchers.IO) { Repo.completeWeighIn(t, kg) } },
            onSkip = { weighIn = null; scope.launch(Dispatchers.IO) { Repo.completeWeighIn(t, null) } },
            onCancel = { weighIn = null },
        )
    }

    sessionInfo?.let { t ->
        AlertDialog(
            onDismissRequest = { sessionInfo = null },
            containerColor = C.Surface,
            title = { Text(t.title, color = C.Ink) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    t.tag?.let { Row(Modifier.padding(bottom = 10.dp)) { Tag(it) } }
                    Text(OpenAthlete.readable(t.details).ifBlank { "No details in OpenAthlete." }, color = C.Ink, fontSize = 14.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { sessionInfo = null; if (!t.done) tick(t) }) {
                    Text(if (t.done) "Close" else "Mark done", color = C.Accent)
                }
            },
            dismissButton = { if (!t.done) TextButton(onClick = { sessionInfo = null }) { Text("Close", color = C.Muted) } },
        )
    }
}

@Composable
private fun NextUpCard(
    t: Task, today: Long, lifted: Boolean,
    onDone: () -> Unit, onOpen: () -> Unit, handle: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(
                taskTint(t, if (lifted) C.Surface2 else C.Surface, 0.18f)
            )
            .clickable(onClick = onOpen).padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Next up", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            handle()
        }
        Text(t.title, color = C.Ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp,
            modifier = Modifier.padding(end = 12.dp))
        val meta = when {
            t.kind == TaskKind.SESSION -> sessionMeta(t)
            t.kind == TaskKind.WEIGH_IN -> "Asks for your weight when ticked"
            else -> metaFor(t, today)
        }
        if (meta.isNotEmpty()) Text(meta, color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
        Row(Modifier.padding(end = 12.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val primary = when {
                isLoggable(t) -> "Start logging"
                t.kind == TaskKind.WEIGH_IN -> "Enter weight"
                else -> "Done"
            }
            Button(
                onClick = if (isLoggable(t)) onOpen else onDone,
                modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = C.OnAccent),
            ) { Text(primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            OutlinedButton(
                onClick = if (isLoggable(t) || t.kind == TaskKind.WEIGH_IN) onDone else onOpen,
                modifier = Modifier.height(48.dp), shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, C.Track),
            ) {
                Text(if (isLoggable(t) || t.kind == TaskKind.WEIGH_IN) "Done" else "Edit", color = C.Ink, fontSize = 15.sp)
            }
        }
    }
}

private fun metaFor(t: Task, today: Long): String {
    val carried = (today - (t.dueEpochDay ?: today)).toInt()
    val parts = mutableListOf<String>()
    if (carried == 1) parts.add("Carried over from yesterday") else if (carried > 1) parts.add("Carried over $carried days")
    if (t.ruleId != null) parts.add("Repeats")
    return parts.joinToString(" · ")
}

@Composable
private fun TaskRow(
    t: Task, today: Long, lifted: Boolean,
    onToggle: () -> Unit, onOpen: () -> Unit, handle: @Composable () -> Unit,
) {
    val carriedDays = (today - (t.dueEpochDay ?: today)).toInt()
    val base = if (lifted) C.Surface2 else C.Bg
    val tint = taskTint(t, base, if (t.done) 0.07f else 0.13f)
    Column(
        Modifier.fillMaxWidth()
            .padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp))
            .background(tint)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onOpen)
                .padding(vertical = 6.dp).padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TickCircle(t.done, onToggle)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    t.title, fontSize = 16.sp,
                    color = if (t.done) C.DoneText else C.Ink,
                    textDecoration = if (t.done) TextDecoration.LineThrough else null,
                )
                if (!t.done) {
                    val sub = when (t.kind) {
                        TaskKind.SESSION -> sessionMeta(t)
                        TaskKind.WEIGH_IN -> "Asks for your weight"
                        else -> null
                    }
                    if (carriedDays > 0 || t.ruleId != null || sub != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Carried-over pill: amber toned down by half (blended 50% into the row colour).
                            if (carriedDays > 0) Pill(if (carriedDays == 1) "1 day ago" else "$carriedDays days ago",
                                C.Amber.copy(alpha = 0.5f).compositeOver(tint), C.AmberBg.copy(alpha = 0.5f).compositeOver(tint))
                            if (t.ruleId != null) Pill("↻ Repeats", C.AccentText, C.Chip)
                            sub?.let { Text(it, color = C.Muted, fontSize = 12.sp, maxLines = 1) }
                        }
                    }
                }
            }
            handle()
        }
    }
}

@Composable
fun Pill(text: String, fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color) {
    Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp))
}
