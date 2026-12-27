package com.glassos.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppMenu(
    context: Context,
    packageName: String,
    icon: Rect?,
    wallpaper: Wallpaper?,
    screen: IntSize,
    onRemove: () -> Unit,
    onEdit: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    fun open(action: String) {
        try {
            context.startActivity(Intent(action, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
        onClose()
    }

    Box(Modifier.fillMaxSize().background(Color(0x55000000))
        .pointerInput(Unit) { detectTapGestures { onClose() } }) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val menu = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val gap = 12.dp.roundToPx()
                    val side = 16.dp.roundToPx()
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    val x = ((icon?.left?.toInt() ?: side))
                        .coerceIn(side, maxOf(side, w - menu.width - side))
                    val y = when {
                        icon == null -> (h - menu.height) / 2
                        icon.center.y > h / 2 -> icon.top.toInt() - menu.height - gap
                        else -> icon.bottom.toInt() + gap * 2
                    }
                    layout(w, h) { menu.place(x, y) }
                }
                .width(250.dp)
                .glass(wallpaper, screen, shape)
                .background(Color(0x88303844))
                .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(vertical = 8.dp)
        ) {
            Line(Icons.Filled.Info, "О приложении") {
                open(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            }
            Line(Icons.Filled.Apps, "Изменить экран") {
                onEdit()
                onClose()
            }
            Line(Icons.Filled.RemoveCircleOutline, "Убрать с экрана") {
                onRemove()
                onClose()
            }
            Line(Icons.Filled.Delete, "Удалить приложение", Color(0xFFFF6B61)) {
                open(Intent.ACTION_DELETE)
            }
        }
    }
}

@Composable
private fun Line(icon: ImageVector, label: String, color: Color = Color.White, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = color, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
    }
}
