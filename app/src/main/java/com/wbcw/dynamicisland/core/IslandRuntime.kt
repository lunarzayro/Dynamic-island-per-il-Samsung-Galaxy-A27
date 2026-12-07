package com.wbcw.dynamicisland.core

import android.content.Context
import android.media.session.MediaController
import com.wbcw.dynamicisland.data.IslandSettings
import com.wbcw.dynamicisland.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Process-wide runtime handles. Everything lives in one process, so plain singletons are enough. */
object IslandRuntime {
    lateinit var appContext: Context
    lateinit var settingsRepo: SettingsRepository

    /** Latest settings snapshot, readable from binder threads (notification listener). */
    @Volatile var settings: IslandSettings = IslandSettings()
    @Volatile var serviceRunning: Boolean = false

    /** True once the system bound our NotificationListenerService. */
    val listenerConnected = MutableStateFlow(false)

    /** Controller of the media session currently shown in the island (used by the transport buttons). */
    @Volatile var mediaController: MediaController? = null

    /** Bumped when the dashboard resumes so monitors can retry after a permission was granted. */
    val refreshTick = MutableStateFlow(0)

    val systemDark = MutableStateFlow(false)
    val isLandscape = MutableStateFlow(false)
    val inGame = MutableStateFlow(false)
}
