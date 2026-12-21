package com.glassos.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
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
                    info.loadLabel(context.packageManager).toString(),
                    info.activityInfo.packageName,
                    info.loadIcon(context.packageManager)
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
    val bitmap = Bitmap.createBitmap(
        width, height, Bitmap.Config.ARGB_8888
    )
    drawable.setBounds(0, 0, width, height)
    drawable.draw(Canvas(bitmap))
    return bitmap
}

fun launchApp(context: Context, packageName: String) {
    try {
        context.packageManager
            .getLaunchIntentForPackage(packageName)
            ?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(it)
            }
    } catch (_: Exception) {
    }
}

@Composable
fun GlassOSScreen(context: Context) {
    val apps = remember { loadApps(context) }
    val appMap = remember(apps) {
        apps.associateBy { it.packageName }
    }

    val scope = rememberCoroutineScope()

    var desktop by remember {
        mutableStateOf(DesktopState())
    }

    var initialized by remember {
        mutableStateOf(false)
    }

    var currentPage by remember {
        mutableIntStateOf(0)
    }

    var showAll by remember {
        mutableStateOf(false)
    }

    var search by remember {
        mutableStateOf("")
    }

    var editing by remember {
        mutableStateOf(false)
    }

    var selectedPackage by remember {
        mutableStateOf<String?>(null)
    }

    val iconBounds = remember { mutableStateMapOf<String, Rect>() }
val cellBounds = remember { mutableStateMapOf<Int, Rect>() }
    var draggedPackage by remember { mutableStateOf<String?>(null) }
    var dragPosition by remember { mutableStateOf<Offset?>(null) }

    var openedFolder by remember {
        mutableStateOf<DesktopItem.Folder?>(null)
    }

    var renameFolder by remember {
        mutableStateOf<DesktopItem.Folder?>(null)
    }

    var folderName by remember {
        mutableStateOf("")
    }

    // Загружаем сохранённое расположение
    LaunchedEffect(apps) {
        val saved = DesktopStore.load(context)

        val installed = apps.map { it.packageName }.toSet()

        val validPages = saved.pages.map { page ->
            page.mapNotNull { item ->
                when (item) {
                    is DesktopItem.App ->
                        if (item.packageName in installed) item else null

                    is DesktopItem.Empty -> item

                    is DesktopItem.Folder -> {
                        val validApps = item.apps.filter {
                            it in installed
                        }
                        if (validApps.isNotEmpty()) {
                            item.copy(apps = validApps)
                        } else null
                    }
                }
            }
        }.toMutableList()

        if (validPages.isEmpty()) {
            apps.map { it.packageName }
                .chunked(20)
                .forEach { chunk ->
                    validPages.add(
                        chunk.map { DesktopItem.App(it) }
                    )
                }
        } else {
            val existing = validPages.flatMap { page ->
                page.flatMap { item ->
                    when (item) {
                        is DesktopItem.App ->
                            listOf(item.packageName)

                        is DesktopItem.Folder -> item.apps
                        is DesktopItem.Empty -> emptyList()
                    }
                }
            }.toSet()

            val missing = apps
                .map { it.packageName }
                .filter { it !in existing }

            missing.forEach { packageName ->
                val last = validPages.last().toMutableList()

                if (last.size >= 20) {
                    validPages.add(
                        listOf(DesktopItem.App(packageName))
                    )
                } else {
                    last.add(DesktopItem.App(packageName))
                    validPages[validPages.lastIndex] = last
                }
            }
        }

        val validDock = saved.dock
            .filter { it in installed }
            .distinct()
            .take(4)

        desktop = DesktopState(
            pages = validPages,
            dock = if (validDock.isEmpty()) {
                apps.take(4).map { it.packageName }
            } else validDock
        )

        initialized = true
    }

    // Автоматическое сохранение
    LaunchedEffect(desktop, initialized) {
        if (initialized) {
            DesktopStore.save(context, desktop)
        }
    }

    val pageCount = maxOf(3, desktop.pages.size)
    val pageApps = desktop.pages
        .getOrNull(currentPage)
        .orEmpty()

    val background = Brush.linearGradient(
        listOf(
            Color(0xFF101A38),
            Color(0xFF526C9A),
            Color(0xFF17233F)
        )
    )

    fun updatePages(pages: List<List<DesktopItem>>) {
        desktop = desktop.copy(pages = pages)
    }

    fun moveSelected(direction: Int) {
        val packageName = selectedPackage ?: return
        val pages = desktop.pages.map { it.toMutableList() }
            .toMutableList()

        val source = pages.indexOfFirst { page ->
            page.any {
                it is DesktopItem.App &&
                    it.packageName == packageName
            }
        }

        if (source < 0) return

        val target = source + direction
        if (target !in pages.indices) return

        val item = pages[source].first {
            it is DesktopItem.App &&
                it.packageName == packageName
        }

        pages[source].remove(item)
        pages[target].add(item)

        updatePages(pages)
        currentPage = target
    }

    fun reorderApps(sourcePackage: String, targetPackage: String) {
        if (sourcePackage == targetPackage) return

        val pages = desktop.pages.map { it.toMutableList() }.toMutableList()
        val page = pages.getOrNull(currentPage) ?: return

        val sourceIndex = page.indexOfFirst {
            it is DesktopItem.App && it.packageName == sourcePackage
        }
        val targetIndex = page.indexOfFirst {
            it is DesktopItem.App && it.packageName == targetPackage
        }

        if (sourceIndex < 0 || targetIndex < 0) return

        val source = page[sourceIndex]
        page[sourceIndex] = page[targetIndex]
        page[targetIndex] = source

        updatePages(pages)
    }

    fun removeSelected() {
    val packageName = selectedPackage ?: return
    val pages = desktop.pages.map { it.toMutableList() }.toMutableList()

    val pageIndex = pages.indexOfFirst { page ->
        page.any { it is DesktopItem.App && it.packageName == packageName }
    }
    if (pageIndex < 0) return

    val index = pages[pageIndex].indexOfFirst {
        it is DesktopItem.App && it.packageName == packageName
    }
    pages[pageIndex][index] = DesktopItem.Empty

    updatePages(pages)
    selectedPackage = null
}

fun createFolder(packageName: String) {
    val selected = selectedPackage ?: return
    if (selected == packageName) return

    val pages = desktop.pages.map { it.toMutableList() }.toMutableList()

    val pageIndex = pages.indexOfFirst { page ->
        page.any { it is DesktopItem.App && it.packageName == selected } &&
        page.any { it is DesktopItem.App && it.packageName == packageName }
    }
    if (pageIndex < 0) return

    val page = pages[pageIndex]
    val first = page.indexOfFirst {
        it is DesktopItem.App && it.packageName == selected
    }
    val second = page.indexOfFirst {
        it is DesktopItem.App && it.packageName == packageName
    }

    if (first < 0 || second < 0) return

    page[first] = DesktopItem.Folder(
        id = "folder_${System.currentTimeMillis()}",
        name = "Новая папка",
        apps = listOf(selected, packageName)
    )
    page[second] = DesktopItem.Empty

    updatePages(pages)
    selectedPackage = null
}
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
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "‹",
                        color = Color.White,
                        fontSize = 38.sp,
                        modifier = Modifier.pointerInput(Unit) {
                            detectTapGestures {
                                showAll = false
                                search = ""
                            }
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
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White.copy(alpha = 0.17f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(16.dp),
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
                        cursorBrush =
                            androidx.compose.ui.graphics.SolidColor(
                                Color.White
                            ),
                        decorationBox = { inner ->
                            Box {
                                if (search.isEmpty()) {
                                    Text(
                                        "Поиск приложений",
                                        color = Color.White.copy(alpha = 0.55f)
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(22.dp))

                val filtered = apps.filter {
                    it.name.contains(search, ignoreCase = true)
                }

                if (filtered.isEmpty()) {
                    Text(
                        "Ничего не найдено",
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(82.dp),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(22.dp),
                        contentPadding =
                            PaddingValues(bottom = 30.dp)
                    ) {
                        items(
                            filtered,
                            key = { it.packageName }
                        ) { app ->
                            AppIcon(app) {
                                launchApp(context, app.packageName)
                            }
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
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(38.dp))

                Text(
                    SimpleDateFormat(
                        "HH:mm",
                        Locale.getDefault()
                    ).format(Date()),
                    fontSize = 76.sp,
                    fontWeight = FontWeight.Light,
                    color = Color.White
                )

                Text(
                    SimpleDateFormat(
                        "EEEE, d MMMM",
                        Locale("ru")
                    ).format(Date()).replaceFirstChar {
                        it.uppercase()
                    },
                    fontSize = 16.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )

                Spacer(Modifier.height(26.dp))

                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {
                    GlassCard("ПОГОДА", "21°")
                    GlassCard("КАЛЕНДАРЬ", "Сегодня")
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement =
                        Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "‹",
                        color = Color.White,
                        fontSize = 28.sp,
                        modifier = Modifier.pointerInput(currentPage) {
                            detectTapGestures {
                                currentPage =
                                    (currentPage - 1).coerceAtLeast(0)
                            }
                        }
                    )

                    val pageSlots = (
                        pageApps + List((20 - pageApps.size).coerceAtLeast(0)) {
                            DesktopItem.Empty
                        }
                    ).take(20)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        pageSlots.chunked(5).forEachIndexed { rowIndex, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                rowItems.forEachIndexed { columnIndex, item ->
                                    val slotIndex = rowIndex * 5 + columnIndex

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(92.dp)
                                            .onGloballyPositioned { coordinates ->
                                                cellBounds[slotIndex] =
                                                    coordinates.boundsInRoot()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (item) {
                                            is DesktopItem.App -> {
                                                val app = appMap[item.packageName]

                                                if (app != null) {
                                                    AppIcon(
                                                        app = app,
                                                        dragging = draggedPackage == app.packageName,
                                                        editing = editing,
                                                        selected = selectedPackage == app.packageName,
                                                        onLongPress = {
                                                            editing = true
                                                            selectedPackage = app.packageName
                                                        },
                                                        onPositioned = { bounds ->
                                                            iconBounds[app.packageName] = bounds
                                                        },
                                                        onDragStart = { fingerPosition ->
                                                            editing = true
                                                            selectedPackage = app.packageName
                                                            draggedPackage = app.packageName
                                                            dragPosition =
                                                                iconBounds[app.packageName]?.topLeft?.plus(fingerPosition)
                                                        },
                                                        onDrag = { delta ->
                                                            dragPosition =
                                                                (dragPosition ?: Offset.Zero) + delta
                                                        },
                                                        onDragEnd = {
                                                            val source = draggedPackage
                                                            val point = dragPosition

                                                            if (source != null && point != null) {
                                                                val targetSlot = cellBounds.entries
                                                                    .firstOrNull { it.value.contains(point) }
                                                                    ?.key

                                                                if (targetSlot != null) {
                                                                    val pages = desktop.pages
                                                                        .map { it.toMutableList() }
                                                                        .toMutableList()

                                                                    val page = pages.getOrNull(currentPage)

                                                                    if (page != null) {
                                                                        while (page.size < 20) {
                                                                            page.add(DesktopItem.Empty)
                                                                        }

                                                                        val sourceSlot = page.indexOfFirst {
                                                                            it is DesktopItem.App &&
                                                                                it.packageName == source
                                                                        }

                                                                        if (sourceSlot >= 0 &&
                                                                            targetSlot != sourceSlot
                                                                        ) {
                                                                            when (val target = page[targetSlot]) {
                                                                                is DesktopItem.Empty -> {
                                                                                    page[sourceSlot] =
                                                                                        DesktopItem.Empty
                                                                                    page[targetSlot] =
                                                                                        DesktopItem.App(source)
                                                                                    updatePages(pages)
                                                                                }

                                                                                is DesktopItem.App -> {
                                                                                    createFolder(target.packageName)
                                                                                }

                                                                                is DesktopItem.Folder -> Unit
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            draggedPackage = null
                                                            dragPosition = null
                                                        },
                                                        onClick = {
                                                            if (editing) {
                                                                if (selectedPackage == null) {
                                                                    selectedPackage = app.packageName
                                                                } else {
                                                                    createFolder(app.packageName)
                                                                }
                                                            } else {
                                                                launchApp(context, app.packageName)
                                                            }
                                                        }
                                                    )
                                                }
                                            }

                                            is DesktopItem.Folder -> {
                                                FolderTile(
                                                    item,
                                                    onClick = {
                                                        openedFolder = item
                                                    },
                                                    onLongPress = {
                                                        renameFolder = item
                                                        folderName = item.name
                                                    }
                                                )
                                            }

                                            is DesktopItem.Empty -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "›",
                        color = Color.White,
                        fontSize = 28.sp,
                        modifier = Modifier.pointerInput(currentPage) {
                            detectTapGestures {
                                currentPage =
                                    (currentPage + 1)
                                        .coerceAtMost(pageCount - 1)
                            }
                        }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    repeat(pageCount) { index ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 5.dp)
                                .size(
                                    if (currentPage == index) 9.dp
                                    else 7.dp
                                )
                                .background(
                                    if (currentPage == index)
                                        Color.White
                                    else Color.White.copy(alpha = 0.4f),
                                    CircleShape
                                )
                        )
                    }
                }

                if (!editing) {
                    Text(
                        "Все приложения  ›",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    showAll = true
                                }
                            }
                            .padding(8.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White.copy(alpha = 0.20f),
                            RoundedCornerShape(30.dp)
                        )
                        .padding(
                            horizontal = 10.dp,
                            vertical = 14.dp
                        ),
                    horizontalArrangement =
                        Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    desktop.dock.forEach { packageName ->
                        appMap[packageName]?.let { app ->
                            AppIcon(app, compact = true) {
                                launchApp(context, packageName)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    "GLASSOS • LIQUID GLASS",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(6.dp))
            }
        }
        // Плавающая иконка во время перетаскивания
        draggedPackage?.let { packageName ->
            val position = dragPosition
            val app = appMap[packageName]

            if (position != null && app != null) {
                val bitmap = remember(packageName) {
                    drawableToBitmap(app.icon).asImageBitmap()
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (position.x - 34.dp.toPx()).roundToInt(),
                                (position.y - 34.dp.toPx()).roundToInt()
                            )
                        }
                        .width(68.dp)
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                            shadowElevation = 22.dp.toPx()
                        }
                        .background(
                            Color.White.copy(alpha = 0.18f),
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = app.name,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            app.name,
                            color = Color.White,
                            fontSize = 10.sp,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            lineHeight = 12.sp
                        )
                    }
                }
            }
        }

    }

    // Окно папки
    openedFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { openedFolder = null },
            title = { Text(folder.name) },
            text = {
                Column {
                    folder.apps.forEach { packageName ->
                        val app = appMap[packageName]
                        if (app != null) {
                            TextButton(
                                onClick = {
                                    openedFolder = null
                                    launchApp(context, packageName)
                                }
                            ) {
                                Text(app.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renameFolder = folder
                        folderName = folder.name
                        openedFolder = null
                    }
                ) {
                    Text("Переименовать")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { openedFolder = null }
                ) {
                    Text("Закрыть")
                }
            }
        )
    }

    // Переименование папки
    renameFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { renameFolder = null },
            title = { Text("Название папки") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pages = desktop.pages.map { page ->
                            page.map { item ->
                                if (
                                    item is DesktopItem.Folder &&
                                    item.id == folder.id
                                ) {
                                    item.copy(
                                        name = folderName.ifBlank {
                                            "Папка"
                                        }
                                    )
                                } else item
                            }
                        }

                        updatePages(pages)
                        renameFolder = null
                    }
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renameFolder = null }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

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
    onClick: () -> Unit
) {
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

    Column(
        modifier = Modifier
            .width(if (compact) 58.dp else 68.dp)
            .background(
                if (selected)
                    Color.White.copy(alpha = 0.25f)
                else Color.Transparent,
                RoundedCornerShape(12.dp)
            )
            .graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
                rotationZ = if (editing && !selected) wiggle else 0f
                translationY = if (selected) -7.dp.toPx() else 0f
                shadowElevation = if (selected) 18.dp.toPx() else 0f
                alpha = if (dragging) 0f else 1f
            }
            .onGloballyPositioned { coordinates ->
                if (!compact) onPositioned(coordinates.boundsInRoot())
            }
            .pointerInput(app.packageName, compact) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)

                    if (compact) {
                        if (waitForUpOrCancellation() != null) {
                            onClick()
                        }
                    } else {
                        val longPress = awaitLongPressOrCancellation(down.id)

                        if (longPress == null) {
                            onClick()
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
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = app.name,
            modifier = Modifier.size(
                if (compact) 42.dp else 48.dp
            )
        )

        if (!compact) {
            Spacer(Modifier.height(6.dp))

            Text(
                app.name,
                color = Color.White,
                fontSize = 10.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                lineHeight = 12.sp
            )

            if (editing && selected) {
                Text(
                    "✓",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun FolderTile(
    folder: DesktopItem.Folder,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .pointerInput(folder.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongPress() }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    Color.White.copy(alpha = 0.22f),
                    RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "▦",
                color = Color.White,
                fontSize = 30.sp
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            folder.name,
            color = Color.White,
            fontSize = 10.sp,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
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
