package com.glassos.launcher

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Settings {
    var iconSize by mutableFloatStateOf(60f)
    var glass by mutableFloatStateOf(0.18f)
    var showClock by mutableStateOf(true)
    var showWeather by mutableStateOf(true)
    var showCalendar by mutableStateOf(true)

    private fun prefs(context: Context) =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(context: Context) {
        val p = prefs(context)
        iconSize = p.getFloat("iconSize", 60f)
        glass = p.getFloat("glass", 0.18f)
        showClock = p.getBoolean("showClock", true)
        showWeather = p.getBoolean("showWeather", true)
        showCalendar = p.getBoolean("showCalendar", true)
    }

    fun save(context: Context) {
        prefs(context).edit()
            .putFloat("iconSize", iconSize)
            .putFloat("glass", glass)
            .putBoolean("showClock", showClock)
            .putBoolean("showWeather", showWeather)
            .putBoolean("showCalendar", showCalendar)
            .apply()
    }
}

@Composable
fun SettingsScreen(
    context: Context,
    wallpaper: Wallpaper?,
    onPickWallpaper: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    Box(Modifier.fillMaxSize().background(Color(0xFF101A38))
        .pointerInput(Unit) { detectTapGestures { } }) {
        wallpaper?.let {
            Image(it.blurred, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x88000000)))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("‹ Назад", color = Color.White, fontSize = 17.sp,
                modifier = Modifier.clickable { onClose() }.padding(vertical = 8.dp))
            Text("Настройки", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)

            Card {
                Text("Выбрать обои  ›", color = Color.White, fontSize = 17.sp,
                    modifier = Modifier.fillMaxWidth().clickable { onPickWallpaper() })
            }
            Card {
                Text("Доступ к уведомлениям (значки)  ›", color = Color.White, fontSize = 17.sp,
                    modifier = Modifier.fillMaxWidth().clickable {
                        context.startActivity(android.content.Intent(
                            "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                    })
            }
            Card {
                Text("Размер иконок", color = Color.White, fontSize = 17.sp)
                Slider(value = Settings.iconSize, onValueChange = { Settings.iconSize = it },
                    onValueChangeFinished = { Settings.save(context) }, valueRange = 48f..64f)
            }
            Card {
                Text("Яркость стекла", color = Color.White, fontSize = 17.sp)
                Slider(value = Settings.glass, onValueChange = { Settings.glass = it },
                    onValueChangeFinished = { Settings.save(context) }, valueRange = 0.05f..0.5f)
            }
            Card {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Виджеты", color = Color.White, fontSize = 17.sp,
                        modifier = Modifier.weight(1f))
                    Switch(checked = Settings.showClock, onCheckedChange = {
                        Settings.showClock = it
                        if (it) {
                            Settings.showWeather = true
                            Settings.showCalendar = true
                        }
                        Settings.save(context)
                    })
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.16f)).padding(16.dp),
        content = content
    )
}
