package com.wbcw.dynamicisland.monitor

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.ChargingPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.Priority
import com.wbcw.dynamicisland.util.Notifs
import kotlin.math.abs

/**
 * Charging: shows a banner when the charger is plugged in, keeps the percentage updated while the
 * banner is visible, and announces when the battery is full (or when the "Protect battery" limit is hit).
 * Fast charging is a heuristic based on the instantaneous battery current.
 */
class BatteryMonitor(ctx: Context) : Monitor(ctx) {

    private var wasPlugged = false
    private var doneShown = false
    private var initial = true

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = handle(intent)
    }

    override fun onStart() {
        initial = true
        val sticky = ContextCompat.registerReceiver(
            ctx, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        sticky?.let(::handle)
        initial = false
    }

    override fun onStop() {
        runCatching { ctx.unregisterReceiver(receiver) }
        IslandHub.remove(ID)
        wasPlugged = false
        doneShown = false
    }

    private fun handle(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val pct = level * 100 / scale
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)

        if (plugged == 0) {
            wasPlugged = false
            doneShown = false
            IslandHub.remove(ID)
            return
        }

        val justPlugged = !wasPlugged && !initial
        wasPlugged = true

        val full = status == BatteryManager.BATTERY_STATUS_FULL || pct >= 100
        val limited = status == BatteryManager.BATTERY_STATUS_NOT_CHARGING && !full
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING
        val wireless = plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0
        val fast = charging && currentMa() >= FAST_CHARGE_MA

        val payload = ChargingPayload(pct, charging, fast, wireless, full, limited)
        val now = SystemClock.elapsedRealtime()

        when {
            full || limited -> {
                if (!doneShown) {
                    doneShown = true
                    IslandHub.post(activity(payload, expires = now + 6_000, autoExpand = true))
                    notifyDone(pct, limited)
                }
            }
            justPlugged -> {
                doneShown = false
                IslandHub.post(activity(payload, expires = now + 4_000, autoExpand = true))
            }
            else -> {
                doneShown = false
                // Update the visible banner in place, keeping its remaining lifetime
                IslandHub.get(ID)?.let { cur ->
                    IslandHub.post(cur.copy(payload = payload))
                }
            }
        }
    }

    private fun activity(p: ChargingPayload, expires: Long, autoExpand: Boolean) = IslandActivity(
        id = ID,
        type = ActivityType.CHARGING,
        priority = Priority.TRANSIENT,
        payload = p,
        fingerprint = "charging:${SystemClock.elapsedRealtime()}",
        autoExpand = autoExpand,
        expiresAtElapsed = expires,
    )

    /** Battery current in mA. Some devices report µA, others mA: normalise. */
    private fun currentMa(): Int {
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (raw == Int.MIN_VALUE || raw == 0) return 0
        val a = abs(raw)
        return if (a > 20_000) a / 1000 else a
    }

    @SuppressLint("MissingPermission")
    private fun notifyDone(pct: Int, limited: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        Notifs.ensureChannels(ctx)
        val text = if (limited) "Ricarica limitata al $pct% (Proteggi batteria)" else "Batteria carica al 100%"
        val n = NotificationCompat.Builder(ctx, Notifs.CHANNEL_BATTERY)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Batteria")
            .setContentText(text)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .build()
        NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
    }

    companion object {
        const val ID = "charging"
        private const val NOTIF_ID = 4201
        private const val FAST_CHARGE_MA = 1800
    }
}
