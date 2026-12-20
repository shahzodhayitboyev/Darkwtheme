package com.darkwtheme.launcher

import android.app.Activity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.abs
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlin.math.ceil
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import kotlin.math.roundToInt

private val ReadableShadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 12f)
private val MonoFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/* ------------------------------------------------------------------ */
/*  ROOT: fon rasmi + qora qatlam + ekranlar                           */
/* ------------------------------------------------------------------ */
@Composable
fun LauncherRoot(vm: LauncherViewModel) {
    BackHandler(enabled = true) {
        when {
            vm.auth != null -> vm.auth = null
            vm.menuApp != null -> vm.menuApp = null
            vm.screen == Screen.HIDDEN || vm.screen == Screen.SECURITY -> vm.screen = Screen.SETTINGS
            vm.screen != Screen.HOME -> vm.goHome()
            else -> Unit // launcher bosh ekranda yopilmaydi
        }
        Unit
    }

    // Yashirin bo'lim va PIN oynasida skrinshot / "so'nggi ilovalar" oldindan ko'rinishini bloklash
    val activity = LocalContext.current as? Activity
    val secure = vm.screen == Screen.HIDDEN || vm.auth != null
    LaunchedEffect(secure) {
        activity?.window?.let { w ->
            if (secure) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val systemBg = vm.bgMode == 1
    val scrim by animateFloatAsState(
        targetValue = if (vm.screen == Screen.HOME) vm.dim else (vm.dim + 0.45f).coerceAtMost(0.85f),
        animationSpec = tween(400),
        label = "scrim",
    )

    Box(Modifier.fillMaxSize().then(if (systemBg) Modifier else Modifier.background(Color.Black))) {
        if (!systemBg) {
            Image(
                painter = painterResource(R.drawable.bg_moon_lake),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        // O'qilishni yaxshilovchi yengil qora qatlam (scrim faqat chizish bosqichida o'qiladi)
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val sc = scrim
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = (sc + 0.20f).coerceAtMost(1f)),
                            0.45f to Color.Black.copy(alpha = sc),
                            1f to Color.Black.copy(alpha = (sc + 0.40f).coerceAtMost(1f)),
                        )
                    )
                }
        )

        AnimatedContent(
            targetState = vm.screen,
            transitionSpec = {
                fadeIn(tween(140)) togetherWith fadeOut(tween(90))
            },
            label = "screen",
        ) { target ->
            when (target) {
                Screen.HOME -> HomeScreen(vm)
                Screen.DRAWER -> DrawerScreen(vm)
                Screen.SETTINGS -> SettingsScreen(vm)
                Screen.HIDDEN -> HiddenScreen(vm)
                Screen.SECURITY -> SecurityScreen(vm)
            }
        }

        AppMenu(vm)
        EditAppDialog(vm)
        AuthOverlay(vm)
    }
}

