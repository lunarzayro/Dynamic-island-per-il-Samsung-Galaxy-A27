package com.wbcw.dynamicisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.wbcw.dynamicisland.core.IslandRuntime

/** Restarts the island after reboot or app update, only if the user left it switched on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val enabled = IslandRuntime.settingsRepo.value.enabled
        if (enabled && Settings.canDrawOverlays(context)) {
            runCatching { IslandOverlayService.start(context) }
        }
    }
}
