package app.todo.adhd.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.todo.adhd.data.Repo
import app.todo.adhd.data.Task
import app.todo.adhd.data.TaskKind
import app.todo.adhd.ui.MainActivity
import app.todo.adhd.ui.Palettes
import app.todo.adhd.ui.QuickAddActivity
import app.todo.adhd.ui.SessionTint

private val pal get() = Palettes.saved()
private val Surface get() = ColorProvider(pal.surface)
private val Inner get() = ColorProvider(pal.bg)
private val Accent get() = ColorProvider(pal.accent)
private val OnAccent get() = ColorProvider(pal.onAccent)
private val Ink get() = ColorProvider(pal.text)
private val Muted get() = ColorProvider(pal.muted)
private val Amber = ColorProvider(Color(0xFFFFB870))
private val AccentSoft get() = ColorProvider(pal.accent)

/** Dot colour for a task in a widget: amber if carried over, the session hue for Run/Gym etc., else the accent. */
private fun dotFor(t: Task, today: Long): ColorProvider = when {
    (t.dueEpochDay ?: today) < today -> Amber
    t.kind == TaskKind.SESSION -> SessionTint.hue(t.tag)?.let { ColorProvider(it) } ?: AccentSoft
    else -> AccentSoft
}

object Widgets {
    suspend fun updateAll(ctx: Context) {
        try {
            SmallWidget().updateAll(ctx)
            LargeWidget().updateAll(ctx)
        } catch (_: Exception) { }
    }
}

@Composable
private fun AddButton(size: Int) {
    Box(
        modifier = GlanceModifier.size(size.dp).background(Accent).cornerRadius(14.dp)
            .clickable(actionStartActivity<QuickAddActivity>()),
        contentAlignment = Alignment.Center,
    ) {
        Text("+", style = TextStyle(color = OnAccent, fontSize = 26.sp, fontWeight = FontWeight.Bold))
    }
}

class SmallWidget : GlanceAppWidget() {
    // Exact sizing so the widget can show as many task lines as actually fit (2–3 on a 2×2).
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Repo.init(context)
        val today = Repo.today()
        val flow = Repo.db.tasks().todayFlow(today)
        provideContent {
            val tasks by flow.collectAsState(initial = emptyList())
            val open = tasks.filter { !it.done }
            // Height left after padding (24) and the + row (36 + 6 gap), at ~24dp per task line.
            val fits = ((LocalSize.current.height.value - 66f) / 24f).toInt().coerceIn(1, 3)
            val shown = open.take(fits)
            Column(
                modifier = GlanceModifier.fillMaxSize().background(Surface).cornerRadius(24.dp).padding(12.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    if (open.isEmpty()) {
                        Text(if (tasks.isEmpty()) "Nothing yet" else "All done",
                            style = TextStyle(color = Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            modifier = GlanceModifier.padding(start = 2.dp, top = 2.dp))
                    }
                    shown.forEach { t ->
                        Row(
                            modifier = GlanceModifier.fillMaxWidth().height(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = GlanceModifier.size(6.dp).background(dotFor(t, today)).cornerRadius(3.dp)) {}
                            Spacer(GlanceModifier.width(8.dp))
                            Text(t.title, maxLines = 1,
                                style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                        }
                    }
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (open.size > shown.size) "+${open.size - shown.size} more" else "",
                        style = TextStyle(color = Muted, fontSize = 12.sp),
                        modifier = GlanceModifier.defaultWeight().padding(start = 2.dp))
                    AddButton(36)
                }
            }
        }
    }
}

class LargeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Repo.init(context)
        val today = Repo.today()
        val flow = Repo.db.tasks().todayFlow(today)
        provideContent {
            val tasks by flow.collectAsState(initial = emptyList())
            val remaining = tasks.filter { !it.done }
            Column(
                modifier = GlanceModifier.fillMaxSize().background(Surface).cornerRadius(24.dp).padding(16.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text("Today", style = TextStyle(color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                        Text(if (remaining.isEmpty()) "All done" else "${remaining.size} left",
                            style = TextStyle(color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                    }
                    AddButton(48)
                }
                Spacer(GlanceModifier.height(10.dp))
                remaining.take(3).forEach { t -> TaskRow(t, today) }
                if (remaining.size > 3) {
                    Text("+${remaining.size - 3} more · tap to open",
                        style = TextStyle(color = Muted, fontSize = 13.sp),
                        modifier = GlanceModifier.padding(start = 4.dp, top = 2.dp))
                }
            }
        }
    }

    @Composable
    private fun TaskRow(t: Task, today: Long) {
        Column {
            Row(
                modifier = GlanceModifier.fillMaxWidth().background(Inner).cornerRadius(12.dp)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = GlanceModifier.size(8.dp).background(dotFor(t, today)).cornerRadius(4.dp)) {}
                Spacer(GlanceModifier.width(10.dp))
                Text(t.title, maxLines = 1, style = TextStyle(color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium))
            }
            Spacer(GlanceModifier.height(6.dp))
        }
    }
}

class SmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallWidget()
}

class LargeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargeWidget()
}
