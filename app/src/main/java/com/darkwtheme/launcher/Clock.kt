package com.darkwtheme.launcher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val SoftShadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 4f), 24f)
private val DateShadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 12f)

/** style: 0 = Qulf ekrani (stack), 1 = Gorizontal, 2 = Analog */
@Composable
fun HomeClock(style: Int, is24: Boolean) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }
    val uz = remember { Locale.forLanguageTag("uz") }
    val hh = remember(now.hour, is24) {
        now.format(DateTimeFormatter.ofPattern(if (is24) "HH" else "hh", Locale.US))
    }
    val mm = remember(now.minute) { String.format(Locale.US, "%02d", now.minute) }
    val date = remember(now.toLocalDate()) {
        now.format(DateTimeFormatter.ofPattern("EEEE  ·  d MMMM", uz)).uppercase(uz)
    }

    when (style) {
        1 -> HorizontalClock(hh, mm, date)
        2 -> AnalogClock(now, date)
        else -> StackedClock(hh, mm, date)
    }
}

@Composable
private fun DateLine(date: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text13(date)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(32.dp).height(1.dp).background(Color.White.copy(alpha = 0.45f)))
    }
}

@Composable
private fun Text13(text: String) {
    androidx.compose.material3.Text(
        text,
        color = LightGray,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 3.sp,
        style = TextStyle(shadow = DateShadow),
    )
}

/* ---------- 1) Qulf ekrani uslubi: katta, qavatma-qavat raqamlar ---------- */
@Composable
private fun StackedClock(hh: String, mm: String, date: String) {
    val hoursStyle = TextStyle(
        brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE6E6E6))),
        fontSize = 124.sp,
        lineHeight = 108.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-3).sp,
        shadow = SoftShadow,
    )
    val minutesStyle = hoursStyle.copy(
        brush = Brush.verticalGradient(listOf(Color(0xFFD2D2D2), Color(0xFF7E7E7E))),
    )
    Column(Modifier.padding(start = 12.dp, top = 8.dp)) {
        DateLine(date)
        Spacer(Modifier.height(10.dp))
        BasicText(hh, style = hoursStyle)
        BasicText(mm, modifier = Modifier.offset(y = (-16).dp), style = minutesStyle)
    }
}

/* ---------- 2) Gorizontal: yonib-o'chib turuvchi ikki nuqta ---------- */
@Composable
private fun HorizontalClock(hh: String, mm: String, date: String) {
    val style = TextStyle(
        brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFB8B8B8))),
        fontSize = 88.sp,
        fontWeight = FontWeight.ExtraLight,
        letterSpacing = 1.sp,
        shadow = SoftShadow,
    )
    val transition = rememberInfiniteTransition(label = "colon")
    val colonAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse),
        label = "colonAlpha",
    )
    Column(Modifier.padding(start = 12.dp, top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(hh, style = style)
            BasicText(
                ":",
                modifier = Modifier.padding(horizontal = 2.dp).graphicsLayer { alpha = colonAlpha },
                style = style,
            )
            BasicText(mm, style = style)
        }
        Spacer(Modifier.height(2.dp))
        DateLine(date)
    }
}

/* ---------- 3) Analog: minimalist qora-oq siferblat ---------- */
@Composable
private fun AnalogClock(now: LocalDateTime, date: String) {
    Column(Modifier.padding(start = 12.dp, top = 12.dp)) {
        Canvas(Modifier.size(180.dp)) {
            val c = center
            val r = size.minDimension / 2f

            drawCircle(Color.Black.copy(alpha = 0.35f), radius = r)
            drawCircle(Color.White.copy(alpha = 0.40f), radius = r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))

            for (i in 0 until 60) {
                val major = i % 5 == 0
                val a = Math.toRadians(i * 6.0 - 90.0)
                val outer = r - 8.dp.toPx()
                val inner = outer - if (major) 9.dp.toPx() else 3.dp.toPx()
                drawLine(
                    color = if (major) Color.White else Color(0xFF888888),
                    start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                    end = Offset(c.x + (cos(a) * outer).toFloat(), c.y + (sin(a) * outer).toFloat()),
                    strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            fun hand(deg: Float, length: Float, tail: Float, width: Float, color: Color) {
                val a = Math.toRadians((deg - 90f).toDouble())
                val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
                drawLine(
                    color = color,
                    start = Offset(c.x - dx * tail, c.y - dy * tail),
                    end = Offset(c.x + dx * length, c.y + dy * length),
                    strokeWidth = width,
                    cap = StrokeCap.Round,
                )
            }

            val minute = (now.minute + now.second / 60f) * 6f
            val hour = ((now.hour % 12) + now.minute / 60f) * 30f
            hand(hour, r * 0.45f, 0f, 4.dp.toPx(), Color.White)
            hand(minute, r * 0.70f, 0f, 2.5.dp.toPx(), Color.White)
            hand(now.second * 6f, r * 0.78f, 12.dp.toPx(), 1.dp.toPx(), Color(0xFFB0B0B0))

            drawCircle(Color.White, radius = 4.5.dp.toPx(), center = c)
            drawCircle(Color.Black, radius = 1.8.dp.toPx(), center = c)
        }
        Spacer(Modifier.height(14.dp))
        DateLine(date)
    }
}
