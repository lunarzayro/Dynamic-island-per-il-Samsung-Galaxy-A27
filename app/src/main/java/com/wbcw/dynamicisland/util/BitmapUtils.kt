package com.wbcw.dynamicisland.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.max
import kotlin.math.roundToInt

object BitmapUtils {

    fun drawableToBitmap(d: Drawable, size: Int = 96): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        d.setBounds(0, 0, size, size)
        d.draw(canvas)
        return bmp
    }

    /** Keeps memory low: album art can be several MB. */
    fun scaleDown(src: Bitmap, maxSide: Int = 320): Bitmap {
        val m = max(src.width, src.height)
        if (m <= maxSide) return src
        val s = maxSide.toFloat() / m
        return Bitmap.createScaledBitmap(
            src,
            (src.width * s).roundToInt().coerceAtLeast(1),
            (src.height * s).roundToInt().coerceAtLeast(1),
            true
        )
    }

    /** Saturation-weighted average colour, boosted so it stays readable on black. */
    fun dominantColor(src: Bitmap, fallback: Int): Int {
        val small = Bitmap.createScaledBitmap(src, 8, 8, true)
        var r = 0f; var g = 0f; var b = 0f; var w = 0f
        val hsv = FloatArray(3)
        for (x in 0 until 8) for (y in 0 until 8) {
            val c = small.getPixel(x, y)
            Color.colorToHSV(c, hsv)
            val weight = hsv[1] * hsv[2] + 0.01f
            r += Color.red(c) * weight; g += Color.green(c) * weight; b += Color.blue(c) * weight
            w += weight
        }
        if (w <= 0f) return fallback
        val avg = Color.rgb((r / w).roundToInt(), (g / w).roundToInt(), (b / w).roundToInt())
        Color.colorToHSV(avg, hsv)
        if (hsv[1] < 0.12f) return fallback
        hsv[1] = max(hsv[1], 0.5f)
        hsv[2] = max(hsv[2], 0.8f)
        return Color.HSVToColor(hsv)
    }

    /** Placeholder "album art" used by the dashboard preview. */
    fun gradientBitmap(c1: Int, c2: Int, size: Int = 256): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        }
        Canvas(bmp).drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        return bmp
    }
}
