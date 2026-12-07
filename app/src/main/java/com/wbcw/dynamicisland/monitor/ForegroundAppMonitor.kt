package com.wbcw.dynamicisland.monitor

import android.annotation.SuppressLint
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.wbcw.dynamicisland.core.IslandRuntime

/**
 * Game detection for "game mode": polls UsageStats every 3 s while the screen is on and flags
 * when the foreground app is categorised as a game. Needs the optional "Usage access" permission.
 */
class ForegroundAppMonitor(ctx: Context) : Monitor(ctx) {

    private val handler = Handler(Looper.getMainLooper())
    private val usage = ctx.getSystemService(UsageStatsManager::class.java)
    private val power = ctx.getSystemService(PowerManager::class.java)
    private val gameCache = HashMap<String, Boolean>()
    private var currentPkg: String? = null

    private val tick = object : Runnable {
        override fun run() {
            poll()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onStart() { handler.post(tick) }

    override fun onStop() {
        handler.removeCallbacks(tick)
        currentPkg = null
        IslandRuntime.inGame.value = false
    }

    private fun poll() {
        if (!power.isInteractive) return
        val now = System.currentTimeMillis()
        val events = runCatching { usage.queryEvents(now - 15_000, now) }.getOrNull() ?: return
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) currentPkg = e.packageName
        }
        IslandRuntime.inGame.value = currentPkg?.let(::isGame) ?: false
    }

    @Suppress("DEPRECATION")
    @SuppressLint("QueryPermissionsNeeded")
    private fun isGame(pkg: String): Boolean = gameCache.getOrPut(pkg) {
        runCatching {
            val info = ctx.packageManager.getApplicationInfo(pkg, 0)
            info.category == ApplicationInfo.CATEGORY_GAME || (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        }.getOrDefault(false)
    }

    private companion object { const val POLL_MS = 3_000L }
}
