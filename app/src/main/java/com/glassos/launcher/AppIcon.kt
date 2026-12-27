package com.glassos.launcher

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun AppIcon(
    app: AppEntry,
    compact: Boolean = false,
    editing: Boolean = false,
    selected: Boolean = false,
    dragging: Boolean = false,
    onLongPress: () -> Unit = {},
    onPositioned: (Rect) -> Unit = {},
    onDragStart: (Offset) -> Unit = {},
    onDrag: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val remove by rememberUpdatedState(onRemove)
    val bitmap = remember(app.packageName) {
        drawableToBitmap(app.icon).asImageBitmap()
    }

    val wiggleTransition = rememberInfiniteTransition(label = "icon-wiggle")
    val wiggle by wiggleTransition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(180),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wiggle"
    )

    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = 420f
        ),
        label = "icon-scale"
    )

    var pressed by remember { mutableStateOf(false) }
    var myBounds by remember { mutableStateOf<Rect?>(null) }

    Column(
        modifier = Modifier
            .width(if (compact) 68.dp else 76.dp)
            .onGloballyPositioned { coordinates ->
                myBounds = coordinates.boundsInRoot()
                if (!compact) onPositioned(coordinates.boundsInRoot())
            }
            .pointerInput(app.packageName) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    tapBounds = myBounds
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
            .pointerInput(app.packageName, compact) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)

                    if (compact) {
                        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            waitForUpOrCancellation() != null
                        }
                        if (released == null) onLongPress()
                        else if (released) onClick()
                    } else {
                        val longPress = awaitLongPressOrCancellation(down.id)

                        if (longPress == null) {
                            // свайп не должен открывать приложение
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up != null && !up.pressed && !up.isConsumed &&
                                (up.position - down.position).getDistance() < viewConfiguration.touchSlop * 2
                            ) onClick()
                        } else {
                            onLongPress()
                            onDragStart(longPress.position)

                            drag(longPress.id) { change ->
                                val delta = change.positionChange()
                                change.consume()
                                onDrag(delta)
                            }

                            onDragEnd()
                        }
                    }
                }
            }
            .graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
                rotationZ = if (editing && !selected) wiggle else 0f
                translationY = if (selected) -7.dp.toPx() else 0f
                shadowElevation = if (selected) 18.dp.toPx() else 0f
                alpha = if (dragging) 0f else 1f
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Image(
                bitmap = bitmap,
                contentDescription = app.name,
                modifier = Modifier.size(Settings.iconSize.dp).clip(RoundedCornerShape(percent = 18)),
                colorFilter = if (pressed) androidx.compose.ui.graphics.ColorFilter.tint(
                    Color.Black.copy(alpha = 0.3f),
                    androidx.compose.ui.graphics.BlendMode.SrcAtop
                ) else null
            )

            if (!editing) NotifBadge(app.packageName, Modifier.align(Alignment.TopEnd))

            // значок «−» в режиме редактирования
            if (editing && onRemove != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-7).dp, y = (-7).dp)
                        .size(24.dp)
                        .background(Color(0xF0E8E8ED), CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures { remove?.invoke() }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(width = 11.dp, height = 2.dp).background(Color.Black))
                }
            }
        }

        if (!compact) {
            Spacer(Modifier.height(6.dp))

            Text(
                app.name,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.6f),
                        offset = Offset(0f, 2f),
                        blurRadius = 6f
                    )
                )
            )
        }
    }
}
