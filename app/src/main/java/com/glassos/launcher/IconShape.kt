package com.glassos.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private const val SIZE = 192

// «суперэллипс»: плавное скругление, как у иконок iOS
private fun squircle(inset: Float): Path {
    val path = Path()
    val half = SIZE / 2f
    val r = half - inset
    for (i in 0..360) {
        val t = i * PI / 180
        val c = cos(t).toFloat()
        val s = sin(t).toFloat()
        val x = half + r * sign(c) * abs(c).pow(0.4f)
        val y = half + r * sign(s) * abs(s).pow(0.4f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

fun iosShape(source: Bitmap): Bitmap {
    val result = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    canvas.drawPath(squircle(0f), paint.apply { color = android.graphics.Color.WHITE })
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    canvas.drawBitmap(source, Rect(0, 0, source.width, source.height),
        RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), paint)

    // лёгкий стеклянный блик по краю
    val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        shader = LinearGradient(0f, 0f, SIZE.toFloat(), SIZE.toFloat(),
            intArrayOf(0xB3FFFFFF.toInt(), 0x14FFFFFF, 0x66FFFFFF), null, Shader.TileMode.CLAMP)
    }
    canvas.drawPath(squircle(1.5f), rim)
    return result
}
