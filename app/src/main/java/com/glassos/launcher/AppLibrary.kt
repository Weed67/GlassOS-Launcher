package com.glassos.launcher
import androidx.compose.material3.Text

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppLibrary(
    apps: List<AppEntry>,
    onSearch: () -> Unit,
    onLaunch: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val groups = remember(apps) {
        apps.groupBy { categoryOf(context, it.packageName) }
            .toList()
            .sortedBy { (name, list) -> if (name == "Другое") 1000 else -list.size }
    }
    var opened by remember { mutableStateOf<String?>(null) }
    val openedApps = groups.firstOrNull { it.first == opened }?.second
    if (openedApps != null) BackHandler { opened = null }

    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
                .pointerInput(Unit) {
                    detectTapGestures { if (opened != null) opened = null else onSearch() }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (openedApps != null) "‹  $opened" else "⌕  Библиотека приложений",
                color = Color.White,
                fontSize = 16.sp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (openedApps != null) {
                openedApps.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LibraryIcon(app, 60.dp) { onLaunch(app.packageName) }
                                Text(
                                    app.name,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
                                )
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                groups.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        pair.forEach { (name, list) ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // 4 места: если приложений больше, последнее открывает категорию
                                val big = if (list.size > 4) 3 else list.size
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(Color.White.copy(alpha = 0.18f))
                                        .padding(12.dp)
                                ) {
                                    for (r in 0..1) {
                                        Row(Modifier.fillMaxWidth().weight(1f)) {
                                            for (c in 0..1) {
                                                val i = r * 2 + c
                                                Box(
                                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (i < big) {
                                                        LibraryIcon(list[i], 56.dp) {
                                                            onLaunch(list[i].packageName)
                                                        }
                                                    } else if (i == 3 && list.size > 4) {
                                                        Column(
                                                            modifier = Modifier.pointerInput(name) {
                                                                detectTapGestures { opened = name }
                                                            },
                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            list.drop(3).take(4).chunked(2).forEach { mini ->
                                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                    mini.forEach { app ->
                                                                        LibraryIcon(app, 26.dp) { opened = name }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Text(
                                    name,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