/* ------------------------------------------------------------------ */
/*  HOME                                                               */
/* ------------------------------------------------------------------ */
private val HomeCellH = 84.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeScreen(vm: LauncherViewModel) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Pastki qator: Telefon, Xabarlar, Chrome, Kamera (telefondagi standart ilovalar)
    val dock = remember(vm.apps) { resolveDock(ctx, vm.apps) }
    val favApps = remember(vm.apps, vm.favorites) {
        vm.favorites.mapNotNull { pkg -> vm.apps.firstOrNull { it.packageName == pkg } }
    }
    var clockDown by remember { mutableStateOf(false) }
    var dragApp by remember { mutableStateOf<AppEntry?>(null) }
    var clockH by remember { mutableStateOf(0) }
    val clockOn = vm.showClock
    var zoneDragging by remember { mutableStateOf(false) }
    // Soat o'chirilgan bo'lsa, joylashuv ahamiyatsiz
    val pos = if (clockOn) vm.clockPos else 0

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = {
                    // Soatni bosib turib surish soat joyini o'zgartiradi, sozlamalar ochilmaydi
                    if (!clockDown) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.openSettings()
                    }
                })
            }
            .pointerInput(Unit) {
                // Istalgan joydan (ilova ustidan ham) tepaga surish -> ilovalar menyusi.
                // Initial bosqichda kuzatadi va hodisani iste'mol qilmaydi: sahifa surish/bosish buzilmaydi.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val threshold = 44.dp.toPx()
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        if (dragApp != null || zoneDragging) break
                        val dy = c.position.y - down.position.y
                        val dx = abs(c.position.x - down.position.x)
                        if (-dy > threshold && -dy > dx * 1.2f) {
                            c.consume()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.screen = Screen.DRAWER
                            break
                        }
                        if (dx > threshold * 1.5f && dx > -dy) break
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        val cellHpx = with(density) { HomeCellH.toPx() }
        val cellWpx = constraints.maxWidth / HOME_COLS.toFloat()
        val cellWdp = with(density) { cellWpx.toDp() }
        val widthPx = constraints.maxWidth.toFloat()
        val maxHeightPx = constraints.maxHeight
        val bottomH = 28.dp + 8.dp + 44.dp + 6.dp + (if (dock.isNotEmpty()) DockH + 8.dp else 0.dp)
        val pagerH = (maxHeight - bottomH).coerceAtLeast(HomeCellH)
        val rows = (with(density) { pagerH.toPx() } / cellHpx).toInt().coerceAtLeast(1)

        // Soat 0-sahifada bir necha qatorni egallaydi
        val clockRows = if (clockOn) {
            (if (clockH > 0) ceil(clockH / cellHpx).toInt() else 4).coerceIn(0, rows)
        } else 0
        val clockTop = when (pos) {
            0 -> 0
            1 -> (rows - clockRows) / 2
            else -> rows - clockRows
        }.coerceAtLeast(0)
        val zoneBlocked = remember(clockRows, clockTop) {
            (clockTop until clockTop + clockRows)
                .flatMap { r -> (0 until HOME_COLS).map { c -> r * HOME_COLS + c } }
                .toSet()
        }

        // Bosh sahifaga erkin joylangan vidjetlar
        // Hamma yoqilgan vidjet alohida joylashadi (soat bilan guruhlanmaydi): birini bossangiz boshqasi qimirlamaydi
        val placedIds = ALL_WIDGETS.map { it.id }.filter { it in vm.widgets }
        val placedRes = remember(placedIds, vm.placed, rows, zoneBlocked, vm.homePages) {
            resolvePlaced(placedIds, vm.placed, rows, zoneBlocked, vm.homePages)
        }
        val placedMap = placedRes.first
        LaunchedEffect(placedMap) {
            if (vm.apps.isNotEmpty() && placedIds.isNotEmpty() && vm.placed.filterKeys { it in placedMap } != placedMap) {
                vm.updatePlaced(placedMap)
            }
        }
        val blocked = remember(placedMap, zoneBlocked) {
            zoneBlocked + placedMap.values.flatMap { widgetKeys(it / PAGE_MUL, it % PAGE_MUL) }
        }

        val favKeys = favApps.map { it.packageName }
        val computed = remember(favKeys, vm.homePos, rows, blocked, placedRes.second) {
            computeHomeLayout(favKeys, vm.homePos, rows, blocked, placedRes.second)
        }
        val layout = computed.first
        val pages = computed.second
        LaunchedEffect(layout, pages) {
            if (vm.apps.isNotEmpty() &&
                (vm.homePos.filterKeys { it in layout } != layout || vm.homePages != pages)
            ) vm.setHomeLayout(layout, pages)
        }
        val slotApps = remember(layout, favApps) {
            val byPkg = favApps.associateBy { it.packageName }
            layout.entries.mapNotNull { (k, v) -> byPkg[k]?.let { v to it } }.toMap()
        }

        val pagerState = rememberPagerState(pageCount = { pages })
        var dragPos by remember { mutableStateOf(Offset.Zero) }
        var goTo by remember { mutableStateOf(-1) }

        val slotsState = rememberUpdatedState(slotApps)
        val rowsState = rememberUpdatedState(rows)
        val cellWState = rememberUpdatedState(cellWpx)
        val pagesState = rememberUpdatedState(pages)
        val dropState = rememberUpdatedState<(AppEntry, Offset, Int) -> Unit> { app, p, page ->
            val removeH = with(density) { 72.dp.toPx() }
            if (p.y < removeH) {
                vm.toggleFavorite(app.packageName)
            } else if (p.x >= 0f && p.y >= 0f) {
                val col = (p.x / cellWpx).toInt()
                val row = (p.y / cellHpx).toInt()
                val slot = row * HOME_COLS + col
                if (col < HOME_COLS && row < rows && (page * PAGE_MUL + slot) !in blocked) {
                    vm.moveHome(app.packageName, page * PAGE_MUL + slot, layout, pages)
                }
            }
        }

        val dropWidget = rememberUpdatedState<(String, Int, Float, Float) -> Unit> { id, page, topPx, dx ->
            if (topPx < -cellHpx * WIDGET_ROWS / 2f) {
                // Ekranning tepasidan chiqarib tashlandi: vidjet olib tashlanadi
                vm.toggleWidget(id, false)
            } else {
                var newPage = page
                if (dx > widthPx * 0.28f) newPage = page + 1 else if (dx < -widthPx * 0.28f) newPage = page - 1
                newPage = newPage.coerceIn(0, MAX_HOME_PAGES - 1)
                val wantRow = (topPx / cellHpx).roundToInt().coerceIn(0, (rows - WIDGET_ROWS).coerceAtLeast(0))
                val taken = zoneBlocked + placedMap.filterKeys { it != id }.values
                    .flatMap { widgetKeys(it / PAGE_MUL, it % PAGE_MUL) }
                // Tanlangan joy band bo'lsa, eng yaqin bo'sh qatorga tushadi (vidjetlar qo'shilib ketmaydi)
                val maxRow = (rows - WIDGET_ROWS).coerceAtLeast(0)
                var newRow = -1
                search@ for (d in 0..maxRow) {
                    for (cand in listOf(wantRow - d, wantRow + d)) {
                        if (cand in 0..maxRow && widgetKeys(newPage, cand).none { it in taken }) {
                            newRow = cand
                            break@search
                        }
                    }
                }
                if (newRow >= 0) {
                    if (newPage >= pages) vm.addHomePage(pages)
                    vm.updatePlaced(placedMap + (id to newPage * PAGE_MUL + newRow))
                    if (newPage != page) goTo = newPage
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }

        // Yangi sahifa qo'shilgach unga o'tish
        LaunchedEffect(goTo, pages) {
            if (goTo in 0 until pages) {
                pagerState.animateScrollToPage(goTo)
                goTo = -1
            }
        }

        // Ilova ekran chetida ushlab turilsa: keyingi sahifaga o'tadi (oxirgisida yangi sahifa ochadi)
        val edgePx = with(density) { 36.dp.toPx() }
        val edge = when {
            dragApp == null -> 0
            dragPos.x < edgePx -> -1
            dragPos.x > widthPx - edgePx -> 1
            else -> 0
        }
        LaunchedEffect(edge) {
            if (edge != 0) {
                while (true) {
                    delay(650)
                    val cur = pagerState.currentPage
                    val total = pagesState.value
                    if (edge > 0 && cur >= total - 1) {
                        if (slotsState.value.keys.any { it / PAGE_MUL == cur }) vm.addHomePage(total)
                    } else if (cur + edge in 0 until total) {
                        pagerState.animateScrollToPage(cur + edge)
                    }
                    delay(500)
                }
            }
        }

        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(pagerH)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (pagerState.isScrollInProgress) return@awaitEachGesture
                            val page = pagerState.currentPage
                            val cw = cellWState.value
                            val col = (down.position.x / cw).toInt()
                            val row = (down.position.y / cellHpx).toInt()
                            if (down.position.x < 0f || down.position.y < 0f ||
                                col >= HOME_COLS || row >= rowsState.value
                            ) return@awaitEachGesture
                            val startApp = slotsState.value[page * PAGE_MUL + row * HOME_COLS + col]
                                ?: return@awaitEachGesture
                            down.consume()

                            val slop = viewConfiguration.touchSlop
                            var outcome = 0 // 1 = bosildi, 2 = surildi
                            val timedOut = withTimeoutOrNull<Unit>(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val c = ev.changes.firstOrNull { it.id == down.id }
                                    if (c == null) {
                                        outcome = 2
                                        return@withTimeoutOrNull
                                    }
                                    if (!c.pressed) {
                                        c.consume()
                                        outcome = 1
                                        return@withTimeoutOrNull
                                    }
                                    if ((c.position - down.position).getDistance() > slop) {
                                        outcome = 2
                                        return@withTimeoutOrNull
                                    }
                                }
                            } == null

                            if (!timedOut) {
                                if (outcome == 1) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.open(startApp)
                                }
                                return@awaitEachGesture
                            }

                            // Bosib turildi: ilovani sudrab ko'chirish
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            dragApp = startApp
                            dragPos = down.position
                            var moved = false
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                c.consume()
                                if (!c.pressed) break
                                dragPos = c.position
                                if ((c.position - down.position).getDistance() > slop * 2) moved = true
                            }
                            val endPos = dragPos
                            val dropPage = pagerState.currentPage
                            dragApp = null
                            if (moved) dropState.value(startApp, endPos, dropPage) else vm.menuApp = startApp
                        }
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = dragApp == null,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Box(Modifier.fillMaxSize()) {
                        if (page == 0 && clockOn) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(0, (clockTop * cellHpx).roundToInt()) }
                                    .onSizeChanged { if (it.height != clockH) clockH = it.height }
                            ) {
                                MovableClock(vm, maxHeightPx, { zoneDragging = it }) { clockDown = it }
                            }
                        }
                        for ((wid, wpos) in placedMap) {
                            if (wpos / PAGE_MUL != page) continue
                            key(wid) {
                                PlacedWidget(
                                    vm = vm,
                                    id = wid,
                                    page = page,
                                    row = wpos % PAGE_MUL,
                                    cellHpx = cellHpx,
                                    onPressed = { clockDown = it },
                                    onDragging = { zoneDragging = it },
                                    onDrop = { i, pg, top, dx -> dropWidget.value(i, pg, top, dx) },
                                )
                            }
                        }
                        for ((posKey, app) in slotApps) {
                            if (posKey / PAGE_MUL != page) continue
                            val slot = posKey % PAGE_MUL
                            val col = slot % HOME_COLS
                            val row = slot / HOME_COLS
                            val isDragged = dragApp?.packageName == app.packageName
                            Box(
                                Modifier
                                    .offset { IntOffset((col * cellWpx).roundToInt(), (row * cellHpx).roundToInt()) }
                                    .size(cellWdp, HomeCellH)
                                    .graphicsLayer { alpha = if (isDragged) 0.25f else 1f }
                            ) {
                                HomeCell(app, vm.monochrome, app.packageName in vm.locked)
                            }
                        }
                    }
                }

                val da = dragApp
                if (da != null) {
                    val removeH = with(density) { 72.dp.toPx() }
                    val inRemove = dragPos.y < removeH
                    val hCol = (dragPos.x / cellWpx).toInt()
                    val hRow = (dragPos.y / cellHpx).toInt()
                    val hSlot = hRow * HOME_COLS + hCol
                    if (!inRemove && dragPos.x >= 0f && hCol < HOME_COLS && hRow < rows &&
                        (pagerState.currentPage * PAGE_MUL + hSlot) !in blocked
                    ) {
                        Box(
                            Modifier
                                .offset { IntOffset((hCol * cellWpx).roundToInt(), (hRow * cellHpx).roundToInt()) }
                                .size(cellWdp, HomeCellH)
                                .padding(3.dp)
                                .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)), RoundedCornerShape(16.dp))
                        )
                    }
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = if (inRemove) 0.38f else 0.16f))
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("Bosh ekrandan olib tashlash", color = Color.White, fontSize = 13.sp)
                    }
                    Box(
                        Modifier
                            .offset { IntOffset((dragPos.x - cellWpx / 2).roundToInt(), (dragPos.y - cellHpx / 2).roundToInt()) }
                            .size(cellWdp, HomeCellH)
                            .graphicsLayer { scaleX = 1.15f; scaleY = 1.15f; alpha = 0.92f }
                    ) {
                        HomeCell(da, vm.monochrome, da.packageName in vm.locked)
                    }
                }
            }

            val currentEmpty = slotApps.keys.none { it / PAGE_MUL == pagerState.currentPage }
            PageIndicator(
                count = pages,
                current = pagerState.currentPage,
                currentEmpty = currentEmpty,
                onAdd = {
                    vm.addHomePage(pages)
                    goTo = pages
                },
                onRemove = { vm.removeHomePage(pagerState.currentPage) },
            )
            Spacer(Modifier.height(8.dp))
            if (dock.isNotEmpty()) {
                HomeDock(dock, vm)
                Spacer(Modifier.height(8.dp))
            }
            HomeHandle(vm)
            Spacer(Modifier.height(6.dp))
        }
    }
}

