package com.glassos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.io.File
import kotlin.math.roundToInt

data class Wallpaper(val sharp: ImageBitmap, val blurred: ImageBitmap)

fun saveWallpaper(context: Context, uri: Uri) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            File(context.filesDir, "wallpaper").outputStream().use { input.copyTo(it) }
        }
    } catch (_: Exception) {
    }
}

fun loadWallpaper(context: Context): Wallpaper? {
    val file = File(context.filesDir, "wallpaper")
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outHeight / sample > 3200) sample *= 2
    val sharp = BitmapFactory.decodeFile(
        file.path,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null
    val small = Bitmap.createScaledBitmap(
        sharp, maxOf(1, sharp.width / 8), maxOf(1, sharp.height / 8), true
    )
    return Wallpaper(sharp.asImageBitmap(), blur(small, 7).asImageBitmap())
}

// Простое размытие в три прохода по маленькой копии
private fun blur(source: Bitmap, radius: Int): Bitmap {
    val w = source.width
    val h = source.height
    var src = IntArray(w * h)
    source.getPixels(src, 0, w, 0, 0, w, h)
    var dst = IntArray(w * h)
    repeat(6) { pass ->
        val horizontal = pass % 2 == 0
        for (y in 0 until h) for (x in 0 until w) {
            var r = 0
            var g = 0
            var b = 0
            for (d in -radius..radius) {
                val p = if (horizontal) src[y * w + (x + d).coerceIn(0, w - 1)]
                else src[(y + d).coerceIn(0, h - 1) * w + x]
                r += (p shr 16) and 255
                g += (p shr 8) and 255
                b += p and 255
            }
            val n = radius * 2 + 1
            dst[y * w + x] = (255 shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
        }
        val t = src
        src = dst
        dst = t
    }
    return Bitmap.createBitmap(src, w, h, Bitmap.Config.ARGB_8888)
}

// Кусок размытых обоев ровно под этим элементом
fun Modifier.glass(wallpaper: Wallpaper?, screen: IntSize, shape: Shape): Modifier = composed {
    var position by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { position = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val image = wallpaper?.blurred
            if (image != null && screen.width > 0) {
                val scale = maxOf(
                    screen.width / image.width.toFloat(),
                    screen.height / image.height.toFloat()
                )
                val width = (image.width * scale).roundToInt()
                val height = (image.height * scale).roundToInt()
                drawImage(
                    image,
                    dstOffset = IntOffset(
                        ((screen.width - width) / 2 - position.x).roundToInt(),
                        ((screen.height - height) / 2 - position.y).roundToInt()
                    ),
                    dstSize = IntSize(width, height)
                )
            }
            drawRect(Color.White.copy(alpha = Settings.glass))
        }
}
