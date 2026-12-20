package com.darkwtheme.launcher

import android.app.Activity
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
        // O'qilishni yaxshilovchi yengil qora qatlam
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = (scrim + 0.20f).coerceAtMost(1f)),
                    0.45f to Color.Black.copy(alpha = scrim),
                    1f to Color.Black.copy(alpha = (scrim + 0.40f).coerceAtMost(1f)),
                )
            )
        )

        AnimatedContent(
            targetState = vm.screen,
            transitionSpec = {
                (fadeIn(tween(280)) + androidx.compose.animation.scaleIn(tween(280), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(180)) + androidx.compose.animation.scaleOut(tween(180), targetScale = 1.03f))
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
@Composable
private fun HomeScreen(vm: LauncherViewModel) {
    val haptic = LocalHapticFeedback.current
    val favApps = remember(vm.apps, vm.favorites) {
        vm.favorites.mapNotNull { pkg -> vm.apps.firstOrNull { it.packageName == pkg } }
    }
    var clockDown by remember { mutableStateOf(false) }
    // Soat o'chirilgan bo'lsa, joylashuv ahamiyatsiz: sevimlilar pastda turadi
    val pos = if (vm.showClock) vm.clockPos else 0

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rootH = constraints.maxHeight
        val favMaxH = maxHeight * 0.45f

        val clockBlock: @Composable () -> Unit = {
            MovableClock(vm, rootH) { clockDown = it }
        }
        val favBlock: @Composable () -> Unit = { FavoritesCard(vm, favApps, favMaxH) }

        Column(
            modifier = Modifier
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
                    var total = 0f
                    var opened = false
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f; opened = false },
                        onDragEnd = { total = 0f; opened = false },
                        onDragCancel = { total = 0f; opened = false },
                        onVerticalDrag = { change, dy ->
                            total += dy
                            if (!opened && total < -70f) {
                                opened = true
                                change.consume()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.screen = Screen.DRAWER
                            }
                        },
                    )
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            when (pos) {
                0 -> {
                    if (vm.showClock) clockBlock()
                    Spacer(Modifier.weight(1f))
                    favBlock()
                }
                1 -> {
                    Spacer(Modifier.weight(1f))
                    clockBlock()
                    Spacer(Modifier.weight(1f))
                    favBlock()
                }
                else -> {
                    // Soat pastga ko'chirilgan: tepadagi joy bo'shaydi va sevimlilar shu yerga o'tadi
                    favBlock()
                    Spacer(Modifier.weight(1f))
                    clockBlock()
                }
            }

            Spacer(Modifier.height(16.dp))
            SearchPill(vm)
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Soat: bosib turib yuqoriga/pastga sudralsa, eng yaqin joyga (tepa / o'rta / past) o'tadi. */
@Composable
private fun MovableClock(vm: LauncherViewModel, rootH: Int, onPressed: (Boolean) -> Unit) {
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
                        offset = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.updateClockPos(idx)
                    },
                    onDragCancel = { dragging = false; offset = 0f },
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
        HomeClock(vm.clockStyle, vm.clock24)
    }
}

@Composable
private fun FavoritesCard(vm: LauncherViewModel, favApps: List<AppEntry>, maxH: androidx.compose.ui.unit.Dp) {
    if (favApps.isEmpty()) {
        GlassCard {
            Text(
                "Bosh ekran bo'sh.\nIlovalar ro'yxatida ilovani bosib turing → Bosh ekranga chiqarish.",
                color = LightGray,
                fontSize = 13.sp,
                modifier = Modifier.padding(16.dp),
            )
        }
    } else {
        // Oddiy telefondagidek: yonma-yon, har qatorda 5 tagacha, ikonka tagida nom
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxH)
                .verticalScroll(rememberScrollState())
        ) {
            favApps.chunked(5).forEach { rowApps ->
                Row(Modifier.fillMaxWidth()) {
                    rowApps.forEach { app ->
                        Box(Modifier.weight(1f)) {
                            AppCell(
                                app = app,
                                mono = vm.monochrome,
                                locked = app.packageName in vm.locked,
                                ring = true,
                                iconSize = 50,
                                labelSize = 11,
                                onClick = { vm.open(app) },
                                onLongClick = { vm.menuApp = app },
                            )
                        }
                    }
                    repeat(5 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Qidiruv "tabletka"si: bosilsa ilovalar ro'yxati ochiladi. */
@Composable
private fun SearchPill(vm: LauncherViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { vm.screen = Screen.DRAWER }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Ilovalar va qidiruv", color = LightGray, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("⌃", color = LightGray, fontSize = 18.sp)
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
            .nestedScroll(closeOnPullDown)
            // Qidiruv maydoni va bo'sh joylarda tepadan pastga surish
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { total = 0f },
                    onDragCancel = { total = 0f },
                    onVerticalDrag = { _, dy ->
                        total += dy
                        if (total > 110f) {
                            total = 0f
                            vm.goHome()
                        }
                    },
                )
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
                    gridItems(results, key = { it.key }) { app ->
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
                    items(rows, key = { if (it is AppEntry) it.key else "header_" + it }) { row ->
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
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(), label = "cellPress")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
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
        style = TextStyle(shadow = ReadableShadow),
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 2.dp),
    )
}

/** O'ng chetdagi A–Z tezkor o'tish paneli (bosish yoki sudrash). */
@Composable
private fun AlphabetBar(letters: List<Char>, modifier: Modifier = Modifier, onLetter: (Char) -> Unit) {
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
            Text(
                c.toString(),
                color = LightGray,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(shadow = ReadableShadow),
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
                SettingSwitch("Soatni ko'rsatish", "Bosh ekrandagi soat va sana", vm.showClock, vm::updateShowClock)
                if (vm.showClock) {
                    ChoiceRow("Soat joylashuvi", listOf("Tepada", "O'rtada", "Pastda"), vm.clockPos, vm::updateClockPos)
                    Text(
                        "Yoki soatni bosib turib yuqoriga/pastga suring. Soat ko'chirilganda eski joyi bo'shaydi va sevimli ilovalar shu yerga o'tishi mumkin.",
                        color = Gray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp),
                    )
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
                    "Ilovani bosib turing → \"Suzuvchi pufakcha qilish\". Bir vaqtda 5 tagacha. Chekkaga tortsangiz kichrayadi, yanada chekkaga tortsangiz xira va kichik bo'lib ekran chetiga yopishadi. Pastdagi ✕ ga tashlasangiz yopiladi.",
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
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(), label = "press")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) Color.White.copy(alpha = 0.10f) else Color.Transparent)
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
            style = TextStyle(shadow = ReadableShadow),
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
    Column(Modifier.padding(vertical = 10.dp)) {
        Text("Soat uslubi", color = Color.White, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Qulf ekrani", "Gorizontal", "Analog").forEachIndexed { i, name ->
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
