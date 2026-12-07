package com.wbcw.dynamicisland.ui.island

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/** Island text: tabular figures optional so timers do not jitter. */
@Composable
fun Txt(
    text: String,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    tabular: Boolean = false,
) {
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontSize = size,
            fontWeight = weight,
            color = color,
            fontFeatureSettings = if (tabular) "tnum" else null,
        ),
    )
}

/** Box with an iOS-like "squish" while pressed. */
@Composable
fun PressBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, spring(0.55f, 650f), label = "press")
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun CircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    background: Color,
    tint: Color = Color.White,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
) {
    PressBox(onClick, Modifier.size(size).clip(CircleShape).background(background)) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Plain icon button (transport controls). */
@Composable
fun IconTap(icon: ImageVector, description: String, tint: Color, size: Dp, onClick: () -> Unit, hit: Dp = 48.dp) {
    PressBox(onClick, Modifier.size(hit)) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(size))
    }
}

/** Small rounded button with a label (action chips below the content). */
@Composable
fun Chip(label: String, icon: ImageVector?, pal: IslandPalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PressBox(
        onClick,
        modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(pal.chip),
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = pal.fg, modifier = Modifier.size(16.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            }
            Txt(label, 13.sp, pal.fg, weight = FontWeight.Medium)
        }
    }
}

/** Fixed-size bitmap image with rounded corners. */
@Composable
fun RoundedBitmap(bitmap: android.graphics.Bitmap?, size: Dp, radius: Dp, fallback: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(radius)
    if (bitmap == null) {
        Box(modifier.size(size).clip(shape).background(fallback))
    } else {
        val img = remember(bitmap) { bitmap.asImageBitmap() }
        Image(
            bitmap = img, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape),
        )
    }
}

/**
 * Audio-wave bars. The phase is read only in the draw phase, so animating them never recomposes.
 * NOTE: Android does not let a third-party app read another app's audio output, so the motion is
 * synthetic: it runs while the track is playing and settles when paused.
 */
@Composable
fun Waveform(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    bars: Int = 5,
    barWidth: Dp = 3.dp,
    maxHeight: Dp = 18.dp,
    secondColor: Color? = null,
) {
    val phase: State<Float> = if (active) {
        rememberInfiniteTransition(label = "wave").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "phase",
        )
    } else remember { mutableStateOf(0f) }
    val level by animateFloatAsState(if (active) 1f else 0.2f, tween(350), label = "level")
    val gap = 2.dp
    Canvas(modifier.size(width = barWidth * bars + gap * (bars - 1), height = maxHeight)) {
        val bw = barWidth.toPx()
        val g = gap.toPx()
        val total = size.height
        val p = phase.value
        for (i in 0 until bars) {
            val wave = abs(sin(p * (1f + i * 0.37f) + i * 1.3f))
            val h = max(bw, total * level * (0.3f + 0.7f * wave))
            val x = i * (bw + g)
            val c = if (secondColor != null && i % 2 == 1) secondColor else color
            drawRoundRect(
                c, topLeft = Offset(x, (total - h) / 2f), size = Size(bw, h), cornerRadius = CornerRadius(bw / 2f),
            )
        }
    }
}

/** Circular progress (timers, downloads). progress in 0..1, drawn clockwise from the top. */
@Composable
fun RingProgress(progress: Float?, color: Color, track: Color, size: Dp, stroke: Dp, modifier: Modifier = Modifier) {
    val spin = if (progress == null) {
        rememberInfiniteTransition(label = "spin").animateFloat(
            0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "spin"
        )
    } else null
    Canvas(modifier.size(size)) {
        val st = stroke.toPx()
        val inset = st / 2f
        val arcSize = Size(this.size.width - st, this.size.height - st)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(st))
        if (progress == null) {
            drawArc(color, (spin?.value ?: 0f) - 90f, 90f, false, Offset(inset, inset), arcSize, style = Stroke(st, cap = StrokeCap.Round))
        } else {
            drawArc(
                color, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize,
                style = Stroke(st, cap = StrokeCap.Round),
            )
        }
    }
}

/** Thin horizontal bar; when [onSeek] is set a tap or a drag seeks (fraction 0..1). */
@Composable
fun SeekBar(
    fraction: Float,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    var inputMod: Modifier = Modifier
    if (onSeek != null) {
        inputMod = Modifier
            .pointerInput(Unit) {
                detectTapGestures { off -> onSeek((off.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let(onSeek); drag = null },
                    onDragCancel = { drag = null },
                ) { change, _ ->
                    change.consume()
                    drag = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            }
    }
    val shown = drag ?: fraction
    Box(modifier.height(22.dp).then(inputMod), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(if (drag != null) 8.dp else 6.dp)) {
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(track, cornerRadius = r)
            drawRoundRect(color, size = Size(size.width * shown.coerceIn(0f, 1f), size.height), cornerRadius = r)
        }
    }
}

/** Battery glyph like the one in the iOS charging banner. */
@Composable
fun BatteryGlyph(fraction: Float, color: Color, track: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 34.dp, height = 17.dp)) {
        val bodyW = size.width - 3.dp.toPx()
        val r = CornerRadius(5.dp.toPx())
        drawRoundRect(track, size = Size(bodyW, size.height), cornerRadius = r)
        val pad = 2.dp.toPx()
        val fillW = (bodyW - pad * 2) * fraction.coerceIn(0f, 1f)
        if (fillW > 0f) {
            drawRoundRect(
                color, topLeft = Offset(pad, pad), size = Size(fillW, size.height - pad * 2),
                cornerRadius = CornerRadius(3.5.dp.toPx()),
            )
        }
        drawRoundRect(
            track, topLeft = Offset(bodyW + 1.dp.toPx(), size.height * 0.3f),
            size = Size(2.dp.toPx(), size.height * 0.4f), cornerRadius = CornerRadius(1.dp.toPx()),
        )
    }
}

/** Soft pulse used by the recording dot. */
@Composable
fun Modifier.pulse(): Modifier {
    val a = rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, 0.3f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulseA"
    )
    return this.alpha(a.value)
}

fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
