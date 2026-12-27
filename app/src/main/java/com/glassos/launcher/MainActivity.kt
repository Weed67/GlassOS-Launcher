package com.glassos.launcher

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush as BrushIcon
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.draw.blur
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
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
import kotlinx.coroutines.delay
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

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // Обои и окно под строкой состояния и вырезом камеры
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode =
                    if (android.os.Build.VERSION.SDK_INT >= 30)
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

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
    if (drawable is AdaptiveIconDrawable) {
        val result = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        listOfNotNull(drawable.background, drawable.foreground).forEach {
            it.setBounds(-48, -48, 240, 240)
            it.draw(canvas)
        }
        return result
    }
    val probe = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, 192, 192)
    drawable.draw(Canvas(probe))
    if (android.graphics.Color.alpha(probe.getPixel(20, 20)) < 40) {
        val tile = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        canvas.drawColor(android.graphics.Color.WHITE)
        drawable.setBounds(14, 14, 178, 178)
        drawable.draw(canvas)
        return tile
    }

    val width = drawable.intrinsicWidth.coerceIn(1, 192)
    val height = drawable.intrinsicHeight.coerceIn(1, 192)
    val bitmap = Bitmap.createBitmap(
        width, height, Bitmap.Config.ARGB_8888
    )
    drawable.setBounds(0, 0, width, height)
    drawable.draw(Canvas(bitmap))
    return bitmap
}

// откуда тапнули, чтобы приложение «выросло» из иконки
var tapBounds: Rect? = null

