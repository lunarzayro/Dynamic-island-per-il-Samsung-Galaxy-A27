package com.wbcw.dynamicisland

import android.app.Application
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.data.SettingsRepository

class WbcwApp : Application() {
    override fun onCreate() {
        super.onCreate()
        IslandRuntime.appContext = applicationContext
        IslandRuntime.settingsRepo = SettingsRepository(applicationContext)
        IslandRuntime.settings = IslandRuntime.settingsRepo.value
    }
}
