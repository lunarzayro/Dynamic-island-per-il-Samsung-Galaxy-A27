package com.wbcw.dynamicisland

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.service.IslandOverlayService
import com.wbcw.dynamicisland.ui.dashboard.DashboardScreen
import com.wbcw.dynamicisland.ui.theme.WbcwTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WbcwTheme { DashboardScreen() }
        }
    }

    override fun onResume() {
        super.onResume()
        // Restore the service if the user left it ON but the system stopped it
        val s = IslandRuntime.settingsRepo.value
        if (s.enabled && Settings.canDrawOverlays(this) && !IslandRuntime.serviceRunning) {
            runCatching { IslandOverlayService.start(this) }
        }
        // Permissions may have been granted in system settings: let monitors retry
        IslandRuntime.refreshTick.value = IslandRuntime.refreshTick.value + 1
    }
}
