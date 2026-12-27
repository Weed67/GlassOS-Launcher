package com.glassos.launcher

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EditMenu(
    context: Context,
    wallpaper: Wallpaper?,
    screen: IntSize,
    onClose: () -> Unit,
    onSettings: () -> Unit,
    onWallpaper: () -> Unit,
    onPages: () -> Unit
) {
    BackHandler { onClose() }
    var widgets by remember { mutableStateOf(false) }

    fun add(weather: Boolean) {
        if (!Settings.showClock) {
            Settings.showWeather = false
            Settings.showCalendar = false
            Settings.showClock = true
        }
        if (weather) Settings.showWeather = true else Settings.showCalendar = true
        Settings.save(context)
        onClose()
    }

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } }) {
        val shape = RoundedCornerShape(32.dp)
        Column(
            Modifier.statusBarsPadding().padding(start = 28.dp, top = 48.dp).width(260.dp)
                .glass(wallpaper, screen, shape)
                .background(Color(0x77303844))
                .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(vertical = 10.dp)
        ) {
            if (!widgets) {
                Item(Icons.Filled.Widgets, "Добавить виджет") { widgets = true }
                Item(Icons.Filled.Brush, "Настроить", onSettings)
                Item(Icons.Filled.LocalFlorist, "Изменить обои", onWallpaper)
                Item(Icons.Filled.ViewCarousel, "Изменить страницы", onPages)
            } else {
                Item(Icons.Filled.ArrowBack, "Назад") { widgets = false }
                Item(Icons.Filled.Cloud, "Погода и батарея") { add(true) }
                Item(Icons.Filled.DateRange, "Календарь") { add(false) }
            }
        }
    }
}

@Composable
private fun Item(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 17.sp)
    }
}

@Composable
fun PagesScreen(
    pages: List<List<DesktopItem>>,
    apps: Map<String, AppEntry>,
    wallpaper: Wallpaper?,
    onChange: (List<List<DesktopItem>>) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    fun swap(a: Int, b: Int) {
        val list = pages.toMutableList()
        list[a] = pages[b]
        list[b] = pages[a]
        onChange(list)
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF101A38))
        .pointerInput(Unit) { detectTapGestures { } }) {
        wallpaper?.let {
            Image(it.blurred, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x88000000)))
        }
        Text("Готово", color = Color.White, fontSize = 17.sp,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding()
                .clickable { onClose() }.padding(20.dp))

        Row(
            Modifier.align(Alignment.Center).horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            pages.forEachIndexed { index, page ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.size(width = 150.dp, height = 260.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        page.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { item -> Mini(item, apps) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Arrow("‹", index > 0) { swap(index, index - 1) }
                        Arrow("›", index < pages.lastIndex) { swap(index, index + 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Mini(item: DesktopItem, apps: Map<String, AppEntry>) {
    val app = if (item is DesktopItem.App) apps[item.packageName] else null
    val box = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
    if (app != null) {
        val bitmap = remember(app.packageName) { drawableToBitmap(app.icon).asImageBitmap() }
        Image(bitmap, null, box)
    } else {
        Box(box.background(
            if (item is DesktopItem.Folder) Color.White.copy(alpha = 0.4f) else Color.Transparent))
    }
}

@Composable
private fun Arrow(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Text(symbol, fontSize = 34.sp,
        color = Color.White.copy(alpha = if (enabled) 1f else 0.25f),
        modifier = Modifier.clickable(enabled = enabled) { onClick() }.padding(8.dp))
}
