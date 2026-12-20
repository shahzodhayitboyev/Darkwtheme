package com.darkwtheme.launcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PureBlack = Color(0xFF000000)
val PureWhite = Color(0xFFFFFFFF)
val Gray = Color(0xFF888888)
val LightGray = Color(0xFFB0B0B0)

private val Scheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    secondary = LightGray,
    background = PureBlack,
    onBackground = PureWhite,
    surface = Color(0xFF0A0A0A),
    onSurface = PureWhite,
    surfaceVariant = Color(0xFF151515),
    onSurfaceVariant = LightGray,
    outline = Gray,
)

@Composable
fun DarkWTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Typography(), content = content)
}
