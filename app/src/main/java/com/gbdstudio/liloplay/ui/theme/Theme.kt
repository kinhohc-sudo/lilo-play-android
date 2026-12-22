package com.gbdstudio.liloplay.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LiloColors = lightColorScheme(
    primary = Color(0xFF8A4B12),
    onPrimary = Color.White,
    secondary = Color(0xFF52604A),
    background = Color(0xFFF7F4EF),
    surface = Color.White
)

@Composable
fun LiloPlayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiloColors,
        content = content
    )
}
