package com.glassos.launcher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS
import android.provider.Settings.ACTION_BLUETOOTH_SETTINGS
import android.provider.Settings.ACTION_DATA_ROAMING_SETTINGS
import android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS
import android.provider.Settings.ACTION_WIFI_SETTINGS
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Glassy = Color.White.copy(alpha = 0.18f)
private val Edge = Color.White.copy(alpha = 0.3f)
private val Blue = Color(0xFF1289F5)

@Composable
fun ControlCenter(context: Context, wallpaper: Wallpaper?, onClose: () -> Unit) {
    BackHandler { onClose() }

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val panelProgress by animateFloatAsState(
        if (shown) 1f else 0f,
        spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "control-open"
    )

    val resolver = context.contentResolver
    val camera = remember { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val battery = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    }
    var torch by remember { mutableStateOf(false) }
    val torchId = remember {
        try {
            camera.cameraIdList.firstOrNull {
                camera.getCameraCharacteristics(it)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) { null }
    }
    DisposableEffect(Unit) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchId) torch = enabled
            }
        }
        camera.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { camera.unregisterTorchCallback(callback) }
    }

    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat() }
    var volume by remember {
        mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume)
    }
    var brightness by remember {
        mutableFloatStateOf(android.provider.Settings.System.getInt(resolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS, 128) / 255f)
    }
    var rotation by remember {
        mutableStateOf(android.provider.Settings.System.getInt(resolver,
            android.provider.Settings.System.ACCELEROMETER_ROTATION, 0) == 1)
    }

    fun open(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onClose()
        } catch (_: Exception) {
        }
    }

    fun canWrite(): Boolean {
        if (android.provider.Settings.System.canWrite(context)) return true
        open(Intent(ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName)))
        return false
    }

    fun media(key: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }

    Box(Modifier.fillMaxSize().background(Color(0x66000000))
        .pointerInput(Unit) { detectTapGestures { onClose() } }) {
        Column(
            Modifier.align(Alignment.Center).width(320.dp).graphicsLayer {
                alpha = panelProgress.coerceIn(0f, 1f)
                translationY = (panelProgress - 1f) * 120.dp.toPx()
                scaleX = 0.85f + 0.15f * panelProgress
                scaleY = 0.85f + 0.15f * panelProgress
            },
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BatteryBadge(battery, Modifier.align(Alignment.End))

            Row(Modifier.height(153.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Card(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxSize(), Arrangement.SpaceEvenly) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                            Round(Icons.Filled.AirplanemodeActive, 56) { open(Intent(ACTION_AIRPLANE_MODE_SETTINGS)) }
                            Round(Icons.Filled.SignalCellularAlt, 56) { open(Intent(ACTION_DATA_ROAMING_SETTINGS)) }
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                            Round(Icons.Filled.Wifi, 56, Blue) { open(Intent(ACTION_WIFI_SETTINGS)) }
                            Round(Icons.Filled.Bluetooth, 56) { open(Intent(ACTION_BLUETOOTH_SETTINGS)) }
                        }
                    }
                }
                Card(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
                        Text("Музыка", color = Color.White, fontSize = 16.sp)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                            Round(Icons.Filled.SkipPrevious, 44, Color.Transparent) { media(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
                            Round(Icons.Filled.PlayArrow, 52, Color.Transparent) { media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
                            Round(Icons.Filled.SkipNext, 44, Color.Transparent) { media(KeyEvent.KEYCODE_MEDIA_NEXT) }
                        }
                    }
                }
            }

            Row(Modifier.height(153.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.width(153.dp).fillMaxHeight(), Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Round(Icons.Filled.ScreenRotation, 69, if (rotation) Color(0xFF2FAE55) else Glassy) {
                            if (canWrite()) {
                                rotation = !rotation
                                android.provider.Settings.System.putInt(resolver,
                                    android.provider.Settings.System.ACCELEROMETER_ROTATION, if (rotation) 1 else 0)
                            }
                        }
                        Round(Icons.Filled.Cast, 69) { open(Intent(android.provider.Settings.ACTION_CAST_SETTINGS)) }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(69.dp).clip(CircleShape).background(Glassy)
                            .border(1.dp, Edge, CircleShape)
                            .clickable { open(Intent("android.settings.ZEN_MODE_SETTINGS")) }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.DarkMode, null, tint = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text("Не беспокоить", color = Color.White, fontSize = 13.sp)
                    }
                }
                VerticalBar(brightness, Icons.Filled.WbSunny, Color(0xFFEBBB00), { canWrite() }) {
                    brightness = it
                    android.provider.Settings.System.putInt(resolver,
                        android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                    android.provider.Settings.System.putInt(resolver,
                        android.provider.Settings.System.SCREEN_BRIGHTNESS, (it * 255).toInt().coerceAtLeast(1))
                }
                VerticalBar(volume, Icons.Filled.VolumeUp, Color(0xFF00AFD1), { true }) {
                    volume = it
                    try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVolume).toInt(), 0) }
                    catch (_: Exception) { }
                }
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Round(Icons.Filled.FlashlightOn, 69, if (torch) Color.White else Glassy,
                    if (torch) Blue else Color.White) {
                    try { torchId?.let { camera.setTorchMode(it, !torch) } } catch (_: Exception) { }
                }
                Round(Icons.Filled.Timer, 69) { open(Intent(AlarmClock.ACTION_SHOW_TIMERS)) }
                Round(Icons.Filled.Calculate, 69) {
                    open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
                }
                Round(Icons.Filled.PhotoCamera, 69) {
                    open(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                }
            }
        }
    }
}

@Composable
private fun Card(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier.fillMaxHeight().clip(shape).background(Glassy).border(1.dp, Edge, shape)
            .pointerInput(Unit) { detectTapGestures { } }
    ) { content() }
}

@Composable
private fun Round(
    icon: ImageVector,
    size: Int,
    color: Color = Glassy,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(color)
            .border(1.dp, if (color == Color.Transparent) color else Edge, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}

@Composable
private fun VerticalBar(
    value: Float,
    icon: ImageVector,
    tint: Color,
    allowed: () -> Boolean,
    onChange: (Float) -> Unit
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val check by rememberUpdatedState(allowed)
    Box(
        Modifier.width(69.dp).fillMaxHeight().clip(RoundedCornerShape(35.dp)).background(Glassy)
            .pointerInput(Unit) {
                var ok = false
                var level = 0f
                detectVerticalDragGestures(
                    onDragStart = { ok = check(); level = current }
                ) { input, amount ->
                    input.consume()
                    if (ok) {
                        level = (level - amount / size.height).coerceIn(0f, 1f)
                        change(level)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { if (check()) change((1f - it.y / size.height).coerceIn(0f, 1f)) }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(value.coerceIn(0f, 1f)).background(Color(0xF2FFFFFF)))
        Icon(icon, null, tint = tint, modifier = Modifier.padding(bottom = 18.dp).size(30.dp))
    }
}

@Composable
private fun BatteryBadge(level: Int, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("$level %", color = Color.White, fontSize = 17.sp)
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.size(width = 28.dp, height = 13.dp).clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.35f))
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(level / 100f).background(Color.White))
        }
    }
}
