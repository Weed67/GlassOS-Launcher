package com.glassos.launcher

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Instances
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun nextEvent(context: Context): String = try {
    val now = System.currentTimeMillis()
    val offset = TimeZone.getDefault().getOffset(now)
    val today = ((now + offset) / 86_400_000L + 2440588L).toInt()
    val uri = Instances.CONTENT_URI.buildUpon().also {
        ContentUris.appendId(it, now)
        ContentUris.appendId(it, now + 86_400_000L)
    }.build()
    var result = "Сегодня событий нет"
    context.contentResolver.query(
        uri,
        arrayOf(Instances.TITLE, Instances.BEGIN, Instances.ALL_DAY),
        "${Instances.START_DAY} <= $today AND ${Instances.END_DAY} >= $today",
        null,
        "${Instances.BEGIN} ASC"
    )?.use {
        if (it.moveToFirst()) {
            val title = it.getString(0) ?: "Без названия"
            result = if (it.getInt(2) == 1) title
            else SimpleDateFormat("HH:mm", Locale("ru")).format(Date(it.getLong(1))) + " " + title
        }
    }
    result
} catch (_: Exception) {
    "Не удалось прочитать"
}

@Composable
fun TodayEvent(now: Date) {
    val context = LocalContext.current
    var allowed by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
    }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(allowed, now.time / 60_000) {
        if (allowed) text = withContext(Dispatchers.IO) { nextEvent(context) }
    }
    Text(
        if (allowed) text else "Нажми, чтобы видеть события",
        color = Color.Gray,
        fontSize = 14.sp,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = if (allowed) Modifier
        else Modifier.clickable { ask.launch(Manifest.permission.READ_CALENDAR) }
    )
}
