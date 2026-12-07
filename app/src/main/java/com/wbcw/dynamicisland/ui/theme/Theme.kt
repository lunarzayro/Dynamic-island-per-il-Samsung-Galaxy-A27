package com.wbcw.dynamicisland.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** WBCW palette: black, violet and white. */
object Wbcw {
    val Violet = Color(0xFF8E4DFF)
    val VioletLight = Color(0xFFB98CFF)
    val VioletDeep = Color(0xFF2A0F5C)
    val Ink = Color(0xFF000000)
    val InkSurface = Color(0xFF111116)
    val InkSurface2 = Color(0xFF1B1B23)
    val Paper = Color(0xFFF8F5FF)
}

private val Dark = darkColorScheme(
    primary = Wbcw.Violet,
    onPrimary = Color.White,
    secondary = Wbcw.VioletLight,
    background = Wbcw.Ink,
    onBackground = Color.White,
    surface = Wbcw.InkSurface,
    onSurface = Color.White,
    surfaceVariant = Wbcw.InkSurface2,
    onSurfaceVariant = Color(0xFFC9C5D6),
    outline = Color(0xFF3A3A46),
)

private val Light = lightColorScheme(
    primary = Color(0xFF6A2BE0),
    onPrimary = Color.White,
    secondary = Wbcw.Violet,
    background = Wbcw.Paper,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFEFE9FF),
    onSurfaceVariant = Color(0xFF4A4458),
    outline = Color(0xFFD4CBE8),
)

@Composable
fun WbcwTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
