package com.sunloader.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Sun = Color(0xFFFF8A3D)

private val Dark = darkColorScheme(
    primary = Sun, onPrimary = Color(0xFF2B1300),
    background = Color(0xFF14110F), surface = Color(0xFF14110F),
    surfaceVariant = Color(0xFF2A2420), onSurface = Color(0xFFF3EBE4),
)
private val Light = lightColorScheme(
    primary = Color(0xFFC25400), onPrimary = Color.White,
    background = Color(0xFFFFFBF7), surface = Color(0xFFFFFBF7),
    surfaceVariant = Color(0xFFF6E7DB), onSurface = Color(0xFF211A15),
)

@Composable
fun SunLoaderTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
