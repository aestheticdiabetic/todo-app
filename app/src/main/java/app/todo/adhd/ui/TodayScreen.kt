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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Task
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

@Composable
fun TodayScreen(modifier: Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = rememberToday()
    val tasksFromDb by remember(today) { Repo.db.tasks().todayFlow(today) }.collectAsState(initial = emptyList())
    val upcoming by remember(today) { Repo.db.tasks().upcomingFlow(today) }.collectAsState(initial = emptyList())

    // Local copy so dragging is smooth; synced from the database whenever not dragging.
    var list by remember { mutableStateOf(listOf<Task>()) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(tasksFromDb) { if (!dragging) list = tasksFromDb }

    val doneCount = list.count { it.done }
    val total = list.size
    var showUpcoming by remember { mutableStateOf(false) }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 28.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
                        color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Today", color = C.Ink, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    if (total > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            LinearProgressIndicator(
                                progress = { doneCount.toFloat() / total },
                                modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(99.dp)),
                                color = C.Accent, trackColor = C.Track, drawStopIndicator = {},
                            )
                            Spacer(Modifier.width(12.dp))
                            Text("$doneCount of $total done", color = C.Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (list.isEmpty()) {
                item(key = "empty") {
                    Text("Nothing here yet. Tap Add, or the mic, to put something on today’s list.",
                        color = C.Muted, fontSize = 16.sp, modifier = Modifier.padding(8.dp))
                }
            }

            items(list, key = { it.id }) { t ->
                ReorderableItem(reorderState, key = t.id) { isDragging ->
                    TaskRow(
                        t = t, today = today, lifted = isDragging,
                        onToggle = { scope.launch(Dispatchers.IO) { Repo.toggleDone(t) } },
                        onOpen = { ctx.startActivity(QuickAddActivity.intent(ctx, taskId = t.id)) },
                        handle = {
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
                        },
                    )
                }
            }

            if (upcoming.isNotEmpty()) {
                item(key = "upcoming-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { showUpcoming = !showUpcoming }.padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Upcoming (${upcoming.size})", color = C.Muted, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(if (showUpcoming) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = C.Muted)
                    }
                }
                if (showUpcoming) {
                    items(upcoming, key = { "u" + it.id }) { t ->
                        val label = if (t.dueEpochDay == today + 1) "Tomorrow"
                                    else LocalDate.ofEpochDay(t.dueEpochDay ?: today).format(DateTimeFormatter.ofPattern("EEE d MMM"))
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Surface)
                                .clickable { ctx.startActivity(QuickAddActivity.intent(ctx, taskId = t.id)) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(t.title, color = C.Ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text(label, color = C.Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FloatingActionButton(
                onClick = { ctx.startActivity(QuickAddActivity.intent(ctx, voice = true)) },
                containerColor = C.Surface2, contentColor = C.Ink, shape = RoundedCornerShape(18.dp),
            ) { Icon(Icons.Filled.Mic, contentDescription = "Add by voice") }
            ExtendedFloatingActionButton(
                onClick = { ctx.startActivity(QuickAddActivity.intent(ctx)) },
                containerColor = C.Accent, contentColor = Color.White, shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Add", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            )
        }
    }
}

@Composable
private fun TaskRow(
    t: Task, today: Long, lifted: Boolean,
    onToggle: () -> Unit, onOpen: () -> Unit, handle: @Composable () -> Unit,
) {
    val carriedDays = (today - (t.dueEpochDay ?: today)).toInt()
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp))
            .background(if (lifted) C.Surface2 else C.Surface)
            .clickable(onClick = onOpen).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape)
                    .background(if (t.done) C.Accent else Color.Transparent)
                    .border(2.dp, if (t.done) C.Accent else C.DoneText, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (t.done) Icon(Icons.Filled.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                t.title, fontSize = 17.sp,
                color = if (t.done) C.DoneText else C.Ink,
                fontWeight = if (t.done) FontWeight.Normal else FontWeight.Medium,
                textDecoration = if (t.done) TextDecoration.LineThrough else null,
            )
            if (!t.done && (carriedDays > 0 || t.ruleId != null)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (carriedDays > 0) Pill(
                        if (carriedDays == 1) "Carried over · 1 day" else "Carried over · $carriedDays days",
                        C.Amber, C.AmberBg)
                    if (t.ruleId != null) Pill("↻ Repeats", C.AccentText, C.Chip)
                }
            }
        }
        handle()
    }
}

@Composable
fun Pill(text: String, fg: Color, bg: Color) {
    Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp))
}
