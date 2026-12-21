package com.glassos.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppEntry(
    val name: String,
    val packageName: String,
    val icon: Drawable
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        setContent {
            GlassOSScreen(this)
        }
    }
}

fun loadApps(context: Context): List<AppEntry> {
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }

    return context.packageManager
        .queryIntentActivities(intent, 0)
        .mapNotNull { info ->
            try {
                AppEntry(
                    name = info.loadLabel(context.packageManager).toString(),
                    packageName = info.activityInfo.packageName,
                    icon = info.loadIcon(context.packageManager)
                )
            } catch (_: Exception) {
                null
            }
        }
        .distinctBy { it.packageName }
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
}

fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = drawable.intrinsicWidth.coerceIn(1, 192)
    val height = drawable.intrinsicHeight.coerceIn(1, 192)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(canvas)
    return bitmap
}

fun launchApp(context: Context, packageName: String) {
    try {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    } catch (_: Exception) {
    }
}

@Composable
fun GlassOSScreen(context: Context) {
    val apps = remember { loadApps(context) }
    var showAll by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val background = Brush.linearGradient(
        listOf(
            Color(0xFF101A38),
            Color(0xFF526C9A),
            Color(0xFF17233F)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
    ) {
        if (showAll) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "‹",
                        color = Color.White,
                        fontSize = 38.sp,
                        modifier = Modifier.clickable {
                            showAll = false
                            search = ""
                        }
                    )

                    Spacer(Modifier.width(16.dp))

                    Text(
                        "Приложения",
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(Modifier.weight(1f))

                    Text(
                        "${apps.size}",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 14.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White.copy(alpha = 0.17f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⌕", color = Color.White, fontSize = 25.sp)
                    Spacer(Modifier.width(12.dp))

                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 16.sp
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                        decorationBox = { innerTextField ->
                            Box {
                                if (search.isEmpty()) {
                                    Text(
                                        "Поиск приложений",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 16.sp
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(22.dp))

                val filteredApps = apps.filter {
                    it.name.contains(search, ignoreCase = true)
                }

                if (filteredApps.isEmpty()) {
                    Text(
                        "Ничего не найдено",
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(82.dp),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        contentPadding = PaddingValues(bottom = 30.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            AppIcon(
                                app = app,
                                onClick = {
                                    launchApp(context, app.packageName)
                                }
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(48.dp))

                Text(
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                    fontSize = 76.sp,
                    fontWeight = FontWeight.Light,
                    color = Color.White
                )

                Text(
                    SimpleDateFormat(
                        "EEEE, d MMMM",
                        Locale("ru")
                    ).format(Date()).replaceFirstChar { it.uppercase() },
                    fontSize = 16.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )

                Spacer(Modifier.height(42.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassCard("ПОГОДА", "21°")
                    GlassCard("КАЛЕНДАРЬ", "Сегодня")
                }

                Spacer(Modifier.weight(1f))

                Text(
                    "Все приложения  ›",
                    color = Color.White,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable { showAll = true }
                        .padding(14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White.copy(alpha = 0.19f),
                            RoundedCornerShape(30.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    apps.take(4).forEach { app ->
                        AppIcon(
                            app = app,
                            compact = true,
                            onClick = {
                                launchApp(context, app.packageName)
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    "GLASSOS • LIQUID GLASS",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}

@Composable
fun AppIcon(
    app: AppEntry,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val bitmap = remember(app.packageName) {
        drawableToBitmap(app.icon).asImageBitmap()
    }

    Column(
        modifier = Modifier
            .then(if (compact) Modifier.width(58.dp) else Modifier.fillMaxWidth())
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = app.name,
            modifier = Modifier.size(if (compact) 42.dp else 52.dp)
        )

        if (!compact) {
            Spacer(Modifier.height(7.dp))
            Text(
                app.name,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
fun GlassCard(title: String, value: String) {
    Column(
        modifier = Modifier
            .width(145.dp)
            .background(
                Color.White.copy(alpha = 0.17f),
                RoundedCornerShape(25.dp)
            )
            .padding(18.dp)
    ) {
        Text(
            title,
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            value,
            color = Color.White,
            fontSize = 23.sp
        )
    }
}
