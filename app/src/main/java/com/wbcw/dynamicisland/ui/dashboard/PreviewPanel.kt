package com.wbcw.dynamicisland.ui.dashboard

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.CallPayload
import com.wbcw.dynamicisland.core.CallState
import com.wbcw.dynamicisland.core.ChargingPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.MusicPayload
import com.wbcw.dynamicisland.core.NotificationPayload
import com.wbcw.dynamicisland.core.Priority
import com.wbcw.dynamicisland.core.TimerKind
import com.wbcw.dynamicisland.core.TimerPayload
import com.wbcw.dynamicisland.data.IslandSettings
import com.wbcw.dynamicisland.ui.island.IslandCallbacks
import com.wbcw.dynamicisland.ui.island.IslandHost
import com.wbcw.dynamicisland.util.BitmapUtils

enum class Sample(val label: String) {
    MUSIC("Musica"), CALL("Chiamata"), RINGING("Squillo"), CHARGING("Ricarica"),
    TIMER("Timer"), NOTIF("Notifica"), MULTI("Multi"), NONE("Vuoto"),
}

/**
 * Live preview: the same [IslandHost] as the real overlay, drawn at true dp size with the current
 * settings, fed with sample data. Gestures and playback buttons work locally.
 */
@Composable
fun PreviewPanel(settings: IslandSettings, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    var sample by remember { mutableStateOf(Sample.MUSIC) }
    var expanded by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }

    val base = remember { SystemClock.elapsedRealtime() }
    var playing by remember { mutableStateOf(true) }
    var musicPos by remember { mutableLongStateOf(170_000L) }
    var musicRef by remember { mutableLongStateOf(base) }
    var timerRunning by remember { mutableStateOf(true) }
    var timerEnd by remember { mutableLongStateOf(base + 5 * 60_000L) }
    var timerFrozen by remember { mutableLongStateOf(0L) }

    val art = remember { BitmapUtils.gradientBitmap(0xFFFF6FD8.toInt(), 0xFF3813C2.toInt()) }
    val icon = remember { BitmapUtils.gradientBitmap(0xFF34C759.toInt(), 0xFF0A84FF.toInt(), 96) }

    val acts: List<IslandActivity> = when (sample) {
        Sample.NONE -> emptyList()
        else -> {
            val music = IslandActivity(
                "music", ActivityType.MUSIC, Priority.MUSIC,
                MusicPayload("Entropy", "Beach Bunny", art, 0xFFFF6FD8.toInt(), playing, musicPos, 261_000L, musicRef, 1f, "demo"),
            )
            val callActive = IslandActivity(
                "call", ActivityType.CALL, Priority.CALL,
                CallPayload(CallState.ACTIVE, "Aga Orlova", "Chiamata in corso", null, base - 8_000L, false, null),
                fingerprint = "call:ACTIVE",
            )
            val ringing = IslandActivity(
                "call", ActivityType.CALL, Priority.CALL,
                CallPayload(CallState.RINGING, "Aga Orlova", "Telefono", null, 0L, false, null),
                fingerprint = "call:RINGING",
            )
            val charging = IslandActivity(
                "charging", ActivityType.CHARGING, Priority.TRANSIENT,
                ChargingPayload(75, true, fast = true, wireless = false, full = false, limited = false),
            )
            val timer = IslandActivity(
                "timer", ActivityType.TIMER, Priority.TIMER,
                TimerPayload(TimerKind.COUNTDOWN, "Timer", timerRunning, 0L, timerEnd, 5 * 60_000L, timerFrozen),
            )
            val notif = IslandActivity(
                "n:demo", ActivityType.NOTIFICATION, Priority.TRANSIENT,
                NotificationPayload("demo", "demo", "Messaggi", icon, "Giulia", "Ci vediamo alle 20 da Marco? Porto io il dolce.", null),
            )
            when (sample) {
                Sample.MUSIC -> listOf(music)
                Sample.CALL -> listOf(callActive)
                Sample.RINGING -> listOf(ringing)
                Sample.CHARGING -> listOf(charging)
                Sample.TIMER -> listOf(timer)
                Sample.NOTIF -> listOf(notif)
                else -> listOf(callActive, timer, music, notif)
            }
        }
    }
    val actsNow by rememberUpdatedState(acts)

    val cb = remember {
        object : IslandCallbacks {
            private var lastTap = 0L
            private fun cur() = actsNow.firstOrNull { it.id == selected } ?: actsNow.firstOrNull()
            override fun onTap() {
                val n = SystemClock.elapsedRealtime()
                if (n - lastTap < 320) { lastTap = 0; expanded = false; return } // double tap: "open app"
                lastTap = n
                if (expanded) { expanded = false; controls = false } else if (cur() != null) expanded = true
            }
            override fun onLongPress() { if (cur() != null) { expanded = true; controls = !controls } }
            override fun onSwipeUp() { if (expanded) { expanded = false; controls = false } }
            override fun onSwipeHorizontal(next: Boolean) {
                val l = actsNow
                if (l.size < 2) return
                val i = l.indexOfFirst { it.id == cur()?.id }.coerceAtLeast(0)
                selected = l[if (next) (i + 1) % l.size else (i - 1 + l.size) % l.size].id
                controls = false
            }
            override fun musicPlayPause() {
                val m = actsNow.firstOrNull { it.id == "music" }?.payload as? MusicPayload ?: return
                val n = SystemClock.elapsedRealtime()
                if (playing) { musicPos = m.positionAt(n); playing = false } else { musicRef = n; playing = true }
            }
            override fun musicSeekTo(positionMs: Long) { musicPos = positionMs; musicRef = SystemClock.elapsedRealtime() }
            override fun musicSeekBy(deltaMs: Long) {
                val m = actsNow.firstOrNull { it.id == "music" }?.payload as? MusicPayload ?: return
                val n = SystemClock.elapsedRealtime()
                musicPos = (m.positionAt(n) + deltaMs).coerceIn(0, 261_000L); musicRef = n
            }
            override fun timerToggle() {
                val n = SystemClock.elapsedRealtime()
                if (timerRunning) { timerFrozen = (timerEnd - n).coerceAtLeast(0); timerRunning = false }
                else { timerEnd = n + timerFrozen; timerRunning = true }
            }
            override fun timerReset() { sample = Sample.NONE }
            override fun dismiss(activity: IslandActivity) { expanded = false; controls = false; sample = Sample.NONE }
            override fun callEnd() { sample = Sample.NONE; expanded = false }
            override fun callAnswer() { sample = Sample.CALL; expanded = false }
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(if (expanded) 236.dp else 120.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF08BFF), Color(0xFF7B2CE0), Color(0xFF21074F))))
        ) {
            val boxW = maxWidth
            // Fake status bar so the island can be judged against real content
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp).height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("9:41", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.weight(1f))
                Icon(Icons.Rounded.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.padding(horizontal = 3.dp).size(15.dp))
                Icon(Icons.Rounded.BatteryFull, null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            IslandHost(
                settings = settings,
                activities = acts,
                selectedId = selected,
                expanded = expanded,
                showControls = controls,
                callbacks = cb,
                systemDark = dark,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = settings.offsetXDp.dp, y = settings.offsetYDp.dp),
                screenWidth = boxW,
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Sample.entries.forEach { s ->
                val sel = s == sample
                Box(
                    Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { sample = s; expanded = false; controls = false; selected = null }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        s.label, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Text(
            "Tocca per espandere · pressione lunga per altri controlli · scorri su per chiudere · scorri di lato per cambiare attività",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
