package app.todo.adhd.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.RepeatSpec
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Task
import app.todo.adhd.data.TaskKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Translucent activity holding the add/edit sheet, so the widget and notifications can open it directly. */
class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        C.load()
        val whenChoice = intent.getStringExtra(EXTRA_WHEN) ?: "today"
        val voice = intent.getBooleanExtra(EXTRA_VOICE, false)
        val taskId = intent.getLongExtra(EXTRA_TASK, 0L)
        setContent {
            TodoTheme {
                var task by remember { mutableStateOf<Task?>(null) }
                var loaded by remember { mutableStateOf(taskId == 0L) }
                LaunchedEffect(taskId) {
                    if (taskId != 0L) {
                        task = withContext(Dispatchers.IO) { Repo.db.tasks().get(taskId) }
                        loaded = true
                    }
                }
                if (loaded) TaskSheet(existing = task, initialWhen = whenChoice, startVoice = voice, onClose = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_WHEN = "when"
        const val EXTRA_VOICE = "voice"
        const val EXTRA_TASK = "taskId"

        fun intent(ctx: Context, whenChoice: String = "today", voice: Boolean = false, taskId: Long = 0L) =
            Intent(ctx, QuickAddActivity::class.java)
                .putExtra(EXTRA_WHEN, whenChoice)
                .putExtra(EXTRA_VOICE, voice)
                .putExtra(EXTRA_TASK, taskId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

private enum class When { TODAY, TOMORROW, DATE, SOMEDAY }

private enum class Repeat(val label: String) {
    NEVER("Never"), DAILY("Every day"), WEEKDAYS("Weekdays"), WEEKLY("Every week"), MONTHLY("Every month")
}

private val DEFAULT_GROUPS = listOf("Goals", "Projects")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskSheet(existing: Task?, initialWhen: String, startVoice: Boolean, onClose: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = LocalDate.now()

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var whenSel by remember {
        val due: Long? = existing?.dueEpochDay
        val t0 = today.toEpochDay()
        mutableStateOf(
            when {
                existing?.someday == true -> When.SOMEDAY
                due != null -> when {
                    due <= t0 -> When.TODAY
                    due == t0 + 1 -> When.TOMORROW
                    else -> When.DATE
                }
                initialWhen == "tomorrow" -> When.TOMORROW
                initialWhen == "someday" -> When.SOMEDAY
                else -> When.TODAY
            }
        )
    }
    var pickedDate by remember {
        mutableStateOf(existing?.dueEpochDay?.let { LocalDate.ofEpochDay(it) }?.takeIf { it.isAfter(today) } ?: today.plusDays(2))
    }
    var group by remember { mutableStateOf(existing?.somedayGroup ?: DEFAULT_GROUPS.first()) }
    var groups by remember { mutableStateOf(DEFAULT_GROUPS) }
    var repeat by remember { mutableStateOf(Repeat.NEVER) }
    var rollOver by remember { mutableStateOf(existing?.rollOver ?: true) }
    var askWeight by remember { mutableStateOf(existing?.kind == TaskKind.WEIGH_IN) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRepeatMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        groups = (DEFAULT_GROUPS + withContext(Dispatchers.IO) { Repo.db.tasks().somedayGroups() }).distinct()
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) title = text.replaceFirstChar { it.uppercase() }
        }
    }
    fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say the task")
        try { voiceLauncher.launch(i) } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "No voice typing app found on this phone", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (startVoice) listen() else try { focus.requestFocus() } catch (_: Exception) { }
    }

    fun dueDate(): LocalDate = when (whenSel) {
        When.TODAY -> today
        When.TOMORROW -> today.plusDays(1)
        else -> pickedDate
    }

    fun save() {
        if (title.isBlank()) return
        scope.launch {
            withContext(Dispatchers.IO) {
                val someday = whenSel == When.SOMEDAY
                if (existing == null) {
                    val d = dueDate()
                    val spec = when (repeat) {
                        Repeat.NEVER -> null
                        Repeat.DAILY -> RepeatSpec("WEEKLY", 0b1111111)
                        Repeat.WEEKDAYS -> RepeatSpec("WEEKLY", Repo.weekdayMask)
                        Repeat.WEEKLY -> RepeatSpec("WEEKLY", 1 shl (d.dayOfWeek.value - 1))
                        Repeat.MONTHLY -> RepeatSpec("MONTHLY", dayOfMonth = d.dayOfMonth)
                    }
                    Repo.addTask(title, d.toEpochDay(), someday, group, rollOver, if (someday) null else spec,
                        taskKind = if (askWeight && !someday) TaskKind.WEIGH_IN else null)
                } else {
                    val keepOverdueDate = whenSel == When.TODAY && (existing.dueEpochDay ?: Long.MAX_VALUE) < today.toEpochDay()
                    val updated = existing.copy(
                        title = title.trim(),
                        someday = someday,
                        somedayGroup = if (someday) group else null,
                        dueEpochDay = if (someday) null else if (keepOverdueDate) existing.dueEpochDay else dueDate().toEpochDay(),
                        rollOver = rollOver,
                    )
                    Repo.update(updated)
                    val wantWeigh = askWeight && !someday
                    if (existing.kind != TaskKind.SESSION && wantWeigh != (existing.kind == TaskKind.WEIGH_IN)) {
                        Repo.setWeighIn(updated, wantWeigh)
                    }
                }
            }
            onClose()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = C.Surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 20.dp).imePadding().navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(if (existing == null) "New task" else "Edit task", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.Ink)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    placeholder = { Text("What needs doing?") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                )
                FilledIconButton(onClick = { listen() }, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.Mic, contentDescription = "Speak instead")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("When", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = whenSel == When.TODAY, onClick = { whenSel = When.TODAY }, label = { Text("Today") })
                    FilterChip(selected = whenSel == When.TOMORROW, onClick = { whenSel = When.TOMORROW }, label = { Text("Tomorrow") })
                    FilterChip(selected = whenSel == When.DATE, onClick = { whenSel = When.DATE; showDatePicker = true },
                        label = { Text(if (whenSel == When.DATE) pickedDate.format(DateTimeFormatter.ofPattern("EEE d MMM")) else "Pick a date") })
                    FilterChip(selected = whenSel == When.SOMEDAY, onClick = { whenSel = When.SOMEDAY }, label = { Text("Someday") })
                }
            }

            if (whenSel == When.SOMEDAY) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Group", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.forEach { g -> FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g) }) }
                    }
                }
            } else {
                Column {
                    HorizontalDivider(color = C.Track)
                    if (existing == null) {
                        Box0 {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Repeat", modifier = Modifier.weight(1f), color = C.Ink, fontSize = 16.sp)
                                TextButton(onClick = { showRepeatMenu = true }) {
                                    Text(if (repeat == Repeat.WEEKLY) "Every ${dueDate().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}" else repeat.label,
                                        color = C.AccentText)
                                }
                                DropdownMenu(expanded = showRepeatMenu, onDismissRequest = { showRepeatMenu = false }) {
                                    Repeat.entries.forEach { r ->
                                        DropdownMenuItem(text = { Text(r.label) }, onClick = { repeat = r; showRepeatMenu = false })
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = C.Track)
                    } else if (existing.ruleId != null) {
                        Row(modifier = Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Repeating task", modifier = Modifier.weight(1f), color = C.Ink, fontSize = 16.sp)
                            TextButton(onClick = {
                                scope.launch { withContext(Dispatchers.IO) { Repo.stopRepeating(existing) }; onClose() }
                            }) { Text("Stop repeating", color = C.AccentText) }
                        }
                        HorizontalDivider(color = C.Track)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("If not done, roll over to the next day", modifier = Modifier.weight(1f), color = C.Ink, fontSize = 16.sp)
                        Switch(checked = rollOver, onCheckedChange = { rollOver = it })
                    }
                    if (existing?.kind != TaskKind.SESSION) {
                        HorizontalDivider(color = C.Track)
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Ask for my weight when ticked", color = C.Ink, fontSize = 16.sp)
                                Text("Saves it to Fitness › Body weight", color = C.Muted, fontSize = 13.sp)
                            }
                            Switch(checked = askWeight, onCheckedChange = { askWeight = it })
                        }
                    }
                }
            }

            Button(
                onClick = { save() }, enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = C.OnAccent),
            ) {
                Text(
                    when {
                        existing != null -> "Save"
                        whenSel == When.SOMEDAY -> "Add to Someday"
                        whenSel == When.TODAY -> "Add to Today"
                        whenSel == When.TOMORROW -> "Add to Tomorrow"
                        else -> "Add"
                    }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold
                )
            }

            if (existing != null) {
                TextButton(onClick = {
                    scope.launch { withContext(Dispatchers.IO) { Repo.delete(existing) }; onClose() }
                }, modifier = Modifier.fillMaxWidth()) { Text("Delete task", color = C.Amber) }
            } else {
                Text("Only the text is required. Everything else defaults to Today.",
                    fontSize = 13.sp, color = C.Muted, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = pickedDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        pickedDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun Box0(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box { content() }
}
