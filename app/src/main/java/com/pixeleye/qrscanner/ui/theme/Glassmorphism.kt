package com.pixeleye.qrscanner.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.glassmorphismBackground(
    darkTheme: Boolean = false,
    alpha: Float = 0.2f,
    cornerRadius: Dp = 24.dp
): Modifier = composed {
    val isDark = darkTheme || isSystemInDarkTheme()
    val bgColor = if (isDark) {
        Color(0xFF15181F).copy(alpha = alpha) // deep dark surface background
    } else {
        Color.White.copy(alpha = alpha) // translucent white background
    }
    this
        .clip(RoundedCornerShape(cornerRadius))
        .background(bgColor)
}

fun Modifier.glowingShadow(
    color: Color = NeonCyan,
    blurRadius: Dp = 16.dp,
    offsetY: Dp = 4.dp
): Modifier = composed {
    this.shadow(
        elevation = blurRadius,
        shape = RoundedCornerShape(24.dp),
        ambientColor = color,
        spotColor = color
    )
}

fun Modifier.neumorphicShadow(
    darkTheme: Boolean = false,
    elevation: Dp = 8.dp,
    cornerRadius: Dp = 24.dp
): Modifier = composed {
    val isDark = darkTheme || isSystemInDarkTheme()
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.7f) else Color(0xFF0F172A).copy(alpha = 0.09f)
    this.shadow(
        elevation = elevation,
        shape = RoundedCornerShape(cornerRadius),
        ambientColor = shadowColor,
        spotColor = shadowColor,
        clip = false
    )
}
