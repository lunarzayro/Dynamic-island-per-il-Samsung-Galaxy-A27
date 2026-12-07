package com.wbcw.dynamicisland.ui.island

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.CallPayload
import com.wbcw.dynamicisland.core.CallState
import com.wbcw.dynamicisland.core.ChargingPayload
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.MusicPayload
import com.wbcw.dynamicisland.core.NotificationPayload
import com.wbcw.dynamicisland.core.TimerPayload
import com.wbcw.dynamicisland.data.IslandSettings
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import kotlin.math.abs

/** What the AnimatedContent animates between. Only the key decides whether a transition runs. */
private data class Slot(val activity: IslandActivity?, val expanded: Boolean, val controls: Boolean) {
    val key: Triple<String?, Boolean, Boolean> get() = Triple(activity?.id, expanded, controls)
}

/**
 * The Dynamic Island itself. Pure UI: state comes in, gestures go out through [callbacks].
 * Used both by the real overlay and by the live preview in the dashboard.
 */
@Composable
fun IslandHost(
    settings: IslandSettings,
    activities: List<IslandActivity>,
    selectedId: String?,
    expanded: Boolean,
    showControls: Boolean,
    callbacks: IslandCallbacks,
    systemDark: Boolean,
    modifier: Modifier = Modifier,
    screenWidth: Dp = 400.dp,
) {
    val current = activities.firstOrNull { it.id == selectedId } ?: activities.firstOrNull()
    val shown = current != null || settings.alwaysOn || settings.calibration
    val pal = islandPalette(settings, systemDark)
    val isExpanded = expanded && current != null

    val targetW = if (isExpanded) min(settings.expandedWidthDp.dp, screenWidth - 16.dp) else compactWidth(settings, current, screenWidth)
    val targetH = if (isExpanded) expandedHeight(settings, current!!, showControls) else settings.collapsedHeightDp.dp

    val w by animateDpAsState(targetW, islandSpring(settings), label = "w")
    val h by animateDpAsState(targetH, islandSpring(settings), label = "h")
    val corner by animateDpAsState(
        if (isExpanded) settings.cornerExpandedDp.dp else 100.dp, islandSpring(settings), label = "corner"
    )
    val radius = min(corner, h / 2)

    val needsTick = current != null && when (val p = current.payload) {
        is MusicPayload -> p.isPlaying
        is CallPayload -> p.state == CallState.ACTIVE
        is TimerPayload -> p.running
        is GenericPayload -> p.startedAtElapsed != null
        else -> false
    }
    val smooth = isExpanded && (current?.type == ActivityType.MUSIC || current?.type == ActivityType.TIMER)
    val now = rememberNow(needsTick, smooth)

    val exitMs = fadeMs(settings, 180)

    Box(modifier.defaultMinSize(1.dp, 1.dp)) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(exitMs)) + scaleIn(initialScale = 0.5f, transformOrigin = TransformOrigin(0.5f, 0f), animationSpec = islandSpring(settings)),
            exit = fadeOut(tween(exitMs)) + scaleOut(targetScale = 0.5f, transformOrigin = TransformOrigin(0.5f, 0f), animationSpec = tween(exitMs)),
        ) {
            Box(
                Modifier
                    .size(w, h)
                    .pointerInput(callbacks) {
                        detectTapGestures(
                            onTap = { callbacks.onTap() },
                            onLongPress = { callbacks.onLongPress() },
                        )
                    }
                    .pointerInput(callbacks) {
                        var dx = 0f
                        var dy = 0f
                        detectDragGestures(
                            onDragStart = { dx = 0f; dy = 0f },
                            onDragEnd = {
                                val th = 22.dp.toPx()
                                if (dy < -th && abs(dy) > abs(dx)) callbacks.onSwipeUp()
                                else if (abs(dx) > th * 1.5f && abs(dx) > abs(dy)) callbacks.onSwipeHorizontal(next = dx < 0)
                            },
                            onDragCancel = { dx = 0f; dy = 0f },
                        ) { change, amount ->
                            change.consume()
                            dx += amount.x
                            dy += amount.y
                        }
                    }
            ) {
                // Background layer: the "liquid" squash/stretch is applied only here, never to the content.
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            if (settings.liquidEffect) {
                                val tw = targetW.toPx()
                                val th = targetH.toPx()
                                val gx = if (tw > 0f) (w.toPx() - tw) / tw else 0f
                                val gy = if (th > 0f) (h.toPx() - th) / th else 0f
                                // Volume conservation: when one axis overshoots, the other thins out
                                scaleY = (1f - 0.30f * gx).coerceIn(0.92f, 1.08f)
                                scaleX = (1f - 0.30f * gy).coerceIn(0.95f, 1.05f)
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                        }
                        .background(pal.bg, RoundedCornerShape(radius))
                        .let { m ->
                            when {
                                settings.calibration -> m.border(1.5.dp, pal.accent, RoundedCornerShape(radius))
                                pal.border != null -> m.border(0.6.dp, pal.border, RoundedCornerShape(radius))
                                else -> m
                            }
                        }
                )

                Box(Modifier.matchParentSize().clip(RoundedCornerShape(radius))) {
                    AnimatedContent(
                        targetState = Slot(current, isExpanded, showControls),
                        contentKey = { it.key },
                        transitionSpec = {
                            val ms = fadeMs(settings, 220)
                            (fadeIn(tween(ms, delayMillis = ms / 2)) + scaleIn(tween(ms * 2), initialScale = 0.92f)) togetherWith
                                fadeOut(tween(ms / 2)) using SizeTransform(clip = false) { _, _ -> snap() }
                        },
                        label = "slot",
                        modifier = Modifier.fillMaxSize(),
                    ) { slot ->
                        val blur by transition.animateDp(label = "blur") { st ->
                            if (st == EnterExitState.Visible || !settings.blurEffect) 0.dp else 14.dp
                        }
                        val blurMod = if (blur > 0.1.dp) Modifier.blur(blur) else Modifier
                        Box(Modifier.fillMaxSize().then(blurMod)) {
                            val a = slot.activity
                            when {
                                a == null -> IdleContent(settings, pal)
                                !slot.expanded -> CompactContent(a, settings, pal, now)
                                else -> ExpandedContent(a, settings, pal, callbacks, now, slot.controls)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Nothing to show: an empty pill (Always-on) or the calibration crosshair. */
@Composable
private fun IdleContent(s: IslandSettings, pal: IslandPalette) {
    if (!s.calibration) return
    Canvas(Modifier.fillMaxSize()) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val len = 6.dp.toPx()
        val stroke = 1.dp.toPx()
        drawLine(pal.accent, Offset(c.x - len, c.y), Offset(c.x + len, c.y), stroke)
        drawLine(pal.accent, Offset(c.x, c.y - len), Offset(c.x, c.y + len), stroke)
    }
}

private fun compactSlot(a: IslandActivity?): Dp = when (val p = a?.payload) {
    null -> 0.dp
    is CallPayload -> 58.dp
    is TimerPayload -> 58.dp
    is ChargingPayload -> 46.dp
    is GenericPayload -> if (p.startedAtElapsed != null) 58.dp else 40.dp
    is MusicPayload, is NotificationPayload -> 40.dp
}

/** Compact width: never narrower than the user's width, wide enough for the content around the camera gap. */
private fun compactWidth(s: IslandSettings, a: IslandActivity?, screen: Dp): Dp {
    val needed = s.cameraGapDp.dp + compactSlot(a) * 2 + 20.dp
    return min(max(s.collapsedWidthDp.dp, needed), screen - 16.dp)
}

private fun expandedHeight(s: IslandSettings, a: IslandActivity, controls: Boolean): Dp {
    val base = when (val p = a.payload) {
        is MusicPayload -> 184
        is CallPayload -> if (p.state == CallState.RINGING) 78 else 132
        is TimerPayload -> if (p.finished) 104 else 124
        is ChargingPayload -> 66
        is NotificationPayload -> if (p.actions.isNotEmpty()) 156 else 108
        is GenericPayload -> 96 + (if (p.progress != null) 14 else 0) + (if (p.actions.isNotEmpty()) 46 else 0)
    }
    val scaled = base * s.expandedHeightPct / 100f
    return (scaled + if (controls) 54 else 0).dp
}

/** Clock for live content. Ticks only while something time-based is on screen. */
@Composable
private fun rememberNow(active: Boolean, smooth: Boolean): State<Long> {
    val state = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(active, smooth) {
        state.longValue = SystemClock.elapsedRealtime()
        if (!active) return@LaunchedEffect
        while (true) {
            delay(if (smooth) 100L else 250L)
            state.longValue = SystemClock.elapsedRealtime()
        }
    }
    return state
}
