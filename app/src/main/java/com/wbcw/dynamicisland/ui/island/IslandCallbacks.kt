package com.wbcw.dynamicisland.ui.island

import android.app.PendingIntent
import com.wbcw.dynamicisland.core.IslandActivity

/**
 * Everything the island UI can ask the outside world to do. The real overlay implements these with
 * system APIs; the dashboard preview implements the gestures locally and leaves the rest as no-ops.
 */
interface IslandCallbacks {
    // Gestures
    fun onTap() {}
    fun onDoubleTap() {}
    fun onLongPress() {}
    fun onSwipeUp() {}
    fun onSwipeHorizontal(next: Boolean) {}

    // Media
    fun musicPlayPause() {}
    fun musicNext() {}
    fun musicPrevious() {}
    fun musicSeekTo(positionMs: Long) {}
    fun musicSeekBy(deltaMs: Long) {}

    // Calls
    fun callAnswer() {}
    fun callEnd() {}
    fun callToggleMute() {}

    // Timer
    fun timerToggle() {}
    fun timerReset() {}

    // Generic
    fun runAction(intent: PendingIntent) {}
    fun openApp(activity: IslandActivity) {}
    fun dismiss(activity: IslandActivity) {}
    fun blockApp(pkg: String) {}
}

object NoOpCallbacks : IslandCallbacks