private val DockH = 72.dp

/** Telefon, Xabarlar, Chrome va Kamera ilovalarini topadi (o'rnatilganlari, shu tartibda). */
private fun resolveDock(ctx: android.content.Context, apps: List<AppEntry>): List<AppEntry> {
    if (apps.isEmpty()) return emptyList()
    val pm = ctx.packageManager

    /** Paketning ishga tushirish yozuvlari ichidan eng mos keladiganini tanlaydi (masalan, Kontaktlar emas, Telefon). */
    fun best(pkg: String, hints: List<String>, avoid: List<String>): AppEntry? {
        val entries = apps.filter { it.packageName == pkg }
        if (entries.isEmpty()) return null
        fun score(e: AppEntry): Int {
            val act = e.activityName.lowercase()
            val lab = e.originalLabel.lowercase()
            var sc = 0
            if (hints.any { act.contains(it) || lab.contains(it) }) sc += 3
            if (avoid.any { act.contains(it) || lab.contains(it) }) sc -= 4
            return sc
        }
        return entries.maxByOrNull { score(it) }
    }
    fun isBad(e: AppEntry, avoid: List<String>): Boolean {
        val act = e.activityName.lowercase()
        val lab = e.originalLabel.lowercase()
        return avoid.any { act.contains(it) || lab.contains(it) }
    }
    fun intentPkgs(i: android.content.Intent): List<String> {
        val def = runCatching {
            pm.resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()
        val all = runCatching {
            pm.queryIntentActivities(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.packageName }
        }.getOrDefault(emptyList())
        return (listOfNotNull(def) + all).filter { it != "android" }.distinct()
    }
    /** Nomzod paketlar ichidan birinchi mosini (yomon belgisiz) qaytaradi, bo'lmasa birinchisini. */
    fun pick(pkgs: List<String>, hints: List<String>, avoid: List<String>): AppEntry? {
        val found = pkgs.distinct().mapNotNull { best(it, hints, avoid) }
        return found.firstOrNull { !isBad(it, avoid) } ?: found.firstOrNull()
    }

    val contactsWords = listOf("contact", "kontakt", "people", "address")

    // Telefon (terish ilovasi): avval tizimning standart dialer'i, keyin DIAL ishorasi
    val dialerDefault = runCatching {
        (ctx.getSystemService(android.content.Context.TELECOM_SERVICE) as android.telecom.TelecomManager).defaultDialerPackage
    }.getOrNull()
    val phonePkgs = listOfNotNull(dialerDefault) +
        intentPkgs(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:")))
    val phoneHints = listOf("dial", "phone", "telefon", "qo'ng'iroq", "call")
    // Telefon: avval terish (DIAL) ishorasiga javob beradigan aniq activity, Kontaktlar esa chetlab o'tiladi.
    // Eslatma: ba'zi qurilmalarda ikkalasi ham "com.android.contacts" paketida, shuning uchun
    // paket nomiga emas, faqat activity'ning oddiy nomi va yorlig'iga qaraymiz.
    val dialResolved = runCatching {
        pm.queryIntentActivities(
            android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:")),
            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY,
        ).filter { it.activityInfo.packageName != "android" }
    }.getOrDefault(emptyList())
    val dialKeys = dialResolved.map { it.activityInfo.packageName + "/" + it.activityInfo.name }.toSet()
    fun simpleName(e: AppEntry) = e.activityName.substringAfterLast('.').lowercase()
    fun looksContacts(e: AppEntry): Boolean {
        val n = simpleName(e); val l = e.originalLabel.lowercase()
        return contactsWords.any { n.contains(it) || l.contains(it) } || n.contains("people")
    }
    fun phoneScore(e: AppEntry): Int {
        val n = simpleName(e); val l = e.originalLabel.lowercase()
        var sc = 0
        if (e.key in dialKeys) sc += 6
        if (phoneHints.any { n.contains(it) || l.contains(it) }) sc += 4
        if (looksContacts(e)) sc -= 8
        if (e.packageName == dialerDefault) sc += 2
        return sc
    }
    val phoneCandidates = apps.filter { it.packageName in phonePkgs }
    var phone: AppEntry? = phoneCandidates.maxByOrNull { phoneScore(it) }?.takeIf { phoneScore(it) > -4 }
    if (phone == null) {
        // Launcher ro'yxatida telefon yozuvi yo'q bo'lsa, DIAL activity'sining o'zidan yasaymiz
        phone = dialResolved.firstOrNull { ri ->
            val n = ri.activityInfo.name.substringAfterLast('.').lowercase()
            contactsWords.none { n.contains(it) } && !n.contains("people")
        }?.let { ri ->
            runCatching {
                AppEntry(
                    label = ri.loadLabel(pm).toString(),
                    packageName = ri.activityInfo.packageName,
                    activityName = ri.activityInfo.name,
                    icon = ri.loadIcon(pm).toBitmap(128, 128).asImageBitmap(),
                )
            }.getOrNull()
        }
    }
    if (phone == null) {
        phone = apps.firstOrNull { it.originalLabel.lowercase() in setOf("telefon", "phone", "dialer") }
    }

    // Xabarlar: tizimning standart SMS ilovasi
    val smsDefault = runCatching { android.provider.Telephony.Sms.getDefaultSmsPackage(ctx) }.getOrNull()
    val smsPkgs = listOfNotNull(smsDefault) +
        intentPkgs(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_APP_MESSAGING)) +
        intentPkgs(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")))
    val sms = pick(smsPkgs, listOf("messag", "mms", "sms", "conversation", "xabar", "habar"), contactsWords)

    // Chrome (bo'lmasa standart brauzer)
    val chrome = apps.firstOrNull { it.packageName == "com.android.chrome" }
        ?: pick(intentPkgs(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))), emptyList(), emptyList())

    // Kamera
    val camera = pick(
        intentPkgs(android.content.Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) +
            intentPkgs(android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)),
        listOf("camera", "kamera"), emptyList(),
    )
    return listOfNotNull(phone, sms, chrome, camera).distinctBy { it.key }
}

