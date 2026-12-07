package com.wbcw.dynamicisland.ui.island

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.wbcw.dynamicisland.data.IslandSettings

/** Colours used inside the island. Like iOS the island is black by default; "auto" follows the system theme. */
@Immutable
data class IslandPalette(
    val bg: Color,
    val fg: Color,
    val fg2: Color,
    val track: Color,
    val chip: Color,
    val border: Color?,
    val accent: Color,
)

object IslandColors {
    val Green = Color(0xFF30D158)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Blue = Color(0xFF0A84FF)
    val Yellow = Color(0xFFFFD60A)
}

fun islandPalette(s: IslandSettings, systemDark: Boolean): IslandPalette {
    val accent = Color(s.accentColor)
    val alpha = (s.opacityPct / 100f).coerceIn(0.2f, 1f)
    val light = s.islandTheme == 1 && !systemDark
    return when {
        light -> IslandPalette(
            bg = Color.White.copy(alpha = alpha), fg = Color.Black, fg2 = Color(0x99000000),
            track = Color(0x26000000), chip = Color(0x14000000), border = Color(0x22000000), accent = accent,
        )
        s.islandTheme == 2 -> IslandPalette(
            bg = Color.Black.copy(alpha = alpha * 0.72f), fg = Color.White, fg2 = Color(0xB3FFFFFF),
            track = Color(0x33FFFFFF), chip = Color(0x26FFFFFF), border = Color(0x2EFFFFFF), accent = accent,
        )
        else -> IslandPalette(
            bg = Color.Black.copy(alpha = alpha), fg = Color.White, fg2 = Color(0x99EBEBF5),
            track = Color(0x33FFFFFF), chip = Color(0x1FFFFFFF), border = null, accent = accent,
        )
    }
}

/**
 * Spring used for every size / shape morph.
 * Speed scales stiffness quadratically so the perceived duration scales linearly with the slider.
 */
fun <T> islandSpring(s: IslandSettings): SpringSpec<T> {
    val speed = (s.animSpeedPct / 100f).coerceIn(0.4f, 2.5f)
    val k = speed * speed
    return when (s.animStyle) {
        0 -> spring(dampingRatio = (0.85f - 0.4f * s.bouncePct / 100f).coerceIn(0.35f, 1f), stiffness = 420f * k)
        1 -> spring(dampingRatio = 0.9f, stiffness = 240f * k)
        else -> spring(dampingRatio = 1f, stiffness = 700f * k)
    }
}

/** Duration helper for fades that follow the same speed slider. */
fun fadeMs(s: IslandSettings, base: Int = 200): Int =
    (base / (s.animSpeedPct / 100f).coerceIn(0.4f, 2.5f)).toInt().coerceAtLeast(60)
