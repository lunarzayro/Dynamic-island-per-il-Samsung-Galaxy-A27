package com.wbcw.dynamicisland.monitor

import android.content.Context
import com.wbcw.dynamicisland.data.IslandSettings

/** Starts/stops each monitor according to the feature switches, so disabled features cost nothing. */
class MonitorManager(ctx: Context) {

    private class Entry(val enabled: (IslandSettings) -> Boolean, val monitor: Monitor)

    private val entries = listOf(
        Entry({ it.fCharging }, BatteryMonitor(ctx)),
        Entry({ it.fMusic }, MediaMonitor(ctx)),
        Entry({ it.fCalls }, CallMonitor(ctx)),
        Entry({ it.fRinger }, RingerMonitor(ctx)),
        Entry({ it.fBluetooth }, BluetoothMonitor(ctx)),
        Entry({ it.fWifi }, WifiMonitor(ctx)),
        Entry({ it.fHotspot }, HotspotMonitor(ctx)),
        Entry({ it.fAudioRec }, AudioRecordMonitor(ctx)),
        Entry({ it.fCalendar }, CalendarMonitor(ctx)),
        Entry({ it.gameMode != 0 }, ForegroundAppMonitor(ctx)),
    )

    fun apply(settings: IslandSettings) {
        entries.forEach { e ->
            if (e.enabled(settings)) e.monitor.start() else e.monitor.stop()
        }
    }

    fun retryAll() = entries.forEach { if (it.monitor.running) it.monitor.retry() }

    fun stopAll() = entries.forEach { it.monitor.stop() }
}