/** Bosh ekran pastidagi doimiy qator: 4 ta asosiy ilova teng oraliqda. */
@Composable
private fun HomeDock(dock: List<AppEntry>, vm: LauncherViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(DockH)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black.copy(alpha = 0.38f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), RoundedCornerShape(28.dp)),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dock.forEach { app ->
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { vm.open(app) }
                    .padding(2.dp),
                colorFilter = if (vm.monochrome && !app.customIcon) MonoFilter else null,
            )
        }
    }
}

/** Bosh ekrandagi ilova katakchasi (bosish va sudrash HomeScreen'dagi umumiy ishora orqali). */
@Composable
private fun HomeCell(app: AppEntry, mono: Boolean, locked: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = null,
            modifier = Modifier
                .size(50.dp)
                .border(BorderStroke(1.5.dp, Color.White), RoundedCornerShape(16.dp))
                .padding(3.dp)
                .clip(RoundedCornerShape(13.dp)),
            colorFilter = if (mono && !app.customIcon) MonoFilter else null,
        )
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                app.label,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = ReadableShadow),
                modifier = Modifier.weight(1f, fill = false),
            )
            if (locked) {
                Spacer(Modifier.width(4.dp))
                LockBadge()
            }
        }
    }
}

/** Sahifa nuqtalari + yangi sahifa qo'shish (+) va bo'sh sahifani o'chirish (−). */
@Composable
private fun PageIndicator(
    count: Int,
    current: Int,
    currentEmpty: Boolean,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count > 1 && currentEmpty) {
            Text(
                "−", color = LightGray, fontSize = 20.sp,
                modifier = Modifier.clip(CircleShape).clickable { onRemove() }.padding(horizontal = 12.dp),
            )
        }
        repeat(count) { i ->
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (i == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (i == current) 0.95f else 0.35f))
            )
        }
        Text(
            "+", color = LightGray, fontSize = 20.sp,
            modifier = Modifier.clip(CircleShape).clickable { onAdd() }.padding(horizontal = 12.dp),
        )
    }
}

