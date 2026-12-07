package com.wbcw.dynamicisland.monitor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.CalendarContract
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandHub
import kotlin.math.ceil

/**
 * Shows the next calendar event during the 10 minutes before it starts.
 * Polls once a minute, and only while the screen is on.
 */
class CalendarMonitor(ctx: Context) : Monitor(ctx) {

    private val handler = Handler(Looper.getMainLooper())
    private val power = ctx.getSystemService(PowerManager::class.java)
    private val posted = HashSet<String>()

    private val tick = object : Runnable {
        override fun run() {
            poll()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onStart() { handler.post(tick) }

    override fun retry() {
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onStop() {
        handler.removeCallbacks(tick)
        posted.forEach(IslandHub::remove)
        posted.clear()
    }

    private fun poll() {
        if (!power.isInteractive) return
        if (ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return

        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val seen = HashSet<String>()
        try {
            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            CalendarContract.Instances.query(
                ctx.contentResolver, projection, nowWall - 60_000, nowWall + LOOKAHEAD_MS
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(3) == 1) continue // skip all-day events
                    val eventId = c.getLong(0)
                    val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: "Evento"
                    val begin = c.getLong(2)
                    val location = c.getString(4).orEmpty()
                    val id = "cal:$eventId"
                    seen += id
                    val minutes = ceil((begin - nowWall) / 60_000.0).toInt()
                    val whenText = if (begin <= nowWall) "In corso" else "Tra $minutes min"
                    val subtitle = if (location.isBlank()) whenText else "$whenText · $location"
                    IslandHub.post(
                        Activities.persistent(
                            id,
                            GenericPayload(GenericKind.CALENDAR, title, subtitle),
                            fingerprint = "$eventId:$begin",
                        ).copy(expiresAtElapsed = nowElapsed + (begin + 60_000 - nowWall).coerceAtLeast(1_000))
                    )
                }
            }
        } catch (_: SecurityException) {
            return
        }
        (posted - seen).forEach(IslandHub::remove)
        posted.clear()
        posted.addAll(seen)
    }

    private companion object {
        const val POLL_MS = 60_000L
        const val LOOKAHEAD_MS = 10 * 60_000L
    }
}
