package com.wbcw.dynamicisland.monitor

import android.content.Context

/**
 * A source of island activities. Monitors are started only while their feature is enabled
 * and the island service runs, so nothing is polled or registered when idle.
 */
abstract class Monitor(protected val ctx: Context) {
    @Volatile
    var running = false
        private set

    fun start() {
        if (running) return
        running = true
        onStart()
    }

    fun stop() {
        if (!running) return
        running = false
        onStop()
    }

    protected abstract fun onStart()
    protected abstract fun onStop()

    /** Called when the dashboard resumes or the notification listener connects (e.g. after a permission grant). */
    open fun retry() {}
}