/** Soat: bosib turib yuqoriga/pastga sudralsa, eng yaqin joyga (tepa / o'rta / past) o'tadi. */
@Composable
private fun MovableClock(vm: LauncherViewModel, rootH: Int, onDragging: (Boolean) -> Unit, onPressed: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    var offset by remember { mutableStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var centerY by remember { mutableStateOf(0f) }

    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                if (!dragging) centerY = it.positionInRoot().y + it.size.height / 2f
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        onPressed(ev.changes.any { it.pressed })
                    }
                }
            }
            .pointerInput(rootH) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragging = true
                        onDragging(true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        offset += amount.y
                    },
                    onDragEnd = {
                        val target = centerY + offset
                        val slots = listOf(0.18f, 0.5f, 0.82f).map { it * rootH }
                        val idx = slots.indices.minByOrNull { abs(slots[it] - target) } ?: 0
                        dragging = false
                        onDragging(false)
                        offset = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.updateClockPos(idx)
                    },
                    onDragCancel = { dragging = false; onDragging(false); offset = 0f },
                )
            }
            .graphicsLayer {
                translationY = offset
                val sc = if (dragging) 1.05f else 1f
                scaleX = sc
                scaleY = sc
                alpha = if (dragging) 0.8f else 1f
            }
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (vm.showClock) HomeClock(vm.clockStyle, vm.clock24)
        }
    }
}

/** Kichik uy belgisi va tagida qisqa chiziqcha: bosilsa yoki yuqoriga surilsa ilovalar ro'yxati ochiladi. */
@Composable
private fun HomeHandle(vm: LauncherViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { vm.screen = Screen.DRAWER },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(22.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val house = Path().apply {
                moveTo(w * 0.08f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.12f)
                lineTo(w * 0.92f, h * 0.50f)
                moveTo(w * 0.20f, h * 0.44f)
                lineTo(w * 0.20f, h * 0.88f)
                lineTo(w * 0.80f, h * 0.88f)
                lineTo(w * 0.80f, h * 0.44f)
            }
            drawPath(house, Color.White.copy(alpha = 0.9f), style = stroke)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .width(28.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.7f))
        )
    }
}

/** Shaffof "shisha" kartochka. */
@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.32f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), RoundedCornerShape(24.dp))
    ) { content() }
}

