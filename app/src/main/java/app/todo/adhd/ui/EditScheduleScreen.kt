package app.todo.adhd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.DayMode
import app.todo.adhd.data.MsgType
import app.todo.adhd.data.ReminderSchedule
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Trigger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun Label(text: String) = Text(text, color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun Stepper(label: String, value: Int, unit: String, step: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { onChange((value - step).coerceAtLeast(min)) }, modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("−", fontSize = 20.sp, color = C.Ink)
        }
        Text("$value $unit", color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(80.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        OutlinedButton(onClick = { onChange((value + step).coerceAtMost(max)) }, modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("+", fontSize = 20.sp, color = C.Ink)
        }
    }
}

@Composable
private fun TimeBox(label: String, minutes: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).border(1.5.dp, C.Outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, color = C.Muted, fontSize = 12.sp)
        Text(fmtTime(minutes), color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditScheduleScreen(id: Long, modifier: Modifier, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf<ReminderSchedule?>(null) }
    var editingTime by remember { mutableStateOf<String?>(null) } // "time", "start", "end"

    LaunchedEffect(id) {
        s = if (id == 0L) ReminderSchedule(name = "New reminder", msgType = MsgType.NUDGE, trigger = Trigger.INTERVAL)
            else withContext(Dispatchers.IO) { Repo.db.schedules().get(id) }
    }
    val cur = s ?: return

    Column(modifier.fillMaxSize().background(C.Bg)) {
        Row(Modifier.padding(start = 8.dp, top = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.Ink) }
            Text(if (id == 0L) "New schedule" else cur.name, color = C.Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(value = cur.name, onValueChange = { s = cur.copy(name = it) },
                label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))

            Card {
                Label("What it says")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(cur.msgType == MsgType.PLAN_TOMORROW, { s = cur.copy(msgType = MsgType.PLAN_TOMORROW) }, { Text("Plan tomorrow") })
                    FilterChip(cur.msgType == MsgType.SUMMARY, { s = cur.copy(msgType = MsgType.SUMMARY) }, { Text("Today’s count") })
                    FilterChip(cur.msgType == MsgType.NUDGE, { s = cur.copy(msgType = MsgType.NUDGE) }, { Text("Nudge: what’s next") })
                }
            }

            Card {
                Label("When it comes")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(cur.trigger == Trigger.AT_TIME, { s = cur.copy(trigger = Trigger.AT_TIME) }, { Text("At a set time") })
                    FilterChip(cur.trigger == Trigger.FIRST_UNLOCK, { s = cur.copy(trigger = Trigger.FIRST_UNLOCK) }, { Text("First unlock after") })
                    FilterChip(cur.trigger == Trigger.INTERVAL, { s = cur.copy(trigger = Trigger.INTERVAL) }, { Text("Repeating") })
                }
                when (cur.trigger) {
                    Trigger.INTERVAL -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TimeBox("From", cur.windowStartMin, Modifier.weight(1f)) { editingTime = "start" }
                            TimeBox("Until", cur.windowEndMin, Modifier.weight(1f)) { editingTime = "end" }
                        }
                        Stepper("Remind me every", cur.intervalMin, "min", 15, 15, 240) { s = cur.copy(intervalMin = it) }
                    }
                    else -> TimeBox(if (cur.trigger == Trigger.FIRST_UNLOCK) "First unlock after" else "At",
                        cur.timeMin, Modifier.fillMaxWidth()) { editingTime = "time" }
                }
            }

            Card {
                Label("Which days")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(cur.dayMode == DayMode.EVERYDAY, { s = cur.copy(dayMode = DayMode.EVERYDAY) }, { Text("Every day") })
                    FilterChip(cur.dayMode == DayMode.WEEKDAYS, { s = cur.copy(dayMode = DayMode.WEEKDAYS) }, { Text("Weekdays") })
                    FilterChip(cur.dayMode == DayMode.WEEKEND, { s = cur.copy(dayMode = DayMode.WEEKEND) }, { Text("Weekend") })
                    FilterChip(cur.dayMode == DayMode.CUSTOM, { s = cur.copy(dayMode = DayMode.CUSTOM) }, { Text("Pick days") })
                }
                when (cur.dayMode) {
                    DayMode.WEEKDAYS -> Text("Your weekdays: ${fmtDays(Repo.weekdayMask)}. Change your weekend on the Reminders screen.",
                        color = C.Muted, fontSize = 13.sp)
                    DayMode.WEEKEND -> Text("Your weekend: ${fmtDays(Repo.weekendMask)}. Change it on the Reminders screen.",
                        color = C.Muted, fontSize = 13.sp)
                    else -> {}
                }
                if (cur.dayMode == DayMode.CUSTOM) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                        val on = cur.daysMask and (1 shl i) != 0
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (on) C.Accent else Color.Transparent)
                                .border(1.5.dp, if (on) C.Accent else C.Outline, RoundedCornerShape(12.dp))
                                .clickable { s = cur.copy(daysMask = cur.daysMask xor (1 shl i)) },
                            contentAlignment = Alignment.Center,
                        ) { Text(d, color = if (on) Color.White else C.Ink, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }

            if (cur.msgType != MsgType.PLAN_TOMORROW || cur.trigger == Trigger.INTERVAL) {
                Card {
                    if (cur.msgType != MsgType.PLAN_TOMORROW) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Only if tasks remain", color = C.Ink, fontSize = 16.sp)
                                Text("Stays quiet once today is done", color = C.Muted, fontSize = 13.sp)
                            }
                            Switch(cur.onlyIfTasksRemain, { s = cur.copy(onlyIfTasksRemain = it) })
                        }
                    }
                    if (cur.trigger == Trigger.INTERVAL) {
                        HorizontalDivider(color = C.Track)
                        Stepper("Pause after ticking one off", cur.pauseAfterTickMin, "min", 15, 0, 240) {
                            s = cur.copy(pauseAfterTickMin = it)
                        }
                    }
                }
            }

            if (cur.trigger == Trigger.FIRST_UNLOCK) {
                Text("A silent notification sits in the Silent section of your notifications so the app can notice your first unlock.",
                    color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }

            Button(
                onClick = { scope.launch { withContext(Dispatchers.IO) { Repo.saveSchedule(cur) }; onClose() } },
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = Color.White),
            ) { Text("Save", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

            if (id != 0L) {
                TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { Repo.deleteSchedule(cur) }; onClose() } },
                    modifier = Modifier.fillMaxWidth()) { Text("Delete schedule", color = C.Amber) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    editingTime?.let { which ->
        val initial = when (which) { "start" -> cur.windowStartMin; "end" -> cur.windowEndMin; else -> cur.timeMin }
        TimeDialog(initial, onDismiss = { editingTime = null }) { m ->
            s = when (which) {
                "start" -> cur.copy(windowStartMin = m)
                "end" -> cur.copy(windowEndMin = m)
                else -> cur.copy(timeMin = m)
            }
            editingTime = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialMin: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMin / 60, initialMinute = initialMin % 60, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimePicker(state = state) },
        containerColor = C.Surface,
    )
}
