package app.todo.adhd.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

private val DAY_LETTERS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

fun fmtTime(min: Int): String {
    val h = min / 60; val m = min % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    val ampm = if (h < 12) "am" else "pm"
    return if (m == 0) "$h12 $ampm" else "%d:%02d %s".format(h12, m, ampm)
}

fun fmtDays(mask: Int): String = when (mask) {
    0b1111111 -> "Every day"
    0 -> "No days"
    else -> DAY_LETTERS.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.joinToString(", ")
}

fun dayLabel(s: ReminderSchedule): String = when (s.dayMode) {
    DayMode.EVERYDAY -> "Every day"
    DayMode.WEEKDAYS -> "Weekdays (${fmtDays(Repo.weekdayMask)})"
    DayMode.WEEKEND -> "Weekend (${fmtDays(Repo.weekendMask)})"
    else -> fmtDays(s.daysMask)
}

fun describeWhen(s: ReminderSchedule): String = when (s.trigger) {
    Trigger.FIRST_UNLOCK -> "First unlock after ${fmtTime(s.timeMin)} · ${dayLabel(s)}"
    Trigger.INTERVAL -> "Every ${s.intervalMin} min, ${fmtTime(s.windowStartMin)}–${fmtTime(s.windowEndMin)} · ${dayLabel(s)}"
    else -> "${dayLabel(s)} at ${fmtTime(s.timeMin)}"
}

fun describeWhat(s: ReminderSchedule): String {
    val base = when (s.msgType) {
        MsgType.PLAN_TOMORROW -> "Asks you to add anything for tomorrow’s list."
        MsgType.SUMMARY -> "Tells you how many things are on today’s list."
        else -> "Tells you what’s left and what’s next."
    }
    val extra = buildList {
        if (s.msgType != MsgType.PLAN_TOMORROW && s.onlyIfTasksRemain) add("Only while tasks remain.")
        if (s.trigger == Trigger.INTERVAL && s.pauseAfterTickMin > 0) add("Ticking one off pauses it for ${s.pauseAfterTickMin} min.")
    }
    return (listOf(base) + extra).joinToString(" ")
}

@Composable
fun RemindersScreen(modifier: Modifier, onEdit: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    val schedules by remember { Repo.db.schedules().allFlow() }.collectAsState(initial = emptyList())
    var weekend by remember { mutableStateOf(Repo.weekendMask) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(Modifier.padding(start = 8.dp, top = 28.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("When the app should nudge you", color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Reminders", color = C.Ink, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            }
        }
        item(key = "weekend") {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("My weekend", color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("Schedules set to “Weekdays” or “Weekend” follow these days.", color = C.Muted, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                        val on = weekend and (1 shl i) != 0
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (on) C.Accent else Color.Transparent)
                                .border(1.5.dp, if (on) C.Accent else C.Outline, RoundedCornerShape(12.dp))
                                .clickable {
                                    weekend = weekend xor (1 shl i)
                                    val m = weekend
                                    scope.launch(Dispatchers.IO) { Repo.setWeekend(m) }
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(d, color = if (on) Color.White else C.Ink, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        items(schedules, key = { "$weekend-${it.id}" }) { s ->
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Surface)
                    .clickable { onEdit(s.id) }.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (tint, ink) = when (s.msgType) {
                        MsgType.PLAN_TOMORROW -> C.Chip to C.AccentText
                        MsgType.SUMMARY -> C.AmberBg to C.Amber
                        else -> Color(0xFF143A36) to Color(0xFF7FE0CF)
                    }
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint), contentAlignment = Alignment.Center) {
                        Text(s.name.take(1).uppercase(), color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(s.name, color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(checked = s.enabled, onCheckedChange = { on ->
                        scope.launch(Dispatchers.IO) { Repo.saveSchedule(s.copy(enabled = on)) }
                    })
                }
                Column(Modifier.padding(start = 52.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(describeWhen(s), color = C.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(describeWhat(s), color = C.Muted, fontSize = 14.sp)
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { onEdit(0L) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.dp, C.Outline),
            ) { Text("+ New schedule", color = C.AccentText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
        item { BatteryCard() }
    }
}

/** Some phones kill background apps aggressively; this lets reminders keep working. */
@SuppressLint("BatteryLife")
@Composable
private fun BatteryCard() {
    val ctx = LocalContext.current
    val pm = ctx.getSystemService(PowerManager::class.java)
    var exempt by remember { mutableStateOf(pm.isIgnoringBatteryOptimizations(ctx.packageName)) }
    if (exempt) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(18.dp)).background(C.AmberBg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Make reminders reliable", color = C.Amber, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text("Your phone may put this app to sleep and delay reminders. Allowing it to run in the background stops that.",
            color = C.Ink, fontSize = 14.sp)
        TextButton(onClick = {
            try {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
            } catch (_: Exception) {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            exempt = pm.isIgnoringBatteryOptimizations(ctx.packageName)
        }) { Text("Allow", color = C.Amber, fontWeight = FontWeight.SemiBold) }
    }
}
