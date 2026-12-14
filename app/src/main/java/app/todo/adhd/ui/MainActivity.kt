package app.todo.adhd.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.todo.adhd.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        C.load()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            TodoTheme {
                var tab by rememberSaveable { mutableStateOf(0) }
                // Screens opened on top of a tab, e.g. "group:LEGS|exercise:12". Back pops the last one.
                var stackText by rememberSaveable { mutableStateOf("") }
                val stack = stackText.split('|').filter { it.isNotEmpty() }
                fun push(route: String) { stackText = (stack + route).joinToString("|") }
                fun pop() { stackText = stack.dropLast(1).joinToString("|") }

                BackHandler(enabled = stack.isNotEmpty()) { pop() }

                Scaffold(
                    containerColor = C.Bg,
                    bottomBar = {
                        if (stack.isEmpty()) {
                            NavigationBar(containerColor = C.Surface) {
                                val colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = C.Accent, selectedTextColor = C.Accent,
                                    indicatorColor = C.Soft, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted)
                                listOf(
                                    Triple("Today", Icons.Filled.CheckBox, 0),
                                    Triple("Someday", Icons.Filled.Star, 1),
                                    Triple("Fitness", Icons.Filled.FitnessCenter, 2),
                                    Triple("More", Icons.Filled.MoreHoriz, 3),
                                ).forEach { (label, icon, i) ->
                                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, colors = colors,
                                        icon = { Icon(icon, null) }, label = { Text(label) })
                                }
                            }
                        }
                    },
                ) { pad ->
                    val m = Modifier.padding(pad)
                    val top = stack.lastOrNull()
                    val arg = top?.substringAfter(':', "")
                    when {
                        top == null -> when (tab) {
                            0 -> TodayScreen(m) { push("log:$it") }
                            1 -> SomedayScreen(m)
                            2 -> FitnessScreen(m, onWeight = { push("weight") }, onGroup = { push("group:$it") },
                                onExercise = { push("exercise:$it") })
                            else -> MoreScreen(m) { push("reminders") }
                        }
                        top.startsWith("log:") -> Column(m.fillMaxSize()) { LogSessionScreen(arg!!.toLong(), ::pop) }
                        top == "weight" -> Column(m.fillMaxSize()) { WeightScreen(::pop) }
                        top.startsWith("group:") -> Column(m.fillMaxSize()) {
                            GroupScreen(arg!!, ::pop) { push("exercise:$it") }
                        }
                        top.startsWith("exercise:") -> Column(m.fillMaxSize()) { ExerciseScreen(arg!!.toLong(), ::pop) }
                        top == "reminders" -> Column(m.fillMaxSize()) {
                            BackHeader("Back", onBack = ::pop)
                            RemindersScreen(Modifier) { push("schedule:$it") }
                        }
                        top.startsWith("schedule:") -> EditScheduleScreen(arg!!.toLong(), m) { pop() }
                        else -> { stackText = "" }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Pick up OpenAthlete changes when the app is opened, at most every 30 minutes.
        if (Repo.openAthleteUrl.isNotBlank() && System.currentTimeMillis() - Repo.lastSyncAt > 30 * 60_000L) {
            lifecycleScope.launch(Dispatchers.IO) { try { Repo.syncOpenAthlete() } catch (_: Exception) { } }
        }
    }
}
