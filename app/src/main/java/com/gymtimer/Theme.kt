package com.gymtimer

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Lime = Color(0xFFC8FF00)
val Ink = Color(0xFF101114)
val CardGrey = Color(0xFF24272D)
val Muted = Color(0xFF8A8F98)
val RunningFill = Color(0xFF16181C)

@Composable
fun GymTimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lime,
            onPrimary = Ink,
            background = Ink,
            onBackground = Color.White,
            surface = Ink,
            onSurface = Color.White,
            surfaceVariant = CardGrey,
            onSurfaceVariant = Muted,
        ),
        content = content,
    )
}
