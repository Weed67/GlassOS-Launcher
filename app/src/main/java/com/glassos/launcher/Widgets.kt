package com.glassos.launcher

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Weather(val now: Int, val min: Int, val max: Int, val sky: String)

private var cached: Weather? = null

private fun loadWeather(): Weather? = try {
    val url = URL("https://api.open-meteo.com/v1/forecast?latitude=54.78&longitude=32.04" +
        "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
        "&timezone=Europe%2FMoscow&forecast_days=1")
    val c = url.openConnection() as HttpURLConnection
    c.connectTimeout = 8000
    c.readTimeout = 8000
    val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
    val current = json.getJSONObject("current")
    val daily = json.getJSONObject("daily")
    val sky = when (current.getInt("weather_code")) {
        0 -> "Ясно"
        1, 2 -> "Малооблачно"
        3 -> "Облачно"
        45, 48 -> "Туман"
        in 51..67, in 80..82 -> "Дождь"
        in 71..77, 85, 86 -> "Снег"
        else -> "Гроза"
    }
    Weather(
        current.getDouble("temperature_2m").roundToInt(),
        daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
        daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
        sky
    )
} catch (_: Exception) {
    null
}

@Composable
fun TopWidgets(now: Date, modifier: Modifier = Modifier, editing: Boolean = false) {
    val context = LocalContext.current
    var weather by remember { mutableStateOf(cached) }
    LaunchedEffect(Unit) {
        while (true) {
            val fresh = withContext(Dispatchers.IO) { loadWeather() }
            if (fresh != null) {
                cached = fresh
                weather = fresh
            }
            delay(if (fresh == null) 60_000L else 1_800_000L)
        }
    }
    val ru = Locale("ru")

    Row(
        modifier.fillMaxWidth().padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (Settings.showWeather) Square("Погода", Color(0xCC5B6270), editing,
            { Settings.showWeather = false; Settings.save(context) }) {
            VerticalPager(rememberPagerState { 2 }, Modifier.fillMaxSize()) { page ->
                Column(Modifier.fillMaxSize()) {
                    if (page == 0) {
            Text("Смоленск", color = Color.White, fontSize = 15.sp)
            Text(weather?.let { "${it.now}°" } ?: "--", color = Color.White, fontSize = 40.sp)
            Spacer(Modifier.weight(1f))
            weather?.let {
                Text(it.sky, color = Color.White, fontSize = 13.sp)
                Text("↓ ${it.min}°  ↑ ${it.max}°", color = Color.White, fontSize = 13.sp)
            }
                    } else {
                        BatteryRing(now)
                    }
                }
            }
        }
        if (Settings.showCalendar) Square("Календарь", Color(0xF2ECECEC), editing,
            { Settings.showCalendar = false; Settings.save(context) }) {
            Text(SimpleDateFormat("EEEE", ru).format(now).uppercase(ru),
                color = Color(0xFFE5383B), fontSize = 12.sp, maxLines = 1)
            Text(SimpleDateFormat("d", ru).format(now), color = Color.Black, fontSize = 40.sp)
            Spacer(Modifier.weight(1f))
            TodayEvent(now)
        }
        if (Settings.showWeather != Settings.showCalendar) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun RowScope.Square(
    label: String,
    color: Color,
    editing: Boolean,
    onRemove: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val angle by rememberInfiniteTransition(label = "widget-wiggle").animateFloat(
        initialValue = -0.6f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(180), RepeatMode.Reverse),
        label = "widget-angle"
    )
    Column(
        Modifier.weight(1f).fillMaxHeight().graphicsLayer { rotationZ = if (editing) angle else 0f },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            Column(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp))
                    .background(color).padding(14.dp),
                content = content
            )
            if (editing) {
                Box(
                    Modifier.offset(x = (-6).dp, y = (-6).dp).size(26.dp)
                        .background(Color(0xF0E8E8ED), CircleShape)
                        .clickable { onRemove() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(width = 12.dp, height = 2.dp).background(Color.Black))
                }
            }
        }
        Text(label, color = Color.White, fontSize = 11.sp,
            modifier = Modifier.padding(vertical = 4.dp))
    }
}

@Composable
private fun BatteryRing(now: Date) {
    val context = LocalContext.current
    val level = remember(now.time / 10_000) {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(104.dp)) {
            val width = 10.dp.toPx()
            val corner = Offset(width / 2, width / 2)
            val arc = Size(size.width - width, size.height - width)
            drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, corner, arc,
                style = Stroke(width))
            drawArc(if (level <= 20) Color(0xFFFF3B30) else Color(0xFF34C759),
                -90f, 3.6f * level, false, corner, arc,
                style = Stroke(width, cap = StrokeCap.Round))
        }
        Text("$level%", color = Color.White, fontSize = 24.sp)
    }
}
