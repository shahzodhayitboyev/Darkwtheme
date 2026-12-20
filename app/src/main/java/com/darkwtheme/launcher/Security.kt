package com.darkwtheme.launcher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val SecShadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 12f)

/* ------------------------------------------------------------------ */
/*  Kichik umumiy elementlar                                           */
/* ------------------------------------------------------------------ */
@Composable
fun BackHeader(onClick: () -> Unit) {
    Text(
        "‹  Orqaga",
        color = LightGray,
        fontSize = 15.sp,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(8.dp),
    )
}

@Composable
fun ChipRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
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

@Composable
private fun ActionButton(text: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Text(
        text,
        color = Color.White,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 15.dp),
    )
}

@Composable
private fun Shake(tick: Int, content: @Composable () -> Unit) {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            repeat(3) {
                offset.animateTo(14f, tween(45))
                offset.animateTo(-14f, tween(45))
            }
            offset.animateTo(0f, tween(45))
        }
    }
    Box(Modifier.graphicsLayer { translationX = offset.value }) { content() }
}

/* ------------------------------------------------------------------ */
/*  PIN klaviatura                                                     */
/* ------------------------------------------------------------------ */
@Composable
fun PinPad(
    minLen: Int = 4,
    maxLen: Int = 8,
    resetKey: Any = 0,
    onSubmit: (String) -> Unit,
) {
    var pin by remember(resetKey) { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(20.dp),
        ) {
            repeat(maxOf(4, pin.length)) { i ->
                val filled = i < pin.length
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (filled) Color.White else Color.Transparent)
                        .border(1.dp, if (filled) Color.White else Gray, CircleShape)
                )
            }
        }
        Spacer(Modifier.height(28.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("←", "0", "OK"),
        )
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { key ->
                    KeyButton(key, enabled = key != "OK" || pin.length >= minLen) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (key) {
                            "←" -> pin = pin.dropLast(1)
                            "OK" -> {
                                val entered = pin
                                pin = ""
                                onSubmit(entered)
                            }
                            else -> if (pin.length < maxLen) pin += key
                        }
                        Unit
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun KeyButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val isOk = label == "OK"
    val bg = when {
        isOk && enabled -> Color.White
        pressed -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.07f)
    }
    val fg = if (isOk && enabled) Color.Black else Color.White.copy(alpha = if (enabled) 1f else 0.35f)

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            fontSize = if (label.length > 1) 18.sp else 26.sp,
            fontWeight = FontWeight.Light,
        )
    }
}

/* ------------------------------------------------------------------ */
/*  Grafik chizma (3x3)                                                */
/* ------------------------------------------------------------------ */
private fun nodeCenter(i: Int, w: Float, h: Float): Offset =
    Offset(w * ((i % 3) * 2 + 1) / 6f, h * ((i / 3) * 2 + 1) / 6f)

