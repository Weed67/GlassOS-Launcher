package com.glassos.launcher

import androidx.compose.foundation.background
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
fun TopWidgets(now: Date, modifier: Modifier = Modifier) {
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
        Square("Погода", Color(0xCC5B6270)) {
            Text("Смоленск", color = Color.White, fontSize = 15.sp)
            Text(weather?.let { "${it.now}°" } ?: "--", color = Color.White, fontSize = 40.sp)
            Spacer(Modifier.weight(1f))
            weather?.let {
                Text(it.sky, color = Color.White, fontSize = 13.sp)
                Text("↓ ${it.min}°  ↑ ${it.max}°", color = Color.White, fontSize = 13.sp)
            }
        }
        Square("Календарь", Color(0xF2ECECEC)) {
            Text(SimpleDateFormat("EEEE", ru).format(now).uppercase(ru),
                color = Color(0xFFE5383B), fontSize = 12.sp, maxLines = 1)
            Text(SimpleDateFormat("d", ru).format(now), color = Color.Black, fontSize = 40.sp)
            Spacer(Modifier.weight(1f))
            Text(SimpleDateFormat("LLLL yyyy", ru).format(now), color = Color.Gray, fontSize = 14.sp)
        }
    }
}

@Composable
private fun RowScope.Square(label: String, color: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp))
                .background(color).padding(14.dp),
            content = content
        )
        Text(label, color = Color.White, fontSize = 11.sp,
            modifier = Modifier.padding(vertical = 4.dp))
    }
}
