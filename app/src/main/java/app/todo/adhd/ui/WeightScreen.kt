package app.todo.adhd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.todo.adhd.data.Repo
import app.todo.adhd.data.WeightStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val RANGES = listOf("4 weeks" to 28L, "3 months" to 91L, "Year" to 365L)

@Composable
fun WeightScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val today = rememberToday()
    val weights by remember { Repo.db.weights().allFlow() }.collectAsState(initial = emptyList())
    var range by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }

    val avg = WeightStats.current(weights, today)
    val change = WeightStats.change(weights, today)
    val days = RANGES[range].second
    val from = today - days + 1
    val series = WeightStats.series(weights, from, today)
    val fmt = DateTimeFormatter.ofPattern("d MMM")

    LazyColumn(Modifier.fillMaxSize().background(C.Bg), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            BackHeader("Body weight", onBack = onBack) {
                IconButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add a weight", tint = C.Ink) }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                if (avg == null) {
                    Text("No weigh-ins yet", color = C.Ink, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tick off a weigh-in task, or tap + to add a weight.", color = C.Muted, fontSize = 14.sp,
                        modifier = Modifier.padding(top = 6.dp))
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(fmtKg(avg.kg.round1()), color = C.Ink, fontSize = 56.sp, fontWeight = FontWeight.SemiBold, lineHeight = 56.sp)
                        Text(" kg", color = C.Muted, fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    val note = if (avg.endDay == today)
                        "Average of ${avg.count} weigh-in${if (avg.count == 1) "" else "s"} in the last 7 days"
                    else "No weigh-ins in the last 7 days. Last known average, to ${LocalDate.ofEpochDay(avg.endDay).format(fmt)}"
                    Text(note, color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    change?.let {
                        val c = it.round1()
                        Text(
                            when {
                                c < 0 -> "Down ${fmtKg(-c)} kg on the 7 days before"
                                c > 0 -> "Up ${fmtKg(c)} kg on the 7 days before"
                                else -> "Same as the 7 days before"
                            }, color = C.Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.Surface)
                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 12.dp)) {
                if (series.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                        Text("No weigh-ins in this period", color = C.Muted, fontSize = 14.sp)
                    }
                } else {
                    TrendChart(
                        xs = series.map { (it.day - from).toFloat() / (days - 1).coerceAtLeast(1) },
                        dots = series.map { it.kg }, line = series.map { it.avg },
                        modifier = Modifier, height = 160.dp,
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
                    Text(LocalDate.ofEpochDay(from).format(fmt), color = C.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text(LocalDate.ofEpochDay(today).format(fmt), color = C.Muted, fontSize = 11.sp)
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Accent, selectedLabelColor = C.OnAccent,
                    containerColor = C.Surface2, labelColor = C.Ink)
                RANGES.forEachIndexed { i, r ->
                    FilterChip(selected = range == i, onClick = { range = i }, label = { Text(r.first) }, colors = colors,
                        border = null, shape = RoundedCornerShape(17.dp))
                }
            }
        }
        item { SectionLabel("Entries", Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)) }
        items(weights.sortedWith(compareByDescending<app.todo.adhd.data.WeightEntry> { it.epochDay }.thenByDescending { it.id }),
            key = { it.id }) { w ->
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(LocalDate.ofEpochDay(w.epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM")), color = C.Muted,
                        fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text("${fmtKg(w.kg)} kg", color = C.Ink, fontSize = 15.sp)
                    IconButton(onClick = { scope.launch(Dispatchers.IO) { Repo.deleteWeight(w) } }) {
                        Icon(Icons.Filled.Close, contentDescription = "Delete entry", tint = C.Muted, modifier = Modifier.size(18.dp))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Track))
            }
        }
    }

    if (adding) WeighInDialog(
        onSave = { kg -> adding = false; scope.launch(Dispatchers.IO) { Repo.addWeight(kg) } },
        onSkip = null, onCancel = { adding = false },
    )
}