@Composable
fun PatternPad(
    modifier: Modifier = Modifier.size(280.dp),
    minNodes: Int = 4,
    onTooShort: () -> Unit = {},
    onComplete: (List<Int>) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val completeCb by rememberUpdatedState(onComplete)
    val tooShortCb by rememberUpdatedState(onTooShort)
    var path by remember { mutableStateOf(listOf<Int>()) }
    var finger by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier.pointerInput(Unit) {
            val w = size.width.toFloat()
            val h = size.height.toFloat()

            fun hit(p: Offset): Int? {
                for (i in 0..8) {
                    if ((nodeCenter(i, w, h) - p).getDistance() < w / 6f * 0.75f) return i
                }
                return null
            }

            fun add(i: Int) {
                if (i in path) return
                val last = path.lastOrNull()
                val extra = mutableListOf<Int>()
                if (last != null) {
                    val dr = abs(last / 3 - i / 3)
                    val dc = abs(last % 3 - i % 3)
                    // Oraliq nuqtani avtomatik qo'shish (masalan 0 → 2 orqali 1)
                    if ((dr == 0 || dr == 2) && (dc == 0 || dc == 2) && dr + dc > 0) {
                        val mid = (last + i) / 2
                        if (mid !in path) extra.add(mid)
                    }
                }
                extra.add(i)
                path = path + extra
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }

            fun finish() {
                val result = path
                path = emptyList()
                finger = null
                if (result.size >= minNodes) completeCb(result)
                else if (result.isNotEmpty()) tooShortCb()
            }

            detectDragGestures(
                onDragStart = { p ->
                    finger = p
                    hit(p)?.let { add(it) }
                },
                onDrag = { change, _ ->
                    change.consume()
                    finger = change.position
                    hit(change.position)?.let { add(it) }
                },
                onDragEnd = { finish() },
                onDragCancel = {
                    path = emptyList()
                    finger = null
                },
            )
        }
    ) {
        val w = size.width
        val h = size.height
        val nodeR = 7.dp.toPx()
        val ringR = 26.dp.toPx()

        for (k in 0 until path.size - 1) {
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = nodeCenter(path[k], w, h),
                end = nodeCenter(path[k + 1], w, h),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        val f = finger
        if (f != null && path.isNotEmpty()) {
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = nodeCenter(path.last(), w, h),
                end = f,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        for (i in 0..8) {
            val c = nodeCenter(i, w, h)
            if (i in path) {
                drawCircle(Color.White.copy(alpha = 0.16f), radius = ringR, center = c)
                drawCircle(Color.White, radius = nodeR, center = c)
            } else {
                drawCircle(Color(0xFF888888), radius = nodeR * 0.6f, center = c)
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/*  Autentifikatsiya oynasi (ilovani ochish / yashirin bo'lim)          */
/* ------------------------------------------------------------------ */
@Composable
fun AuthOverlay(vm: LauncherViewModel) {
    val request = vm.auth ?: return
    val isPin = vm.credentialType == CredType.PIN

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.95f))
            .pointerInput(Unit) { detectTapGestures { } }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            Text(
                request.title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Light,
                style = TextStyle(shadow = SecShadow),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                vm.authError ?: if (isPin) "PIN kodni kiriting" else "Grafik chizmani chizing",
                color = if (vm.authError != null) Color.White else LightGray,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(32.dp))

            Shake(vm.authErrorTick) {
                if (isPin) {
                    PinPad(resetKey = vm.authErrorTick) { vm.submitAuth(it) }
                } else {
                    PatternPad(onComplete = { vm.submitAuth(it.joinToString("-")) })
                }
            }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { vm.auth = null }) {
                Text("Bekor qilish", color = LightGray)
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/*  Xavfsizlik ekrani: PIN / grafik chizmani o'rnatish                  */
/* ------------------------------------------------------------------ */
@Composable
fun SecurityScreen(vm: LauncherViewModel) {
    var setup by remember { mutableStateOf<CredType?>(null) }
    DisposableEffect(Unit) { onDispose { vm.notice = null } }

    val start: (CredType) -> Unit = { type ->
        if (vm.hasCredential) {
            vm.requireAuth("Joriy qulfni kiriting") { setup = type }
        } else {
            setup = type
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        BackHeader { if (setup != null) setup = null else vm.screen = Screen.SETTINGS }
        Spacer(Modifier.height(12.dp))
        Text("Xavfsizlik", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text("PIN kod yoki grafik chizma", color = Gray, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))

        vm.notice?.let {
            Text(it, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(bottom = 16.dp))
        }

        val type = setup
        if (type != null) {
            CredentialSetup(
                type = type,
                onDone = { secret ->
                    vm.setCredential(type, secret)
                    setup = null
                },
                onCancel = { setup = null },
            )
        } else {
            val current = vm.credentialType
            Text(
                when (current) {
                    null -> "Qulf o'rnatilmagan"
                    CredType.PIN -> "Joriy qulf: PIN kod"
                    CredType.PATTERN -> "Joriy qulf: grafik chizma"
                },
                color = LightGray,
                fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            ActionButton(if (current == null) "PIN kod o'rnatish" else "PIN kodga o'zgartirish") { start(CredType.PIN) }
            ActionButton(if (current == null) "Grafik chizma o'rnatish" else "Grafik chizmaga o'zgartirish") { start(CredType.PATTERN) }
            if (current != null) {
                ActionButton("Qulfni butunlay o'chirish") {
                    vm.requireAuth("Qulfni o'chirish") { vm.removeCredential() }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Qulf faqat shu launcher orqali ochiladigan ilovalarni himoya qiladi. " +
                    "Bildirishnoma, so'nggi ilovalar yoki boshqa launcher orqali ochilsa, qulf ishlamaydi.",
                color = Gray,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun CredentialSetup(type: CredType, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    val kind = if (type == CredType.PIN) "PIN kod" else "grafik chizma"

    val handle: (String) -> Unit = { secret ->
        val f = first
        if (f == null) {
            first = secret
            message = null
        } else if (f == secret) {
            onDone(secret)
        } else {
            first = null
            message = "Mos kelmadi. Qaytadan boshlang."
            tick++
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (first == null) "Yangi $kind kiriting" else "Tasdiqlash uchun qaytadan kiriting",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Light,
        )
        Spacer(Modifier.height(6.dp))
        val hint = if (type == CredType.PIN) "Kamida 4 ta raqam" else "Kamida 4 ta nuqta"
        Text(message ?: hint, color = LightGray, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        if (type == CredType.PIN) {
            PinPad(resetKey = tick, onSubmit = handle)
        } else {
            PatternPad(
                onTooShort = { message = "Kamida 4 ta nuqtani ulang" },
                onComplete = { handle(it.joinToString("-")) },
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onCancel) { Text("Bekor qilish", color = LightGray) }
    }
}

/* ------------------------------------------------------------------ */
/*  Ikonka va nomni o'zgartirish                                       */
/* ------------------------------------------------------------------ */
@Composable
fun EditAppDialog(vm: LauncherViewModel) {
    val app = vm.editApp
    if (app != null) EditAppContent(vm, app)
}

@Composable
private fun EditAppContent(vm: LauncherViewModel, app: AppEntry) {
    var name by remember(app.packageName) { mutableStateOf(app.label) }
    var mode by remember(app.packageName) { mutableStateOf(vm.iconModeOf(app.packageName)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.setCustomImage(app.packageName, uri)
            mode = 2
        }
    }

    AlertDialog(
        onDismissRequest = { vm.editApp = null },
        containerColor = Color(0xFF0D0D0D),
        title = { Text("Ikonka va nom", color = Color.White, fontWeight = FontWeight.Light) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Ilova nomi", color = Gray) },
                    shape = RoundedCornerShape(16.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.10f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = Color.White,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                )
                Text("Ikonka uslubi", color = LightGray, fontSize = 13.sp)
                ChipRow(listOf("Asl", "Harf", "Rasm"), mode) { mode = it }
                if (mode == 2) {
                    TextButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Galereyadan rasm tanlash", color = Color.White) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.applyCustomization(app.packageName, name, mode)
                vm.editApp = null
            }) { Text("Saqlash", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = { vm.editApp = null }) { Text("Bekor qilish", color = LightGray) }
        },
    )
}
