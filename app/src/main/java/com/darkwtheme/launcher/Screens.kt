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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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

    val scrim by animateFloatAsState(
        targetValue = if (vm.screen == Screen.HOME) 0.20f else 0.70f,
        animationSpec = tween(400),
        label = "scrim",
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(R.drawable.bg_moon_lake),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        // O'qilishni yaxshilovchi yengil qora qatlam
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = (scrim + 0.25f).coerceAtMost(1f)),
                    0.45f to Color.Black.copy(alpha = scrim),
                    1f to Color.Black.copy(alpha = (scrim + 0.45f).coerceAtMost(1f)),
                )
            )
        )

        AnimatedContent(
            targetState = vm.screen,
            transitionSpec = {
                (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 14 }) togetherWith
                    fadeOut(tween(200))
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.screen = Screen.SETTINGS
                })
            }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -100f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.screen = Screen.DRAWER
                        }
                    },
                    onVerticalDrag = { _, dy -> total += dy },
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        if (vm.showClock) HomeClock(vm.clockStyle, vm.clock24)

        Spacer(Modifier.weight(1f))

        if (favApps.isEmpty()) {
            Text(
                "Sevimli ilovalar yo'q.\nIlovalar ro'yxatida ilovani bosib turing → Sevimlilarga qo'shish.",
                color = Gray,
                fontSize = 13.sp,
                style = TextStyle(shadow = ReadableShadow),
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        } else {
            favApps.forEach { app ->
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

        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { vm.screen = Screen.DRAWER },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Ilovalar", color = LightGray, fontSize = 12.sp, style = TextStyle(shadow = ReadableShadow))
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .width(36.dp).height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.55f))
            )
        }
    }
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

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (vm.autoKeyboard) runCatching { focus.requestFocus() } }

    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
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
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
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

        if (showBar) {
            AlphabetBar(
                letters = letters,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
            ) { letter ->
                scope.launch { listState.scrollToItem(rows.indexOf(letter).coerceAtLeast(0)) }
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

        SettingSwitch("Ikonkalarni ko'rsatish", "O'chirilsa faqat matn ko'rinadi", vm.showIcons, vm::setShowIcons)
        SettingSwitch("Monoxrom ikonkalar", "Barcha ikonkalar qora-oq", vm.monochrome, vm::setMonochrome)
        SettingSwitch("Soatni ko'rsatish", "Bosh ekrandagi soat va sana", vm.showClock, vm::setShowClock)
        if (vm.showClock) {
            ClockStylePicker(vm.clockStyle, vm::setClockStyle)
            SettingSwitch("24 soatlik format", "O'chirilsa 12 soatlik (AM/PM siz)", vm.clock24, vm::setClock24)
        }
        SettingSwitch("Klaviaturani avtomatik ochish", "Ilovalar ochilganda qidiruv faol bo'ladi", vm.autoKeyboard, vm::setAutoKeyboard)

        Spacer(Modifier.height(12.dp))
        Text("Maxfiylik", color = Gray, fontSize = 13.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        SettingsLink("Yashirin ilovalar", "Yashirilgan ilovalarni ko'rish va boshqarish") {
            vm.requireAuth("Yashirin ilovalar") { vm.screen = Screen.HIDDEN }
        }
        SettingsLink("Xavfsizlik", "PIN kod yoki grafik chizma o'rnatish") { vm.screen = Screen.SECURITY }

        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { vm.openDefaultLauncherSettings() }) {
            Text("Asosiy launcher qilib belgilash", color = Color.White)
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
                MenuItem(if (isFav) "Sevimlilardan olib tashlash" else "Sevimlilarga qo'shish") {
                    vm.toggleFavorite(pkg); vm.menuApp = null
                }
                MenuItem("Ikonka va nomni o'zgartirish") { vm.editApp = app; vm.menuApp = null }
                MenuItem(if (isHidden) "Yashirinlikdan chiqarish" else "Yashirish") {
                    if (isHidden) vm.unhide(pkg) else vm.hide(pkg)
                    vm.menuApp = null
                }
                MenuItem(if (isLocked) "Qulfni olish" else "Qulflash (PIN / grafik chizma)") {
                    vm.toggleLock(app)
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
private fun HiddenScreen(vm: LauncherViewModel) {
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
        if (vm.hiddenApps.isEmpty()) {
            Text(
                "Hozircha yashirin ilova yo'q.\nIlovani bosib turib, \"Yashirish\" ni tanlang.",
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
