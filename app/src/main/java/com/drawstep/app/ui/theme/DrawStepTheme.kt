package com.drawstep.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val InkBackground = Color(0xFF171522)
val SurfaceDark = Color(0xFF211E30)
val SurfaceElevated = Color(0xFF2B273F)
val VioletPrimary = Color(0xFF8067F5)
val CyanAccent = Color(0xFF4CD6FF)
val TextMuted = Color(0xFFA7A2BE)

@Composable
fun DrawStepTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = VioletPrimary,
            secondary = CyanAccent,
            background = InkBackground,
            surface = SurfaceDark,
            surfaceVariant = SurfaceElevated,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}
