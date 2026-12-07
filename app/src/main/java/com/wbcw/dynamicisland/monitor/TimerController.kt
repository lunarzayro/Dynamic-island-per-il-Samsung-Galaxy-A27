package com.wbcw.dynamicisland.monitor

import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.core.Priority
import com.wbcw.dynamicisland.core.TimerKind
import com.wbcw.dynamicisland.core.TimerPayload

/**
 * In-app timer / countdown / stopwatch. One at a time. The remaining time is derived from
 * SystemClock.elapsedRealtime(), so the display is exact no matter when it is drawn.
 * Completion is handled in-process: it is reliable while the island service is running, but this is
 * NOT a replacement for the system clock app's alarms.
 */
object TimerController {
    private const val ID = "timer"
    private val main = Handler(Looper.getMainLooper())

    private var kind: TimerKind? = null
    private var running = false
    private var startElapsed = 0L
    private var endElapsed = 0L
    private var totalMs = 0L
    private var frozenMs = 0L
    private var finished = false
    private var runId = 0
    private var ringtone: Ringtone? = null

    private val finishRunnable = Runnable { onFinished() }
    private val stopSoundRunnable = Runnable { ringtone?.stop() }
    private val autoResetRunnable = Runnable { reset() }

    fun startCountdown(ms: Long) {
        reset()
        kind = TimerKind.COUNTDOWN
        totalMs = ms
        endElapsed = SystemClock.elapsedRealtime() + ms
        running = true
        runId++
        main.postDelayed(finishRunnable, ms)
        publish()
    }

    fun startStopwatch() {
        reset()
        kind = TimerKind.STOPWATCH
        startElapsed = SystemClock.elapsedRealtime()
        running = true
        runId++
        publish()
    }

    fun toggle() {
        val k = kind ?: return
        if (finished) { reset(); return }
        val now = SystemClock.elapsedRealtime()
        if (running) {
            frozenMs = currentPayload()?.displayMs(now) ?: 0
            running = false
            main.removeCallbacks(finishRunnable)
        } else {
            if (k == TimerKind.COUNTDOWN) {
                endElapsed = now + frozenMs
                main.postDelayed(finishRunnable, frozenMs)
            } else {
                startElapsed = now - frozenMs
            }
            running = true
        }
        publish()
    }

    fun reset() {
        main.removeCallbacks(finishRunnable)
        main.removeCallbacks(autoResetRunnable)
        main.removeCallbacks(stopSoundRunnable)
        ringtone?.stop()
        ringtone = null
        kind = null
        running = false
        finished = false
        frozenMs = 0
        IslandHub.remove(ID)
    }

    val isActive: Boolean get() = kind != null

    private fun onFinished() {
        running = false
        finished = true
        publish()
        alertUser()
        main.postDelayed(autoResetRunnable, 60_000)
    }

    private fun alertUser() {
        val ctx = IslandRuntime.appContext
        runCatching {
            ctx.getSystemService(Vibrator::class.java)
                ?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400), -1))
        }
        runCatching {
            ringtone = RingtoneManager.getRingtone(ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                ?.also { it.play() }
            main.postDelayed(stopSoundRunnable, 6_000)
        }
    }

    private fun currentPayload(): TimerPayload? {
        val k = kind ?: return null
        return TimerPayload(
            kind = k,
            label = if (k == TimerKind.COUNTDOWN) "Timer" else "Cronometro",
            running = running,
            startElapsed = startElapsed,
            endElapsed = endElapsed,
            totalMs = totalMs,
            frozenMs = frozenMs,
            finished = finished,
        )
    }

    private fun publish() {
        val p = currentPayload() ?: return
        IslandHub.post(
            IslandActivity(
                id = ID,
                type = ActivityType.TIMER,
                priority = if (finished) Priority.ALARM else Priority.TIMER,
                payload = p,
                fingerprint = "timer:$runId:$finished",
                autoExpand = finished,
            )
        )
    }
}