/* ------------------------------------------------------------------ */
/*  DRAWER: qidiruv + barcha ilovalar                                   */
/* ------------------------------------------------------------------ */
@Composable
private fun DrawerScreen(vm: LauncherViewModel) {
    val results = remember(vm.apps, vm.query) {
        val q = vm.query.trim()
        if (q.isEmpty()) vm.apps else vm.apps.filter { it.label.contains(q, ignoreCase = true) }
    }
    val searching = vm.query.isNotBlank()

    // Qidiruv yo'q bo'lsa: harf bo'limlari (A, B, C ...) bilan guruhlangan ro'yxat
    val rows: List<Any> = remember(results, searching) {
        if (searching) {
            results
        } else {
            buildList<Any> {
                results.groupBy { sectionOf(it.label) }
                    .toSortedMap(compareBy<Char> { it == '#' }.thenBy { it })
                    .forEach { (letter, list) ->
                        add(letter)
                        addAll(list)
                    }
            }
        }
    }
    val letters = remember(rows) { rows.filterIsInstance<Char>() }
    val showBar = !searching && letters.size > 3

    val top = remember(vm.apps, vm.usageTick, searching) { if (searching) emptyList() else vm.topApps(4) }
    val listState = rememberLazyListState()
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (vm.autoKeyboard) runCatching { focus.requestFocus() } }

    val haptic = LocalHapticFeedback.current
    // Ekranda eng tepada turgan ilovaning harfi (harflar panelida yoritiladi)
    val currentLetter by remember(rows, results, top, showBar) {
        derivedStateOf {
            if (!showBar) null else {
                val off = if (top.isNotEmpty()) 1 else 0
                if (vm.drawerGrid) {
                    val i = gridState.firstVisibleItemIndex - off
                    if (i < 0) letters.firstOrNull() else results.getOrNull(i)?.let { sectionOf(it.label) }
                } else {
                    val i = listState.firstVisibleItemIndex - off
                    if (i < 0) letters.firstOrNull() else when (val r = rows.getOrNull(i)) {
                        is Char -> r
                        is AppEntry -> sectionOf(r.label)
                        else -> null
                    }
                }
            }
        }
    }
    // Ro'yxat eng tepada turganda pastga surilsa -> bosh ekranga qaytadi
    val closeOnPullDown = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 110f) {
                        pulled = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.goHome()
                    }
                } else if (available.y <= 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                pulled = 0f
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(showBar, vm.drawerGrid) {
                // Istalgan joydan pastga surish -> bosh ekran (ro'yxat eng tepada bo'lsa yoki tepa qismdan boshlansa).
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // Harflar paneli (o'ng chet) o'z surishi uchun band
                    if (showBar && down.position.x > size.width - 44.dp.toPx()) return@awaitEachGesture
                    val atTop = if (vm.drawerGrid) {
                        gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                    } else {
                        listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                    }
                    val fromTopArea = down.position.y < 180.dp.toPx()
                    if (!atTop && !fromTopArea) return@awaitEachGesture
                    val threshold = maxOf(56.dp.toPx(), viewConfiguration.touchSlop * 2f)
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        val dy = c.position.y - down.position.y
                        val dx = abs(c.position.x - down.position.x)
                        if (dy > threshold && dy > dx * 1.2f) {
                            c.consume()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.goHome()
                            break
                        }
                        if (dy < -threshold || dx > threshold * 1.5f) break
                    }
                }
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = if (showBar) 32.dp else 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            TextField(
                value = vm.query,
                onValueChange = { vm.query = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text("Ilova qidirish…", color = Gray) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White.copy(alpha = 0.10f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Color.White,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                // Enter bosilsa birinchi natija darhol ochiladi
                keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let { vm.open(it) } }),
            )
            Spacer(Modifier.height(8.dp))
            if (vm.drawerGrid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(vm.gridColumns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    if (top.isNotEmpty()) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, key = "top_apps") {
                            TopAppsRow(top, vm)
                        }
                    }
                    gridItems(results, key = { it.key }, contentType = { "app" }) { app ->
                        AppCell(
                            app = app,
                            mono = vm.monochrome,
                            locked = app.packageName in vm.locked,
                            onClick = { vm.open(app) },
                            onLongClick = { vm.menuApp = app },
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    if (top.isNotEmpty()) {
                        item(key = "top_apps") { TopAppsRow(top, vm) }
                    }
                    items(rows, key = { if (it is AppEntry) it.key else "header_" + it }, contentType = { if (it is AppEntry) "app" else "header" }) { row ->
                        if (row is AppEntry) {
                            AppRow(
                                app = row,
                                showIcon = vm.showIcons,
                                mono = vm.monochrome,
                                lockedSet = vm.locked,
                                onClick = { vm.open(row) },
                                onLongClick = { vm.menuApp = row },
                            )
                        } else {
                            SectionHeader(row.toString())
                        }
                    }
                }
            }
        }

        if (showBar) {
            AlphabetBar(
                letters = letters,
                current = currentLetter,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
            ) { letter ->
                scope.launch {
                    if (vm.drawerGrid) {
                        gridState.scrollToItem(results.indexOfFirst { sectionOf(it.label) == letter }.coerceAtLeast(0) + (if (top.isNotEmpty()) 1 else 0))
                    } else {
                        listState.scrollToItem(rows.indexOf(letter).coerceAtLeast(0) + (if (top.isNotEmpty()) 1 else 0))
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAppsRow(top: List<AppEntry>, vm: LauncherViewModel) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
        Text(
            "KO'P ISHLATILGAN",
            color = Gray, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
        )
        GlassCard {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                top.forEach { app ->
                    Box(Modifier.weight(1f)) {
                        AppCell(
                            app = app,
                            mono = vm.monochrome,
                            locked = app.packageName in vm.locked,
                            onClick = { vm.open(app) },
                            onLongClick = { vm.menuApp = app },
                        )
                    }
                }
                repeat(4 - top.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppCell(
    app: AppEntry,
    mono: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    ring: Boolean = true,
    iconSize: Int = 52,
    labelSize: Int = 12,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { val sc = if (pressed.value) 0.92f else 1f; scaleX = sc; scaleY = sc }
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ringShape = RoundedCornerShape(16.dp)
        Image(
            bitmap = app.icon,
            contentDescription = null,
            modifier = Modifier
                .size(iconSize.dp)
                .then(
                    if (ring) Modifier
                        .border(BorderStroke(1.5.dp, Color.White), ringShape)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(13.dp))
                    else Modifier
                ),
            colorFilter = if (mono && !app.customIcon) MonoFilter else null,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                app.label,
                color = Color.White,
                fontSize = labelSize.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (locked) {
                Spacer(Modifier.width(4.dp))
                LockBadge()
            }
        }
    }
}

private fun sectionOf(label: String): Char {
    val c = label.firstOrNull()?.uppercaseChar()
    return if (c != null && c.isLetter()) c else '#'
}

@Composable
private fun SectionHeader(letter: String) {
    Text(
        letter,
        color = Gray,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 2.dp),
    )
}

/** O'ng chetdagi A–Z tezkor o'tish paneli (bosish yoki sudrash). */
@Composable
private fun AlphabetBar(letters: List<Char>, current: Char?, modifier: Modifier = Modifier, onLetter: (Char) -> Unit) {
    val haptic = LocalHapticFeedback.current
    var last by remember { mutableStateOf<Char?>(null) }
    var active by remember { mutableStateOf(false) }

    val pick: (Float, Int) -> Unit = { y, height ->
        if (letters.isNotEmpty() && height > 0) {
            val i = ((y / height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
            val c = letters[i]
            if (c != last) {
                last = c
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onLetter(c)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxHeight(0.72f)
            .width(22.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .pointerInput(letters) {
                detectTapGestures(onTap = { pick(it.y, size.height); last = null })
            }
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { active = true; pick(it.y, size.height) },
                    onDragEnd = { active = false; last = null },
                    onDragCancel = { active = false; last = null },
                    onVerticalDrag = { change, _ -> pick(change.position.y, size.height) },
                )
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { c ->
            val on = c == current
            Text(
                c.toString(),
                color = if (on) Color.White else Color.White.copy(alpha = 0.38f),
                fontSize = if (on) 12.sp else 10.sp,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/*  SETTINGS                                                           */
/* ------------------------------------------------------------------ */
@Composable
private fun SettingsScreen(vm: LauncherViewModel) {
    var lockPicker by remember { mutableStateOf(false) }
    if (lockPicker) LockPickerDialog(vm) { lockPicker = false }
    // Soat yoki vidjet yoqilganda qayerga qo'shilishini so'raydi ("clock" yoki vidjet id si)
    var pendingAdd by remember { mutableStateOf<String?>(null) }
    pendingAdd?.let { id ->
        val name = if (id == "clock") "Soat" else ALL_WIDGETS.firstOrNull { it.id == id }?.title ?: id
        AlertDialog(
            onDismissRequest = { pendingAdd = null },
            containerColor = Color(0xFF0D0D0D),
            title = { Text("\"$name\" qayerga qo'shilsin?", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                Column {
                    listOf("Tepada", "O'rtada", "Pastda").forEachIndexed { i, label ->
                        Text(
                            label,
                            color = Color.White,
                            fontSize = 17.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    vm.updateClockPos(i)
                                    if (id == "clock") vm.updateShowClock(true) else vm.toggleWidget(id, true)
                                    pendingAdd = null
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (id != "clock") {
                        Text(
                            "Bosh sahifaga (erkin joylash)",
                            color = Color.Black,
                            fontSize = 17.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable {
                                    vm.placeWidget(id)
                                    pendingAdd = null
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        "Tepada / O'rtada / Pastda: soat bilan bitta guruh bo'lib turadi. \"Bosh sahifaga\": vidjetni bosib turib xohlagan qator va sahifaga sudrab qo'yasiz, tepaga chiqarib tashlasangiz olib tashlanadi.",
                        color = Gray, fontSize = 12.sp,
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingAdd = null }) { Text("Bekor qilish", color = LightGray) } },
        )
    }
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            "‹  Orqaga",
            color = LightGray,
            fontSize = 15.sp,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { vm.goHome() }.padding(8.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("Sozlamalar", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text("Dark wTheme", color = Gray, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))

        SettingsSection("Vidjetlar")
        GlassCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    "Vidjetni bosib turing: ✕ belgisi chiqadi (olib tashlash). Bosib turib sudrasangiz tepaga, pastga yoki boshqa sahifaga ko'chadi. Vidjetlar bir-birining ustiga chiqmaydi.",
                    color = Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                )
                SettingSwitch("Soat", "O'chirsangiz soat bosh ekrandan butunlay yo'qoladi", vm.showClock) {
                    if (it) pendingAdd = "clock" else vm.updateShowClock(false)
                }
                ALL_WIDGETS.forEach { w ->
                    SettingSwitch(w.title, w.desc, w.id in vm.widgets) {
                        if (it) vm.placeWidget(w.id) else vm.toggleWidget(w.id, false)
                    }
                }
            }
        }

        SettingsSection("Fon")
        GlassCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ChoiceRow(
                    "Fon manbai",
                    listOf("Ichki rasm", "Tizim fon rasmi"),
                    vm.bgMode,
                    vm::updateBgMode,
                )
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text("Fon qoraytirish", color = Color.White, fontSize = 17.sp)
                    Text("Matn o'qilishi qiyin bo'lsa oshiring", color = Gray, fontSize = 13.sp)
                    Slider(
                        value = vm.dim,
                        onValueChange = vm::updateDim,
                        valueRange = 0f..0.7f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                        ),
                    )
                }
                SettingsLink("Oy va ko'l rasmini fon qilib o'rnatish", "Tizim fon rasmi sifatida (ilova ochilish animatsiyasi silliq bo'ladi)") {
                    vm.applyMoonWallpaper()
                }
            }
        }

        SettingsSection("Bosh ekran")
        GlassCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (vm.showClock) {
                    ChoiceRow("Soat joylashuvi", listOf("Tepada", "O'rtada", "Pastda"), vm.clockPos, vm::updateClockPos)
                    Text(
                        "Soatni bosib turib yuqoriga/pastga surish mumkin. Vidjetlar alohida: ularni bosib turib istalgan joyga ko'chirasiz.",
                        color = Gray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp),
                    )
                } else {
                    Text(
                        "Soat va vidjetlar o'chiq. Ularni tepadagi \"Vidjetlar\" bo'limidan yoqing.",
                        color = Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
                if (vm.showClock) {
                    ClockStylePicker(vm.clockStyle, vm::updateClockStyle)
                    SettingSwitch("24 soatlik format", "O'chirilsa 12 soatlik (AM/PM siz)", vm.clock24, vm::updateClock24)
                }
            }
        }

        SettingsSection("Ilovalar")
        GlassCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SettingSwitch("Katak ko'rinish", "Ilovalar ro'yxati katak ko'rinishda", vm.drawerGrid, vm::updateDrawerGrid)
                if (vm.drawerGrid) {
                    ChoiceRow("Ustunlar soni", listOf("3", "4", "5"), vm.gridColumns - 3) { vm.updateGridColumns(it + 3) }
                }
                SettingSwitch("Ikonkalarni ko'rsatish", "Ro'yxat ko'rinishida o'chirilsa faqat matn ko'rinadi", vm.showIcons, vm::updateShowIcons)
                SettingSwitch("Monoxrom ikonkalar", "Barcha ikonkalar qora-oq", vm.monochrome, vm::updateMonochrome)
                SettingSwitch("Klaviaturani avtomatik ochish", "Ilovalar ochilganda qidiruv faol bo'ladi", vm.autoKeyboard, vm::updateAutoKeyboard)
            }
        }

        SettingsSection("Suzuvchi pufakchalar")
        GlassCard {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(
                    "Ilovani bosib turing → \"Suzuvchi pufakcha qilish\". Bir vaqtda 15 tagacha. Qo'yib yuborsangiz eng yaqin ekran chetiga yopishadi va yo'qolib ketmaydi. Pastdagi ✕ ga tashlasangiz yopiladi.",
                    color = Gray, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                )
                SettingsLink("Ruxsat berish", "\"Boshqa ilovalar ustida ko'rsatish\"") { vm.openOverlayPermission() }
                SettingsLink("Barcha pufakchalarni yopish", "Ekrandagi hamma pufakchalar olib tashlanadi") { vm.closeAllBubbles() }
            }
        }

        SettingsSection("Maxfiylik")
        GlassCard {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                SettingsLink("Yashirin ilovalar", "Yashirilgan ilovalarni ko'rish va boshqarish") {
                    vm.requireAuth("Yashirin ilovalar") { vm.screen = Screen.HIDDEN }
                }
                SettingSwitch("Sozlamalarni parol bilan himoyalash", "Sozlamalar PIN yoki grafik chizma bilan ochiladi", vm.lockSettings, vm::updateLockSettings)
                SettingsLink("Ilovalarni qulflash", "Tanlangan ilovalar PIN yoki grafik chizma bilan ochiladi") { lockPicker = true }
                SettingsLink("Xavfsizlik", "PIN kod yoki grafik chizma o'rnatish") { vm.screen = Screen.SECURITY }
            }
        }

        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { vm.openDefaultLauncherSettings() }) {
            Text("Asosiy launcher qilib belgilash", color = Color.White)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        title.uppercase(),
        color = Gray,
        fontSize = 12.sp,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.padding(vertical = 10.dp)) {
        Text(title, color = Color.White, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, name ->
                val sel = i == selected
                Text(
                    name,
                    color = if (sel) Color.Black else Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) Color.White else Color.White.copy(alpha = 0.10f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp)
            Text(subtitle, color = Gray, fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                checkedBorderColor = Color.White,
                uncheckedThumbColor = Gray,
                uncheckedTrackColor = Color(0xFF1A1A1A),
                uncheckedBorderColor = Gray,
            ),
        )
    }
}

/* ------------------------------------------------------------------ */
/*  Ilova qatori + uzoq bosish menyusi                                  */
/* ------------------------------------------------------------------ */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    showIcon: Boolean,
    mono: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    lockedSet: Set<String> = emptySet(),
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { val sc = if (pressed.value) 0.96f else 1f; scaleX = sc; scaleY = sc }
            .clip(RoundedCornerShape(16.dp))
            .drawBehind { if (pressed.value) drawRect(Color.White.copy(alpha = 0.10f)) }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showIcon) {
            Image(
                bitmap = app.icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                colorFilter = if (mono && !app.customIcon) MonoFilter else null,
            )
            Spacer(Modifier.width(16.dp))
        }
        Text(
            app.label,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (app.packageName in lockedSet) {
            Spacer(Modifier.width(10.dp))
            LockBadge()
        }
    }
}

@Composable
private fun AppMenu(vm: LauncherViewModel) {
    val app = vm.menuApp ?: return
    val pkg = app.packageName
    val isFav = pkg in vm.favorites
    val isHidden = pkg in vm.hidden
    val isLocked = pkg in vm.locked

    AlertDialog(
        onDismissRequest = { vm.menuApp = null },
        containerColor = Color(0xFF0D0D0D),
        title = { Text(app.label, color = Color.White, fontWeight = FontWeight.Light) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MenuItem(if (isFav) "Bosh ekrandan olib tashlash" else "Bosh ekranga chiqarish") {
                    vm.toggleFavorite(pkg); vm.menuApp = null
                }
                MenuItem(if (vm.isBubble(pkg)) "Suzuvchi pufakchadan olib tashlash" else "Suzuvchi pufakcha qilish") {
                    vm.toggleBubble(app); vm.menuApp = null
                }
                MenuItem("Ikonka va nomni o'zgartirish") { vm.editApp = app; vm.menuApp = null }
                if (isHidden) {
                    MenuItem("Yashirinlikdan chiqarish") { vm.unhide(pkg); vm.menuApp = null }
                }
                MenuItem("Ilova haqida") { vm.openAppInfo(app); vm.menuApp = null }
                MenuItem("O'chirish") { vm.uninstall(app); vm.menuApp = null }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.menuApp = null }) { Text("Yopish", color = LightGray) }
        },
    )
}

