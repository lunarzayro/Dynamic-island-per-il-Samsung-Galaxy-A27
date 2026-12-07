package com.wbcw.dynamicisland.ui.island

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.CallPayload
import com.wbcw.dynamicisland.core.CallState
import com.wbcw.dynamicisland.core.ChargingPayload
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.MusicPayload
import com.wbcw.dynamicisland.core.NotificationPayload
import com.wbcw.dynamicisland.core.TimerKind
import com.wbcw.dynamicisland.core.TimerPayload
import com.wbcw.dynamicisland.data.IslandSettings

private val G = IslandColors.Green
private val O = IslandColors.Orange
private val R = IslandColors.Red

fun kindIcon(kind: GenericKind, variant: Int): ImageVector = when (kind) {
    GenericKind.NAVIGATION -> Icons.Rounded.Navigation
    GenericKind.AUDIO_REC -> Icons.Rounded.Mic
    GenericKind.SCREEN_REC -> Icons.Rounded.FiberManualRecord
    GenericKind.DOWNLOAD -> Icons.Rounded.Download
    GenericKind.TRANSFER -> Icons.Rounded.SwapVert
    GenericKind.RINGER -> when (variant) { 0 -> Icons.Rounded.NotificationsOff; 1 -> Icons.Rounded.Vibration; else -> Icons.Rounded.VolumeUp }
    GenericKind.HOTSPOT -> Icons.Rounded.WifiTethering
    GenericKind.BLUETOOTH -> when (variant) { 1 -> Icons.Rounded.Headphones; 2 -> Icons.Rounded.BluetoothDisabled; else -> Icons.Rounded.Bluetooth }
    GenericKind.WIFI -> if (variant == 1) Icons.Rounded.WifiOff else Icons.Rounded.Wifi
    GenericKind.ALARM -> Icons.Rounded.Alarm
    GenericKind.CALENDAR -> Icons.Rounded.Event
}

fun kindColor(kind: GenericKind, variant: Int): Color = when (kind) {
    GenericKind.NAVIGATION, GenericKind.BLUETOOTH -> if (variant == 2) Color(0xFF8E8E93) else IslandColors.Blue
    GenericKind.AUDIO_REC, GenericKind.ALARM, GenericKind.RINGER -> if (kind == GenericKind.RINGER && variant == 2) G else O
    GenericKind.SCREEN_REC -> R
    GenericKind.DOWNLOAD, GenericKind.TRANSFER, GenericKind.HOTSPOT -> G
    GenericKind.WIFI -> if (variant == 1) Color(0xFF8E8E93) else IslandColors.Blue
    GenericKind.CALENDAR -> R
}

// ============================================================================ compact

@Composable
fun CompactContent(a: IslandActivity, s: IslandSettings, pal: IslandPalette, now: State<Long>) {
    Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { Leading(a, pal, now) }
        Spacer(Modifier.width(s.cameraGapDp.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Trailing(a, s, pal, now) }
    }
}

@Composable
private fun Leading(a: IslandActivity, pal: IslandPalette, now: State<Long>) {
    when (val p = a.payload) {
        is MusicPayload -> RoundedBitmap(p.art, 22.dp, 6.dp, p.accent.asColor())
        is CallPayload -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Call, null, tint = G, modifier = Modifier.size(16.dp))
            if (p.state == CallState.ACTIVE) {
                Spacer(Modifier.width(4.dp))
                Txt(formatClock(now.value - p.startedAtElapsed), 13.sp, G, weight = FontWeight.Medium, tabular = true)
            }
        }
        is TimerPayload -> RingProgress(p.progress(now.value), O, pal.track, 18.dp, 2.5.dp)
        is ChargingPayload -> Icon(Icons.Rounded.Bolt, null, tint = G, modifier = Modifier.size(18.dp))
        is NotificationPayload -> RoundedBitmap(p.appIcon, 22.dp, 6.dp, pal.chip)
        is GenericPayload -> {
            val tint = kindColor(p.kind, p.variant)
            val m = if (p.kind == GenericKind.SCREEN_REC || p.kind == GenericKind.AUDIO_REC) Modifier.pulse() else Modifier
            Icon(kindIcon(p.kind, p.variant), null, tint = tint, modifier = m.size(18.dp))
        }
    }
}