fun launchApp(context: Context, packageName: String) {
    try {
        context.packageManager
            .getLaunchIntentForPackage(packageName)
            ?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val from = tapBounds
                tapBounds = null
                val view = (context as? android.app.Activity)?.window?.decorView
                val options = if (from != null && view != null) {
                    android.app.ActivityOptions.makeClipRevealAnimation(
                        view,
                        from.left.toInt(), from.top.toInt(),
                        from.width.toInt(), from.height.toInt()
                    ).toBundle()
                } else null
                context.startActivity(it, options)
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

    // Часы обновляются каждую секунду
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    // Кнопка «Назад» закрывает список или режим редактирования
    BackHandler {
        if (showAll) {
            showAll = false
            search = ""
        } else if (editing) {
            editing = false
            selectedPackage = null
        }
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
                .chunked(24)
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
                .filter { it !in existing && it !in saved.hidden && it !in saved.dock }

            missing.forEach { packageName ->
                val last = validPages.last().toMutableList()

                if (last.size >= 24) {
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

        val dockNow = validDock.ifEmpty { apps.take(4).map { it.packageName } }

        desktop = DesktopState(
            hidden = saved.hidden,
            pages = validPages.map { page ->
                page.map {
                    if (it is DesktopItem.App && it.packageName in dockNow)
                        DesktopItem.Empty
                    else it
                }
            },
            dock = dockNow
        )

        initialized = true
    }

    // Автоматическое сохранение
    LaunchedEffect(desktop, initialized) {
        if (initialized) {
            DesktopStore.save(context, desktop)
        }
    }

    val pageCount = maxOf(1, desktop.pages.size)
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
    var removeBounds by remember { mutableStateOf<Rect?>(null) }
    var leftBounds by remember { mutableStateOf<Rect?>(null) }
    var rightBounds by remember { mutableStateOf<Rect?>(null) }

    fun removeFromDesktop(packageName: String) {
        desktop = desktop.copy(
            pages = desktop.pages.map { page ->
                page.map {
                    if (it is DesktopItem.App && it.packageName == packageName)
                        DesktopItem.Empty
                    else it
                }
            },
            hidden = (desktop.hidden + packageName).distinct(),
            dock = desktop.dock - packageName
        )
        selectedPackage = null
    }

    // Ставит приложение в первую свободную ячейку страницы
    fun placeOnPage(packageName: String, pageIndex: Int) {
        val pages = desktop.pages.map { page ->
            page.map {
                if (it is DesktopItem.App && it.packageName == packageName)
                    DesktopItem.Empty
                else it
            }.toMutableList()
        }.toMutableList()

        while (pages.size <= pageIndex) pages.add(mutableListOf())

        var index = pageIndex
        while (true) {
            if (index == pages.size) pages.add(mutableListOf())
            val page = pages[index]
            while (page.size < 24) page.add(DesktopItem.Empty)
            val free = page.indexOf(DesktopItem.Empty)
            if (free >= 0) {
                page[free] = DesktopItem.App(packageName)
                break
            }
            index++
        }

        desktop = desktop.copy(
            pages = pages,
            hidden = desktop.hidden - packageName,
            dock = desktop.dock - packageName
        )
        currentPage = index
        selectedPackage = null
    }

    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var draggedFolder by remember { mutableStateOf<DesktopItem.Folder?>(null) }

    // Переносит папку: в ячейку этой страницы (обмен) или за край на соседнюю
    fun dropFolder(id: String, point: Offset) {
        val pages = desktop.pages.map { it.toMutableList() }.toMutableList()
        val from = pages.indexOfFirst { page ->
            page.any { it is DesktopItem.Folder && it.id == id }
        }
        if (from < 0) return
        val fromSlot = pages[from].indexOfFirst { it is DesktopItem.Folder && it.id == id }
        val folder = pages[from][fromSlot]

        val left = leftBounds
        val right = rightBounds
        var target = when {
            left != null && point.x <= left.right -> currentPage - 1
            right != null && point.x >= right.left -> currentPage + 1
            else -> currentPage
        }
        if (target < 0) return

        if (target == from) {
            val slot = cellBounds.entries
                .firstOrNull { it.value.contains(point) }?.key ?: return
            val page = pages[from]
            while (page.size < 24) page.add(DesktopItem.Empty)
            page[fromSlot] = page[slot]
            page[slot] = folder
        } else {
            while (true) {
                while (pages.size <= target) pages.add(mutableListOf())
                val page = pages[target]
                while (page.size < 24) page.add(DesktopItem.Empty)
                val free = page.indexOf(DesktopItem.Empty)
                if (free >= 0) {
                    page[free] = folder
                    pages[from][fromSlot] = DesktopItem.Empty
                    break
                }
                target++
            }
            currentPage = target
        }
        updatePages(pages)
    }

    // Кладёт в док; если мест нет, меняет местами с той, на которую навели
    fun moveToDock(packageName: String, x: Float) {
        val bounds = dockBounds ?: return
        val dock = desktop.dock.toMutableList()
        var replaced: String? = null
        val slot = ((x - bounds.left) / bounds.width * 4).toInt().coerceIn(0, 3)
        if (dock.size < 4) {
            dock.add(minOf(slot, dock.size), packageName)
        } else {
            replaced = dock[slot]
            dock[slot] = packageName
        }
        desktop = desktop.copy(
            dock = dock,
            pages = desktop.pages.map { page ->
                page.map {
                    if (it is DesktopItem.App && it.packageName == packageName) {
                        val old = replaced
                        if (old != null) DesktopItem.App(old) else DesktopItem.Empty
                    } else it
                }
            }
        )
        selectedPackage = null
    }

    // удаляем пустые страницы, когда ничего не тащим (первую оставляем под виджеты)
    LaunchedEffect(desktop, draggedPackage, draggedFolder, initialized) {
        if (!initialized || draggedPackage != null || draggedFolder != null) return@LaunchedEffect
        val empty = desktop.pages.indices.filter { i ->
            i > 0 && desktop.pages[i].all { it is DesktopItem.Empty }
        }
        if (empty.isEmpty()) return@LaunchedEffect
        val kept = desktop.pages.filterIndexed { i, _ -> i !in empty }
        currentPage = if (currentPage >= desktop.pages.size) kept.size
            else (currentPage - empty.count { it <= currentPage }).coerceIn(0, kept.size - 1)
        desktop = desktop.copy(pages = kept)
    }

    var showSettings by remember { mutableStateOf(false) }
    var swiping by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showPages by remember { mutableStateOf(false) }
    var showControl by remember { mutableStateOf(false) }
    remember { Settings.load(context) }
    var screenSize by remember { mutableStateOf(IntSize.Zero) }
    var wallpaper by remember { mutableStateOf<Wallpaper?>(null) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(wallpaperVersion) {
        wallpaper = withContext(Dispatchers.IO) { loadWallpaper(context) }
    }
    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) { saveWallpaper(context, uri) }
            wallpaperVersion++
        }
    }

    Box(
        modifier = Modifier
            .onSizeChanged { screenSize = it }
            .fillMaxSize()
            .blur(androidx.compose.animation.core.animateDpAsState(
                if (showControl) 28.dp else 0.dp, tween(300), label = "control-blur").value)
            .background(if (showAll) Color(0x99000000) else Color.Transparent)
    ) {
        wallpaper?.let {
            Image(
                bitmap = if (showAll) it.blurred else it.sharp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (showAll) Box(Modifier.fillMaxSize().background(Color(0x66000000)))
        }

        if (showAll) {
            // список как в iOS
            val searchFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { searchFocus.requestFocus() }

            val close = {
                showAll = false
                search = ""
            }
            val filtered = apps.filter { it.name.contains(search.trim(), ignoreCase = true) }
            // сначала русские буквы, потом латиница, в конце всё остальное
            val groups = filtered.groupBy {
                val c = it.name.trim().firstOrNull()?.uppercaseChar() ?: '#'
                if (c == 'Ё') 'Е' else if (c.isLetter()) c else '#'
            }.toList().sortedBy { (c, _) ->
                when {
                    c in 'А'..'Я' -> c.code
                    c == '#' -> 100000
                    else -> 10000 + c.code
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("⌕", color = Color.White.copy(alpha = 0.6f), fontSize = 22.sp)
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 17.sp
                            ),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                            decorationBox = { inner ->
                                Box {
                                    if (search.isEmpty()) {
                                        Text(
                                            "Библиотека приложений",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontSize = 17.sp,
                                            maxLines = 1
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                        )
                    }
                    Text(
                        "Отмена",
                        color = Color.White,
                        fontSize = 17.sp,
                        modifier = Modifier
                            .pointerInput(Unit) { detectTapGestures { close() } }
                            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp)
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 30.dp)
                ) {
                    groups.forEach { (letter, list) ->
                        item(key = "letter_$letter") {
                            Column(Modifier.padding(top = 14.dp)) {
                                Text(
                                    letter.toString(),
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                            }
                        }
                        list.forEach { app ->
                            item(key = app.packageName) {
                                val bitmap = remember(app.packageName) {
                                    drawableToBitmap(app.icon).asImageBitmap()
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerInput(app.packageName) {
                                            detectTapGestures(
                                                onTap = { launchApp(context, app.packageName) },
                                                // долгий тап возвращает на рабочий стол
                                                onLongPress = {
                                                    val onDesktop = desktop.pages.flatten().any {
                                                        (it is DesktopItem.App && it.packageName == app.packageName) ||
                                                            (it is DesktopItem.Folder && app.packageName in it.apps)
                                                    } || app.packageName in desktop.dock
                                                    if (!onDesktop) {
                                                        placeOnPage(app.packageName, minOf(currentPage, maxOf(1, desktop.pages.size) - 1))
                                                        close()
                                                    }
                                                }
                                            )
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        app.name,
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        maxLines = 1
                                    )
                                }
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
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(if (editing) 52.dp else 12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement =
                        Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(16.dp).fillMaxHeight()
                            .onGloballyPositioned { leftBounds = it.boundsInRoot() }
                    )

                    val pagerState = rememberPagerState(
                        initialPage = currentPage,
                        pageCount = { maxOf(1, desktop.pages.size) + 1 }
                    )
                    // перенос иконки на другую страницу прокручивает экран
                    LaunchedEffect(currentPage) {
                        if (pagerState.currentPage != currentPage) {
                            pagerState.animateScrollToPage(currentPage)
                        }
                    }
                    // после свайпа запоминаем страницу
                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.settledPage }
                            .collect { currentPage = it }
                    }

                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.isScrollInProgress }
                            .collectLatest {
                                if (!it) delay(800)
                                swiping = it
                            }
                    }

                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = draggedPackage == null && draggedFolder == null,
                        modifier = Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) {
                            var pulled = 0f
                            var fromRight = false
                            detectVerticalDragGestures(
                                onDragStart = { start -> pulled = 0f; fromRight = start.x > size.width / 2 },
                                onDragEnd = {
                                    if (pulled > 120f && !editing) {
                                        if (fromRight) showControl = true else showAll = true
                                    }
                                }
                            ) { change, amount ->
                                change.consume()
                                pulled += amount
                            }
                        }
                    ) { pageIndex ->
                        if (pageIndex == maxOf(1, desktop.pages.size)) {
                            AppLibrary(
                                apps = apps,
                                onSearch = { showAll = true },
                                onLaunch = { launchApp(context, it) }
                            )
                            return@HorizontalPager
                        }
                        val items = desktop.pages.getOrNull(pageIndex).orEmpty()
                        val pageSlots = (
                            items + List((24 - items.size).coerceAtLeast(0)) {
                                DesktopItem.Empty
                            }
                        ).take(24)

                        Column(modifier = Modifier.fillMaxSize()) {
                        // часы на первой странице, пока в ней свободны два нижних ряда
                        val widget = Settings.showClock && (Settings.showWeather || Settings.showCalendar) && pageIndex == 0 && pageSlots.drop(16).all { it is DesktopItem.Empty }
                        if (widget) {
                            SideEffect {
                                if (pagerState.currentPage == 0) (16..23).forEach { cellBounds.remove(it) }
                            }
                            TopWidgets(now, Modifier.weight(2f), editing)
                        }
                        pageSlots.take(if (widget) 16 else 24).chunked(4).forEachIndexed { rowIndex, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                rowItems.forEachIndexed { columnIndex, item ->
                                    val slotIndex = rowIndex * 4 + columnIndex

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .onGloballyPositioned { coordinates ->
                                                if (pageIndex == pagerState.currentPage) cellBounds[slotIndex] =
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
                                                        onRemove = { removeFromDesktop(app.packageName) },
                                                        onLongPress = {
                                                            editing = true
                                                            selectedPackage = app.packageName
                                                        },
                                                        onPositioned = { bounds ->
                                                            if (pageIndex == pagerState.currentPage) iconBounds[app.packageName] = bounds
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

                                                            var handled = false
                                                            if (source != null && point != null) {
                                                                val left = leftBounds
                                                                val right = rightBounds
                                                                if (dockBounds?.contains(point) == true) {
                                                                    moveToDock(source, point.x)
                                                                    handled = true
                                                                } else if (removeBounds?.contains(point) == true) {
                                                                    removeFromDesktop(source)
                                                                    handled = true
                                                                } else if (left != null && point.x <= left.right) {
                                                                    if (currentPage > 0) placeOnPage(source, currentPage - 1)
                                                                    handled = true
                                                                } else if (right != null && point.x >= right.left) {
                                                                    placeOnPage(source, currentPage + 1)
                                                                    handled = true
                                                                }
                                                            }

                                                            if (!handled && source != null && point != null) {
                                                                val targetSlot = cellBounds.entries
                                                                    .firstOrNull { it.value.contains(point) }
                                                                    ?.key

                                                                if (targetSlot != null) {
                                                                    val pages = desktop.pages
                                                                        .map { it.toMutableList() }
                                                                        .toMutableList()

                                                                    val page = pages.getOrNull(currentPage)

                                                                    if (page != null) {
                                                                        while (page.size < 24) {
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

                                                                                is DesktopItem.Folder -> {
                                                                                    page[targetSlot] = target.copy(
                                                                                        apps = (target.apps + source).distinct()
                                                                                    )
                                                                                    page[sourceSlot] = DesktopItem.Empty
                                                                                    updatePages(pages)
                                                                                    selectedPackage = null
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            draggedPackage = null
                                                            dragPosition = null
                                                            selectedPackage = null // чистый режим редактирования
                                                        },
                                                        onClick = {
                                                            if (!editing) launchApp(context, app.packageName)
                                                        }
                                                    )
                                                }
                                            }

                                            is DesktopItem.Folder -> {
                                                FolderTile(
                                                    item,
                                                    icons = item.apps.take(9).mapNotNull { appMap[it] },
                                                    dragging = draggedFolder?.id == item.id,
                                                    wiggling = editing,
                                                    onClick = { openedFolder = item },
                                                    onDragStart = { point ->
                                                        editing = true
                                                        selectedPackage = null
                                                        draggedFolder = item
                                                        dragPosition = point
                                                    },
                                                    onDrag = { delta ->
                                                        dragPosition =
                                                            (dragPosition ?: Offset.Zero) + delta
                                                    },
                                                    onDragEnd = {
                                                        dragPosition?.let { dropFolder(item.id, it) }
                                                        draggedFolder = null
                                                        dragPosition = null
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
                    }
                    Box(
                        Modifier.width(16.dp).fillMaxHeight()
                            .onGloballyPositioned { rightBounds = it.boundsInRoot() }
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .graphicsLayer { alpha = if (currentPage >= maxOf(1, desktop.pages.size)) 0f else 1f }
                        .glass(wallpaper, screenSize, CircleShape)
                        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.45f))), CircleShape)
                        .pointerInput(Unit) { detectTapGestures { showAll = true } }
                        .height(30.dp)
                        .widthIn(min = 90.dp)
                        .padding(horizontal = 12.dp)
                ) {
                    if (swiping || editing) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            repeat(pageCount + 1) { index ->
                                Box(
                                    Modifier.padding(horizontal = 4.dp).size(7.dp).background(
                                        if (currentPage == index) Color.White
                                        else Color.White.copy(alpha = 0.4f),
                                        CircleShape
                                    )
                                )
                            }
                        }
                    } else {
                        Text("⌕ Поиск", color = Color.White, fontSize = 14.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { dockBounds = it.boundsInRoot() }
                        .padding(horizontal = 8.dp)
                        .glass(wallpaper, screenSize, RoundedCornerShape(36.dp))
                        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.45f))), RoundedCornerShape(36.dp))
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
                            AppIcon(
                                app = app,
                                compact = true,
                                editing = editing,
                                onRemove = { removeFromDesktop(packageName) },
                                onLongPress = {
                                    if (editing) placeOnPage(packageName, minOf(currentPage, maxOf(1, desktop.pages.size) - 1))
                                    else editing = true
                                }
                            ) {
                                if (!editing) launchApp(context, packageName)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }
        if (editing && draggedPackage == null && !showAll) {
            EditButton(Icons.Filled.BrushIcon, Modifier.align(Alignment.TopStart),
                wallpaper, screenSize) {
                showMenu = true
            }
            EditButton(Icons.Filled.Check, Modifier.align(Alignment.TopEnd),
                wallpaper, screenSize) {
                editing = false
                selectedPackage = null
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
                        },
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = app.name,
                            modifier = Modifier.size(60.dp).clip(RoundedCornerShape(15.dp))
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

    // Папка под пальцем
    draggedFolder?.let { folder ->
        dragPosition?.let { position ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (position.x - 34.dp.toPx()).roundToInt(),
                            (position.y - 34.dp.toPx()).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                    }
            ) {
                FolderTile(folder, icons = folder.apps.take(9).mapNotNull { appMap[it] })
            }
        }
    }

    // Окно папки (iOS-папка)
    openedFolder?.let { folder ->
        BackHandler { openedFolder = null }

        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        val progress by animateFloatAsState(
            targetValue = if (shown) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 380f),
            label = "folder-open"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.coerceIn(0f, 1f) }
                .background(Color(0xF0101A38))
                .pointerInput(Unit) {
                    detectTapGestures { openedFolder = null }
                },
            contentAlignment = Alignment.Center
        ) {
            wallpaper?.let {
                Image(
                    bitmap = it.blurred,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Color(0x66000000)))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // тап по названию переименовывает
                Text(
                    folder.name,
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .pointerInput(folder.id) {
                            detectTapGestures {
                                renameFolder = folder
                                folderName = folder.name
                                openedFolder = null
                            }
                        }
                        .padding(16.dp)
                )

                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = 0.6f + 0.4f * progress
                            scaleY = 0.6f + 0.4f * progress
                        }
                        .width(300.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(40.dp))
                        .pointerInput(Unit) { detectTapGestures { } }
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 24.dp, horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    folder.apps.mapNotNull { appMap[it] }.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            row.forEach { app ->
                                AppIcon(app) {
                                    openedFolder = null
                                    launchApp(context, app.packageName)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsScreen(
            context = context,
            wallpaper = wallpaper,
            onPickWallpaper = {
                pickWallpaper.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onClose = { showSettings = false }
        )
    }

    if (showControl) ControlCenter(context, wallpaper) { showControl = false }

    if (showMenu) {
        EditMenu(
            context = context,
            wallpaper = wallpaper,
            screen = screenSize,
            onClose = { showMenu = false },
            onSettings = {
                showMenu = false
                editing = false
                showSettings = true
            },
            onWallpaper = {
                showMenu = false
                pickWallpaper.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPages = {
                showMenu = false
                showPages = true
            }
        )
    }
    if (showPages) {
        PagesScreen(desktop.pages, appMap, wallpaper, { updatePages(it) }) { showPages = false }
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
                modifier = Modifier.size(Settings.iconSize.dp).clip(RoundedCornerShape(15.dp)),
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
                .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(15.dp))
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

// Категория приложения: что сообщает Android, плюс подсказки по имени пакета
fun categoryOf(context: Context, pkg: String): String {
    val p = pkg.lowercase()
    fun has(vararg words: String) = words.any { it in p }
    val system = try {
        context.packageManager.getApplicationInfo(pkg, 0).category
    } catch (_: Exception) {
        -1
    }
    return when {
        has("bank", "sber", "tinkoff", "alfa", "vtb", "pay", "wallet", "kviku") -> "Финансы"
        has("drive2") -> "Транспорт"
        has("chrome", "browser") -> "Утилиты"
        has("ozon", "wildberries", "avito", "aliexpress", "market", "shop") -> "Покупки"
        has("telegram", "whatsapp", "vkontakte", "messag", "oneme", "dialer", "contacts", "mail") -> "Общение"
        system == android.content.pm.ApplicationInfo.CATEGORY_SOCIAL -> "Общение"
        system == android.content.pm.ApplicationInfo.CATEGORY_GAME -> "Игры"
        system == android.content.pm.ApplicationInfo.CATEGORY_AUDIO ||
            system == android.content.pm.ApplicationInfo.CATEGORY_VIDEO ||
            has("youtube", "music", "video", "player") -> "Медиа"
        system == android.content.pm.ApplicationInfo.CATEGORY_IMAGE ||
            has("camera", "gallery", "photo") -> "Фото"
        system == android.content.pm.ApplicationInfo.CATEGORY_MAPS ||
            has("maps", "taxi", "auto", "drive2", "navi") -> "Транспорт"
        system == android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY ||
            has("docs", "files", "office", "calendar", "note", "chatgpt", "claude") -> "Работа"
        has("android", "google", "oplus", "oneplus", "coloros", "heytap") -> "Система"
        else -> "Другое"
    }
}

@Composable
fun LibraryIcon(app: AppEntry, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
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

@Composable
fun ClockWidget(now: Date, modifier: Modifier = Modifier) {
    val russian = Locale("ru")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        WidgetCard(Modifier.weight(1f)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    SimpleDateFormat("EEEE", russian).format(now)
                        .replaceFirstChar { it.uppercase() },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    SimpleDateFormat("HH:mm", russian).format(now),
                    color = Color.White,
                    fontSize = 50.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Light,
                    maxLines = 1
                )
                Text(
                    SimpleDateFormat("d MMMM", russian).format(now),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp
                )
            }
        }

        WidgetCard(Modifier.weight(1f)) {
            val calendar = java.util.Calendar.getInstance()
            calendar.time = now
            val today = calendar.get(java.util.Calendar.DAY_OF_MONTH)
            val days = calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            calendar.set(java.util.Calendar.DAY_OF_MONTH, 1)
            // неделя начинается с понедельника
            val empty = (calendar.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
            val cells = List(empty) { 0 } + (1..days).toList()

            Column(Modifier.fillMaxSize()) {
                Text(
                    SimpleDateFormat("LLLL", russian).format(now).uppercase(russian),
                    color = Color(0xFFFF6961),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                val weeks = listOf(listOf("П", "В", "С", "Ч", "П", "С", "В")) +
                    cells.chunked(7).map { week ->
                        List(7) { i ->
                            val day = week.getOrElse(i) { 0 }
                            if (day == 0) "" else day.toString()
                        }
                    }
                weeks.forEachIndexed { index, week ->
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        week.forEach { label ->
                            val current = index > 0 && label == today.toString()
                            Box(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (current) {
                                    Box(Modifier.size(19.dp).background(Color(0xFFFF453A), CircleShape))
                                }
                                Text(
                                    label,
                                    color = Color.White.copy(alpha = if (index == 0) 0.6f else 1f),
                                    fontSize = 11.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetCard(modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(26.dp))
            .padding(12.dp)
    ) {
        content()
    }

}

@Composable
private fun EditButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    wallpaper: Wallpaper?,
    screen: IntSize,
    onClick: () -> Unit
) {
    val click by rememberUpdatedState(onClick)
    Box(
        modifier.statusBarsPadding().padding(horizontal = 28.dp, vertical = 8.dp)
            .glass(wallpaper, screen, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .pointerInput(Unit) { detectTapGestures { click() } }
            .size(width = 66.dp, height = 34.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(icon, null, tint = Color.White,
            modifier = Modifier.size(20.dp))
    }
}
