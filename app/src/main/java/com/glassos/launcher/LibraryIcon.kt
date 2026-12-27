package com.glassos.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput

@Composable
fun LibraryIcon(
    app: AppEntry,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val bitmap = remember(app.packageName) {
        drawableToBitmap(app.icon).asImageBitmap()
    }
    val click by rememberUpdatedState(onClick)
    Image(
        bitmap = bitmap,
        contentDescription = app.name,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size / 4))
            .pointerInput(app.packageName) { detectTapGestures { click() } }
    )
}