@Composable
private fun Trailing(a: IslandActivity, s: IslandSettings, pal: IslandPalette, now: State<Long>) {
    when (val p = a.payload) {
        is MusicPayload -> Waveform(p.accent.asColor(), p.isPlaying && s.waveform)
        is CallPayload -> Waveform(G, p.state == CallState.ACTIVE && s.waveform, secondColor = O)
        is TimerPayload -> Txt(
            if (p.finished) "0:00" else formatClock(p.displayMs(now.value)), 14.sp, O,
            weight = FontWeight.SemiBold, tabular = true,
        )
        is ChargingPayload -> Txt("${p.percent}%", 13.sp, G, weight = FontWeight.SemiBold, tabular = true)
        is NotificationPayload -> Box(Modifier.size(7.dp).clip(CircleShape).background(pal.accent))
        is GenericPayload -> when {
            p.startedAtElapsed != null && p.kind != GenericKind.HOTSPOT -> Txt(
                formatClock(now.value - p.startedAtElapsed), 13.sp, kindColor(p.kind, p.variant),
                weight = FontWeight.Medium, tabular = true,
            )
            p.progress != null -> RingProgress(p.progress, kindColor(p.kind, p.variant), pal.track, 16.dp, 2.5.dp)
            p.kind == GenericKind.NAVIGATION -> Box(Modifier.size(7.dp).clip(CircleShape).background(IslandColors.Blue))
            else -> {}
        }
    }
}

// ============================================================================ expanded

/** Taller expanded layouts start below the camera hole. */
private val TopInset = 38.dp

@Composable
fun ExpandedContent(
    a: IslandActivity,
    s: IslandSettings,
    pal: IslandPalette,
    cb: IslandCallbacks,
    now: State<Long>,
    showControls: Boolean,
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val p = a.payload) {
                is MusicPayload -> MusicExpanded(p, s, pal, cb, now)
                is CallPayload -> if (p.state == CallState.RINGING) RingingExpanded(p, pal, cb) else CallExpanded(p, s, pal, cb, now)
                is TimerPayload -> TimerExpanded(a, p, pal, cb, now)
                is ChargingPayload -> ChargingExpanded(p, pal)
                is NotificationPayload -> NotificationExpanded(p, pal, cb)
                is GenericPayload -> GenericExpanded(a, p, pal, cb, now)
            }
        }
        if (showControls) ExtraControls(a, pal, cb)
    }
}