@Composable
private fun MenuItem(text: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Text(
        text,
        color = Color.White,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 12.dp, horizontal = 8.dp),
    )
}


@Composable
private fun ClockStylePicker(selected: Int, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val names = listOf("Qulf ekrani", "Gorizontal", "Analog")
    @Composable
    fun Chip(i: Int) {
        val sel = i == selected
        Text(
            names[i],
            color = if (sel) Color.Black else Color.White,
            fontSize = 14.sp,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (sel) Color.White else Color.White.copy(alpha = 0.10f))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(i)
                }
                .padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
    Column(Modifier.padding(vertical = 10.dp)) {
        Text("Soat uslubi", color = Color.White, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        // Sig'masligi uchun "Analog" ikkinchi qatorga tushadi
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(0)
            Chip(1)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(2)
        }
    }
}


@Composable
private fun LockPickerDialog(vm: LauncherViewModel, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Color(0xFF0D0D0D),
        title = { Text("Qaysi ilovalar qulflansin?", color = Color.White, fontWeight = FontWeight.Light) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().height(380.dp)) {
                items(vm.apps, key = { it.key }) { app ->
                    val isLocked = app.packageName in vm.locked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                // Qulfni olish PIN so'raydi: oyna yopilib, PIN oynasi ko'rinadi
                                if (isLocked || !vm.hasCredential) onClose()
                                vm.toggleLock(app)
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp),
                            colorFilter = if (vm.monochrome && !app.customIcon) MonoFilter else null,
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            app.label,
                            color = Color.White,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isLocked) LockBadge()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tayyor", color = Color.White) } },
    )
}

