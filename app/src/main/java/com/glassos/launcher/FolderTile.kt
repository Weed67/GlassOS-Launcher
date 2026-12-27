package com.glassos.launcher

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FolderTile(
    folder: DesktopItem.Folder,
    icons: List<AppEntry>,
    dragging: Boolean = false,
    wiggling: Boolean = false,
    onClick: () -> Unit = {},
    onDragStart: (Offset) -> Unit = {},
    onDrag: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {}
) {
    val click by rememberUpdatedState(onClick)
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    val angle by rememberInfiniteTransition(label = "folder-wiggle").animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(180), RepeatMode.Reverse),
        label = "folder-angle"
    )

    Column(
        modifier = Modifier
            .width(76.dp)
            .graphicsLayer {
                alpha = if (dragging) 0f else 1f
                rotationZ = if (wiggling) angle else 0f
            }
            .onGloballyPositioned { topLeft = it.boundsInRoot().topLeft }
            .pointerInput(folder.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)

                    if (longPress == null) {
                        // свайп не должен открывать папку
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && !up.pressed && !up.isConsumed &&
                            (up.position - down.position).getDistance() < viewConfiguration.touchSlop * 2
                        ) click()
                    } else {
                        start(topLeft + longPress.position)
                        drag(longPress.id) { change ->
                            val delta = change.positionChange()
                            change.consume()
                            move(delta)
                        }
                        end()
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
        Column(
            modifier = Modifier
                .size(Settings.iconSize.dp)
                .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(percent = 18))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            icons.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEach { app ->
                        val mini = remember(app.packageName) {
                            drawableToBitmap(app.icon).asImageBitmap()
                        }
                        Image(mini, app.name, Modifier.size(((Settings.iconSize - 16) / 3).dp).clip(RoundedCornerShape(4.dp)))
                    }
                }
            }
        }

        if (!wiggling) NotifBadge(folder.apps, Modifier.align(Alignment.TopEnd))
        }

        Spacer(Modifier.height(6.dp))

        Text(
            folder.name,
            color = Color.White,
            fontSize = 11.sp,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