@Composable
private fun MusicExpanded(p: MusicPayload, s: IslandSettings, pal: IslandPalette, cb: IslandCallbacks, now: State<Long>) {
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = TopInset, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundedBitmap(p.art, 54.dp, 12.dp, p.accent.asColor())
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(p.title, 17.sp, pal.fg, weight = FontWeight.SemiBold)
                Txt(p.artist, 15.sp, pal.fg2)
            }
            Waveform(p.accent.asColor(), p.isPlaying && s.waveform, maxHeight = 26.dp)
        }
        if (p.durationMs > 0) {
            MusicProgress(p, pal, cb, now)
        } else {
            Spacer(Modifier.size(22.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconTap(Icons.Rounded.SkipPrevious, "Precedente", pal.fg, 34.dp, cb::musicPrevious)
            IconTap(if (p.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pausa", pal.fg, 42.dp, cb::musicPlayPause, hit = 56.dp)
            IconTap(Icons.Rounded.SkipNext, "Successivo", pal.fg, 34.dp, cb::musicNext)
        }
    }
}

@Composable
private fun MusicProgress(p: MusicPayload, pal: IslandPalette, cb: IslandCallbacks, now: State<Long>) {
    val pos = p.positionAt(now.value)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(formatClock(pos), 12.sp, pal.fg2, tabular = true)
        SeekBar(
            fraction = pos.toFloat() / p.durationMs,
            color = pal.fg, track = pal.track,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            onSeek = { f -> cb.musicSeekTo((f * p.durationMs).toLong()) },
        )
        Txt("-" + formatClock(p.durationMs - pos), 12.sp, pal.fg2, tabular = true)
    }
}

@Composable
private fun Avatar(photo: android.graphics.Bitmap?, name: String, size: Dp, pal: IslandPalette) {
    if (photo != null) {
        RoundedBitmap(photo, size, size / 2, pal.chip)
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(pal.accent), contentAlignment = Alignment.Center) {
            Txt(name.trim().firstOrNull()?.uppercase() ?: "?", (size.value * 0.42f).sp, Color.White, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RingingExpanded(p: CallPayload, pal: IslandPalette, cb: IslandCallbacks) {
    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(p.photo, p.name, 46.dp, pal)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(p.subtitle, 13.sp, pal.fg2)
            Txt(p.name, 19.sp, pal.fg, weight = FontWeight.Medium)
        }
        CircleButton(Icons.Rounded.CallEnd, "Rifiuta", cb::callEnd, R, size = 52.dp)
        Spacer(Modifier.width(12.dp))
        CircleButton(Icons.Rounded.Call, "Rispondi", cb::callAnswer, G, size = 52.dp)
    }
}

@Composable
private fun CallExpanded(p: CallPayload, s: IslandSettings, pal: IslandPalette, cb: IslandCallbacks, now: State<Long>) {
    Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = TopInset - 4.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.photo, p.name, 44.dp, pal)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(p.name, 18.sp, pal.fg, weight = FontWeight.Medium)
                Txt(formatClock(now.value - p.startedAtElapsed), 14.sp, G, tabular = true)
            }
            Waveform(G, s.waveform, secondColor = O, maxHeight = 24.dp)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            CircleButton(
                if (p.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                "Microfono", cb::callToggleMute,
                background = if (p.micMuted) Color.White else pal.chip,
                tint = if (p.micMuted) Color.Black else pal.fg, size = 46.dp, iconSize = 22.dp,
            )
            CircleButton(Icons.Rounded.CallEnd, "Termina", cb::callEnd, R, size = 46.dp)
        }
    }
}