@Composable
private fun HidePickerDialog(vm: LauncherViewModel, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Color(0xFF0D0D0D),
        title = { Text("Qaysi ilovani yashirasiz?", color = Color.White, fontWeight = FontWeight.Light) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().height(380.dp)) {
                items(vm.apps, key = { it.key }) { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.hide(app.packageName) }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp),
                            colorFilter = if (vm.monochrome && !app.customIcon) MonoFilter else null,
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(app.label, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tayyor", color = Color.White) } },
    )
}

@Composable
private fun HiddenScreen(vm: LauncherViewModel) {
    var picker by remember { mutableStateOf(false) }
    if (picker) HidePickerDialog(vm) { picker = false }
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        BackHeader { vm.screen = Screen.SETTINGS }
        Text(
            "Yashirin ilovalar",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )
        Text(
            "Ilovani bosib turing → yashirinlikdan chiqarish",
            color = Gray,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
        )
        Text(
            "+  Ilova yashirish",
            color = Color.Black,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(start = 8.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .clickable { picker = true }
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )
        if (vm.hiddenApps.isEmpty()) {
            Text(
                "Hozircha yashirin ilova yo'q.\n\"Ilova yashirish\" tugmasini bosing.",
                color = LightGray,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 8.dp, top = 24.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            items(vm.hiddenApps, key = { it.key }) { app ->
                AppRow(
                    app = app,
                    showIcon = vm.showIcons,
                    mono = vm.monochrome,
                    lockedSet = vm.locked,
                    onClick = { vm.open(app) },
                    onLongClick = { vm.menuApp = app },
                )
            }
        }
    }
}

@Composable
private fun SettingsLink(title: String, subtitle: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp)
            Text(subtitle, color = Gray, fontSize = 13.sp)
        }
        Text("›", color = LightGray, fontSize = 24.sp)
    }
}

/** Qulflangan ilova belgisi: kichik qulf. */
@Composable
private fun LockBadge() {
    Canvas(Modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        val c = Color(0xFFB0B0B0)
        drawRoundRect(
            color = c,
            topLeft = Offset(0f, h * 0.45f),
            size = Size(w, h * 0.55f),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        drawArc(
            color = c,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.2f, 0f),
            size = Size(w * 0.6f, h * 0.8f),
            style = Stroke(1.6.dp.toPx()),
        )
    }
}
