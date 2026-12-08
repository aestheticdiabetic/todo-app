package app.todo.adhd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SomedayScreen(modifier: Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by remember { Repo.db.tasks().somedayFlow() }.collectAsState(initial = emptyList())
    val grouped = items.groupBy { it.somedayGroup ?: "Other" }

    Box(modifier.fillMaxSize().background(C.Bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.padding(start = 8.dp, top = 28.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("No dates, no pressure", color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Someday", color = C.Ink, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (items.isEmpty()) {
                item {
                    Text("Longer-term goals and projects live here. Move one to Today when you’re ready.",
                        color = C.Muted, fontSize = 16.sp, modifier = Modifier.padding(8.dp))
                }
            }
            grouped.forEach { (group, tasks) ->
                item(key = "g-$group") {
                    Text(group.uppercase(), color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp, modifier = Modifier.padding(start = 8.dp, top = 12.dp))
                }
                items(tasks, key = { it.id }) { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp))
                            .background(C.Surface)
                            .clickable { ctx.startActivity(QuickAddActivity.intent(ctx, taskId = t.id)) }
                            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.title, color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { scope.launch(Dispatchers.IO) { Repo.moveToToday(t) } },
                            shape = RoundedCornerShape(12.dp)) {
                            Text("→ Today", color = C.AccentText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { ctx.startActivity(QuickAddActivity.intent(ctx, whenChoice = "someday")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = C.Accent, contentColor = Color.White, shape = RoundedCornerShape(18.dp),
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Add idea", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
        )
    }
}
