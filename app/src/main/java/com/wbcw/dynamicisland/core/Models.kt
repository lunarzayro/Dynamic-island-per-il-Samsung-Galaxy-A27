package com.wbcw.dynamicisland.core

import android.app.PendingIntent
import android.graphics.Bitmap
import android.os.SystemClock

/** High level family of a "live activity" shown by the island. */
enum class ActivityType { CALL, MUSIC, TIMER, CHARGING, NOTIFICATION, GENERIC }

/** Sub-kind for [ActivityType.GENERIC] activities. */
enum class GenericKind {
    NAVIGATION, AUDIO_REC, SCREEN_REC, DOWNLOAD, TRANSFER,
    RINGER, HOTSPOT, BLUETOOTH, WIFI, ALARM, CALENDAR
}

enum class CallState { RINGING, ACTIVE }
enum class TimerKind { COUNTDOWN, STOPWATCH }

/** Display priorities: higher wins the island. Transient banners temporarily sit above everything but calls. */
object Priority {
    const val CALL = 100
    const val ALARM = 95
    const val TRANSIENT = 85
    const val TIMER = 70
    const val RECORDING = 65
    const val NAVIGATION = 60
    const val MUSIC = 50
    const val CALENDAR = 45
    const val DOWNLOAD = 40
}

/** A button taken from a real notification action (Stop, Pause, Cancel...). */
data class ActionButton(val label: String, val intent: PendingIntent)

sealed interface Payload

data class MusicPayload(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val accent: Int,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtElapsed: Long,
    val speed: Float,
    val pkg: String,
) : Payload {
    fun positionAt(now: Long): Long {
        val p = if (isPlaying) positionMs + ((now - updatedAtElapsed) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

data class CallPayload(
    val state: CallState,
    val name: String,
    val subtitle: String,
    val photo: Bitmap?,
    val startedAtElapsed: Long,
    val micMuted: Boolean,
    val pkg: String?,
) : Payload

data class TimerPayload(
    val kind: TimerKind,
    val label: String,
    val running: Boolean,
    val startElapsed: Long,   // stopwatch: virtual start so that elapsed = now - start
    val endElapsed: Long,     // countdown: absolute end
    val totalMs: Long,
    val frozenMs: Long,       // value shown while paused
    val finished: Boolean = false,
    val controllable: Boolean = true,
) : Payload {
    fun displayMs(now: Long): Long = when (kind) {
        TimerKind.COUNTDOWN -> when {
            finished -> 0L
            running -> (endElapsed - now).coerceAtLeast(0)
            else -> frozenMs
        }
        TimerKind.STOPWATCH -> if (running) (now - startElapsed).coerceAtLeast(0) else frozenMs
    }

    /** 0..1 progress for the circular indicator (stopwatch: one lap per minute). */
    fun progress(now: Long): Float = when (kind) {
        TimerKind.COUNTDOWN -> if (totalMs > 0) displayMs(now).toFloat() / totalMs else 0f
        TimerKind.STOPWATCH -> (displayMs(now) % 60_000L) / 60_000f
    }
}

data class ChargingPayload(
    val percent: Int,
    val charging: Boolean,
    val fast: Boolean,
    val wireless: Boolean,
    val full: Boolean,
    val limited: Boolean,
) : Payload

data class NotificationPayload(
    val key: String,
    val pkg: String,
    val appName: String,
    val appIcon: Bitmap?,
    val title: String,
    val text: String,
    val intent: PendingIntent?,
    val actions: List<ActionButton> = emptyList(),
) : Payload

data class GenericPayload(
    val kind: GenericKind,
    val title: String,
    val subtitle: String,
    val progress: Float? = null,          // null = no / indeterminate progress
    val pkg: String? = null,
    val icon: Bitmap? = null,
    val intent: PendingIntent? = null,
    val startedAtElapsed: Long? = null,   // when set, a live timer is shown
    val actions: List<ActionButton> = emptyList(),
    /** Icon variant: RINGER 0=silent 1=vibrate 2=ring, BLUETOOTH 0=device 1=audio 2=off, WIFI 0=on 1=off. */
    val variant: Int = 0,
) : Payload

data class IslandActivity(
    val id: String,
    val type: ActivityType,
    val priority: Int,
    val payload: Payload,
    /** Used to remember dismissals: a dismissed activity stays hidden until its fingerprint changes. */
    val fingerprint: String = id,
    /** Expand automatically the first time this activity reaches the top (call banners, notifications...). */
    val autoExpand: Boolean = false,
    val expiresAtElapsed: Long? = null,
    val postedAt: Long = SystemClock.elapsedRealtime(),
)
