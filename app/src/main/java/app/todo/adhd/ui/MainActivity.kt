package app.todo.adhd.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import app.todo.adhd.data.Repo

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            TodoTheme {
                var tab by rememberSaveable { mutableStateOf(0) }
                var editingSchedule by rememberSaveable { mutableLongStateOf(-1L) }

                BackHandler(enabled = editingSchedule != -1L) { editingSchedule = -1L }

                Scaffold(
                    containerColor = C.Bg,
                    bottomBar = {
                        if (editingSchedule == -1L) {
                            NavigationBar(containerColor = C.Surface) {
                                val colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = C.AccentText, selectedTextColor = C.AccentText,
                                    indicatorColor = C.Chip, unselectedIconColor = C.Muted, unselectedTextColor = C.Muted)
                                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, colors = colors,
                                    icon = { Icon(Icons.Filled.CheckBox, null) }, label = { Text("Today") })
                                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, colors = colors,
                                    icon = { Icon(Icons.Filled.Star, null) }, label = { Text("Someday") })
                                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, colors = colors,
                                    icon = { Icon(Icons.Filled.Notifications, null) }, label = { Text("Reminders") })
                            }
                        }
                    },
                ) { pad ->
                    val m = Modifier.padding(pad)
                    when {
                        editingSchedule != -1L -> EditScheduleScreen(editingSchedule, m) { editingSchedule = -1L }
                        tab == 0 -> TodayScreen(m)
                        tab == 1 -> SomedayScreen(m)
                        else -> RemindersScreen(m) { editingSchedule = it }
                    }
                }
            }
        }
    }
}
