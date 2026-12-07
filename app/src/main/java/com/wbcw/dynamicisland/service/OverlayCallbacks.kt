package com.wbcw.dynamicisland.service

import android.app.PendingIntent
import android.content.Context
import android.media.session.PlaybackState
import android.os.SystemClock
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.core.IslandUiState
import com.wbcw.dynamicisland.core.NotificationPayload
import com.wbcw.dynamicisland.monitor.CallMonitor
import com.wbcw.dynamicisland.monitor.TimerController
import com.wbcw.dynamicisland.ui.island.IslandCallbacks

/** Real implementation of the island gestures and buttons, wired to Android system APIs. */
class OverlayCallbacks(private val ctx: Context) : IslandCallbacks {

    private val ui = IslandUiState
    private var lastTapAt = 0L

    // ---- Gestures ----
    override fun onTap() {
        ui.touch()
        val now = SystemClock.elapsedRealtime()
        // Double tap: the first tap already expanded/collapsed, the second opens the linked app.
        if (now - lastTapAt < DOUBLE_TAP_MS) {
            lastTapAt = 0
            ui.current()?.let(::openApp)
            return
        }
        lastTapAt = now
        if (ui.expanded.value) ui.collapse()
        else if (ui.current() != null) ui.expanded.value = true
    }

    override fun onLongPress() {
        ui.touch()
        if (ui.current() == null) return
        ui.expanded.value = true
        ui.showControls.value = !ui.showControls.value
    }

    override fun onSwipeUp() {
        ui.touch()
        if (ui.expanded.value) ui.collapse()
        else ui.current()?.let { IslandHub.dismiss(it.id) }
    }

    override fun onSwipeHorizontal(next: Boolean) {
        ui.touch()
        val list = ui.visible.value
        if (list.size < 2) return
        val cur = ui.current()
        val idx = list.indexOfFirst { it.id == cur?.id }.coerceAtLeast(0)
        val target = if (next) (idx + 1) % list.size else (idx - 1 + list.size) % list.size
        ui.selectedId.value = list[target].id
        ui.showControls.value = false
    }

    // ---- Media ----
    override fun musicPlayPause() {
        ui.touch()
        val c = IslandRuntime.mediaController ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    override fun musicNext() { ui.touch(); IslandRuntime.mediaController?.transportControls?.skipToNext() }
    override fun musicPrevious() { ui.touch(); IslandRuntime.mediaController?.transportControls?.skipToPrevious() }

    override fun musicSeekTo(positionMs: Long) {
        ui.touch()
        IslandRuntime.mediaController?.transportControls?.seekTo(positionMs.coerceAtLeast(0))
    }

    override fun musicSeekBy(deltaMs: Long) {
        ui.touch()
        val c = IslandRuntime.mediaController ?: return
        val st = c.playbackState ?: return
        val pos = if (st.state == PlaybackState.STATE_PLAYING)
            st.position + ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        else st.position
        c.transportControls.seekTo((pos + deltaMs).coerceAtLeast(0))
    }

    // ---- Calls ----
    override fun callAnswer() { ui.touch(); CallMonitor.answer(ctx) }
    override fun callEnd() { ui.touch(); CallMonitor.end(ctx) }
    override fun callToggleMute() { ui.touch(); CallMonitor.toggleMute(ctx) }

    // ---- Timer ----
    override fun timerToggle() { ui.touch(); TimerController.toggle() }
    override fun timerReset() { ui.touch(); TimerController.reset() }

    // ---- Generic ----
    override fun runAction(intent: PendingIntent) { ui.touch(); IslandLauncher.send(ctx, intent) }

    override fun openApp(activity: IslandActivity) {
        IslandLauncher.openFor(ctx, activity)
        ui.collapse()
    }

    override fun dismiss(activity: IslandActivity) {
        IslandHub.dismiss(activity.id)
        ui.collapse()
    }

    override fun blockApp(pkg: String) {
        IslandRuntime.settingsRepo.update { it.copy(blockedPackages = it.blockedPackages + pkg) }
        IslandHub.removeWhere { (it.payload as? NotificationPayload)?.pkg == pkg }
        ui.collapse()
    }

    private companion object { const val DOUBLE_TAP_MS = 320L }
}
