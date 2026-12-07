package com.wbcw.dynamicisland.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object Notifs {
    const val CHANNEL_SERVICE = "island_service"
    const val CHANNEL_BATTERY = "battery_full"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SERVICE, "Dynamic Island attiva", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Mantiene attiva l'isola. Puoi nascondere questa notifica dalle impostazioni."
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_BATTERY, "Batteria carica", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Avviso quando la batteria è completamente carica."
            }
        )
    }
}
