package com.wbcw.dynamicisland.monitor

import android.os.SystemClock
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.Priority

/** Small factory helpers shared by monitors and the notification router. */
object Activities {

    fun priorityFor(kind: GenericKind): Int = when (kind) {
        GenericKind.ALARM -> Priority.ALARM
        GenericKind.AUDIO_REC, GenericKind.SCREEN_REC -> Priority.RECORDING
        GenericKind.NAVIGATION -> Priority.NAVIGATION
        GenericKind.CALENDAR -> Priority.CALENDAR
        GenericKind.DOWNLOAD, GenericKind.TRANSFER, GenericKind.HOTSPOT -> Priority.DOWNLOAD
        GenericKind.RINGER, GenericKind.BLUETOOTH, GenericKind.WIFI -> Priority.TRANSIENT
    }

    /** Short banner (ringer switch, Bluetooth connect...). Expands automatically, then disappears. */
    fun transient(
        id: String,
        kind: GenericKind,
        title: String,
        subtitle: String,
        variant: Int = 0,
        durationMs: Long = 3500,
    ) = IslandActivity(
        id = id,
        type = ActivityType.GENERIC,
        priority = Priority.TRANSIENT,
        payload = GenericPayload(kind = kind, title = title, subtitle = subtitle, variant = variant),
        // Unique fingerprint: a banner the user swiped away must not block the next, different event
        fingerprint = "$id:${SystemClock.elapsedRealtime()}",
        autoExpand = true,
        expiresAtElapsed = SystemClock.elapsedRealtime() + durationMs,
    )

    /** Long-lived state (hotspot on, recording...). */
    fun persistent(
        id: String,
        payload: GenericPayload,
        fingerprint: String = id,
        autoExpand: Boolean = false,
    ) = IslandActivity(
        id = id,
        type = ActivityType.GENERIC,
        priority = priorityFor(payload.kind),
        payload = payload,
        fingerprint = fingerprint,
        autoExpand = autoExpand,
    )
}