@Composable
private fun TimerExpanded(a: IslandActivity, p: TimerPayload, pal: IslandPalette, cb: IslandCallbacks, now: State<Long>) {
    Row(Modifier.fillMaxSize().padding(start = 20.dp, end = 18.dp, top = TopInset - 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            RingProgress(if (p.finished) 0f else p.progress(now.value), O, pal.track, 62.dp, 5.dp)
            Icon(Icons.Rounded.Timer, null, tint = O, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt(if (p.finished) "Tempo scaduto" else p.label, 13.sp, pal.fg2)
            Txt(
                if (p.finished) "0:00" else formatClock(p.displayMs(now.value)), 32.sp, O,
                weight = FontWeight.Medium, tabular = true,
            )
        }
        if (p.controllable) {
            if (!p.finished) {
                CircleButton(
                    if (p.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Pausa/Riprendi",
                    cb::timerToggle, pal.chip, tint = O, size = 44.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            CircleButton(
                if (p.finished) Icons.Rounded.Stop else Icons.Rounded.Close, "Azzera",
                cb::timerReset, pal.chip, tint = pal.fg, size = 44.dp,
            )
        } else {
            CircleButton(Icons.Rounded.OpenInNew, "Apri Orologio", { cb.openApp(a) }, pal.chip, tint = pal.fg, size = 44.dp, iconSize = 20.dp)
        }
    }
}

@Composable
private fun ChargingExpanded(p: ChargingPayload, pal: IslandPalette) {
    val title = when {
        p.full -> "Carica"
        p.limited -> "Ricarica limitata"
        p.fast -> "Ricarica rapida"
        p.wireless -> "Ricarica wireless"
        else -> "In carica"
    }
    val color = if (p.percent <= 20 && !p.charging) R else G
    Row(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        if (p.fast) {
            Icon(Icons.Rounded.Bolt, null, tint = IslandColors.Yellow, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
        }
        Txt(title, 17.sp, pal.fg, weight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Txt("${p.percent}%", 17.sp, color, weight = FontWeight.SemiBold, tabular = true)
        Spacer(Modifier.width(8.dp))
        BatteryGlyph(p.percent / 100f, color, pal.track)
    }
}

@Composable
private fun NotificationExpanded(p: NotificationPayload, pal: IslandPalette, cb: IslandCallbacks) {
    Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundedBitmap(p.appIcon, 20.dp, 5.dp, pal.chip)
            Spacer(Modifier.width(8.dp))
            Txt(p.appName, 12.sp, pal.fg2, weight = FontWeight.Medium)
        }
        Spacer(Modifier.size(6.dp))
        Txt(p.title, 16.sp, pal.fg, weight = FontWeight.SemiBold)
        Txt(p.text, 14.sp, pal.fg, maxLines = 2)
        if (p.actions.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                p.actions.forEach { act -> Chip(act.label, null, pal, { cb.runAction(act.intent) }) }
            }
        }
    }
}

@Composable
private fun GenericExpanded(a: IslandActivity, p: GenericPayload, pal: IslandPalette, cb: IslandCallbacks, now: State<Long>) {
    val tint = kindColor(p.kind, p.variant)
    Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (p.icon != null && (p.kind == GenericKind.NAVIGATION || p.kind == GenericKind.DOWNLOAD || p.kind == GenericKind.TRANSFER)) {
                RoundedBitmap(p.icon, 44.dp, 11.dp, pal.chip)
            } else {
                Box(Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    val m = if (p.kind == GenericKind.SCREEN_REC || p.kind == GenericKind.AUDIO_REC) Modifier.pulse() else Modifier
                    Icon(kindIcon(p.kind, p.variant), null, tint = tint, modifier = m.size(24.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(p.title, 16.sp, pal.fg, weight = FontWeight.SemiBold)
                if (p.subtitle.isNotBlank()) Txt(p.subtitle, 13.sp, pal.fg2)
            }
            if (p.startedAtElapsed != null) {
                Spacer(Modifier.width(8.dp))
                Txt(formatClock(now.value - p.startedAtElapsed), 15.sp, tint, weight = FontWeight.Medium, tabular = true)
            }
        }
        if (p.progress != null) {
            SeekBar(p.progress, tint, pal.track, Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        if (p.actions.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                p.actions.forEach { act -> Chip(act.label, null, pal, { cb.runAction(act.intent) }) }
            }
        }
    }
}

/** Shown after a long press: extra controls for the current activity. */
@Composable
private fun ExtraControls(a: IslandActivity, pal: IslandPalette, cb: IslandCallbacks) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (val p = a.payload) {
            is MusicPayload -> {
                Chip("10s", Icons.Rounded.Replay10, pal, { cb.musicSeekBy(-10_000) })
                Chip("10s", Icons.Rounded.Forward10, pal, { cb.musicSeekBy(10_000) })
            }
            is TimerPayload -> if (p.controllable) Chip("Azzera", Icons.Rounded.Stop, pal, cb::timerReset)
            is NotificationPayload -> Chip("Blocca app", Icons.Rounded.Block, pal, { cb.blockApp(p.pkg) })
            else -> {}
        }
        if (a.type != ActivityType.CHARGING) Chip("Apri", Icons.Rounded.OpenInNew, pal, { cb.openApp(a) })
        Chip("Chiudi", Icons.Rounded.Close, pal, { cb.dismiss(a) })
    }
}

private fun Int.asColor(): Color = Color(this)
