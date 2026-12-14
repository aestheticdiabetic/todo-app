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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.Repo
import app.todo.adhd.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun MoreScreen(modifier: Modifier, onReminders: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(Repo.openAthleteUrl) }
    var showUrl by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(lastSyncText()) }

    LazyColumn(
        modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("More", color = C.Ink, fontSize = 30.sp, fontWeight = FontWeight.SemiBold) }

        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.Surface).clickable(onClick = onReminders)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Reminders", color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Text("Nudges, morning summary, plan tomorrow, my weekend", color = C.Muted, fontSize = 13.sp)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Muted)
            }
        }

        item { SectionLabel("Theme colour", Modifier.padding(top = 8.dp)) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Palettes.all.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { p ->
                            val selected = C.p.name == p.name
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.bg)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else C.Track, RoundedCornerShape(18.dp))
                                    .clickable {
                                        C.choose(p)
                                        scope.launch(Dispatchers.IO) { Widgets.updateAll(ctx) }
                                    }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(p.accent))
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(p.soft))
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(p.surface2))
                                }
                                Text(p.name, color = p.text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }

        item { SectionLabel("OpenAthlete", Modifier.padding(top = 8.dp)) }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.Surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Paste your OpenAthlete calendar link. Planned sessions for the next 7 days go on your list, " +
                    "tagged Run, Gym and so on. Missed sessions don't roll over.", color = C.Muted, fontSize = 13.sp)
                OutlinedTextField(
                    value = url, onValueChange = { url = it }, singleLine = true, label = { Text("Calendar link") },
                    visualTransformation = if (showUrl) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showUrl = !showUrl }) {
                            Icon(if (showUrl) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showUrl) "Hide link" else "Show link")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            Repo.openAthleteUrl = url
                            syncing = true
                            status = "Syncing…"
                            scope.launch {
                                status = withContext(Dispatchers.IO) {
                                    try {
                                        val r = Repo.syncOpenAthlete()
                                        if (r == null) "No link saved."
                                        else "Synced. ${r.added} added, ${r.updated} updated, ${r.removed} removed."
                                    } catch (e: Exception) {
                                        "Couldn't sync: ${e.message ?: "check the link and your connection"}"
                                    }
                                }
                                syncing = false
                            }
                        },
                        enabled = !syncing && url.isNotBlank(),
                        modifier = Modifier.height(48.dp), shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = C.Accent, contentColor = C.OnAccent),
                    ) { Text("Save and sync") }
                    if (Repo.openAthleteUrl.isNotBlank()) OutlinedButton(
                        onClick = { url = ""; Repo.openAthleteUrl = ""; status = "Link removed. Existing session tasks stay." },
                        modifier = Modifier.height(48.dp), shape = RoundedCornerShape(24.dp),
                    ) { Text("Remove", color = C.Ink) }
                }
                if (status.isNotEmpty()) Text(status, color = C.Muted, fontSize = 13.sp)
            }
        }
        item { Spacer(Modifier.width(1.dp)) }
    }
}

private fun lastSyncText(): String {
    val at = Repo.lastSyncAt
    if (Repo.openAthleteUrl.isBlank()) return ""
    if (at == 0L) return "Not synced yet."
    return "Last synced " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at)) +
        ". Syncs each time the app opens."
}
