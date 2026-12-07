package com.wbcw.dynamicisland.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.wbcw.dynamicisland.MainActivity
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.CallPayload
import com.wbcw.dynamicisland.core.CallState
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.core.IslandUiState
import com.wbcw.dynamicisland.core.Priority
import com.wbcw.dynamicisland.core.TimerPayload
import com.wbcw.dynamicisland.data.IslandSettings
import com.wbcw.dynamicisland.monitor.MonitorManager
import com.wbcw.dynamicisland.monitor.TimerController
import com.wbcw.dynamicisland.ui.island.IslandHost
import com.wbcw.dynamicisland.util.Notifs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground service that owns the overlay window and every monitor.
 * When the island is OFF the service is not running, so there is no background cost at all.
 */
class IslandOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private lateinit var monitors: MonitorManager
    private val lifecycleOwner = OverlayLifecycleOwner()
    private var view: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var autoCollapse: Job? = null
    private var lastAutoFp: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notifs.ensureChannels(this)
        goForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        IslandRuntime.serviceRunning = true
        wm = getSystemService(WindowManager::class.java)
        monitors = MonitorManager(this)
        val cfg = resources.configuration
        IslandRuntime.isLandscape.value = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE
        IslandRuntime.systemDark.value = cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        addOverlay()
        observe()
        // Pick up ongoing notifications (navigation, downloads...) that already exist
        WbcwNotificationListener.replayActive()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            IslandRuntime.settingsRepo.update { it.copy(enabled = false) }
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        IslandRuntime.isLandscape.value = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        IslandRuntime.systemDark.value =
            newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    override fun onDestroy() {
        IslandRuntime.serviceRunning = false
        scope.cancel()
        if (::monitors.isInitialized) monitors.stopAll()
        TimerController.reset()
        IslandHub.clearAll()
        IslandUiState.collapse()
        IslandUiState.visible.value = emptyList()
        view?.let { runCatching { wm.removeViewImmediate(it) } }
        view = null
        lifecycleOwner.destroy()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ foreground

    private fun goForeground() {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, IslandOverlayService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = NotificationCompat.Builder(this, Notifs.CHANNEL_SERVICE)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("WBCW Dynamic Island attiva")
            .setContentText("Tocca per aprire le impostazioni")
            .setContentIntent(open)
            .addAction(0, "Disattiva", stop)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    // ------------------------------------------------------------------ overlay window

    private fun addOverlay() {
        lifecycleOwner.create()
        val s = IslandRuntime.settingsRepo.value
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            title = "WBCW Dynamic Island"
            // The island must be able to cover the camera cut-out area
            layoutInDisplayCutoutMode =
                if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
        }
        applyOffsets(lp, s)

        val cb = OverlayCallbacks(this)
        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by IslandRuntime.settingsRepo.flow.collectAsState()
                val visible by IslandUiState.visible.collectAsState()
                val selected by IslandUiState.selectedId.collectAsState()
                val expanded by IslandUiState.expanded.collectAsState()
                val controls by IslandUiState.showControls.collectAsState()
                val dark by IslandRuntime.systemDark.collectAsState()
                val screenW = LocalConfiguration.current.screenWidthDp.dp
                IslandHost(
                    settings = settings,
                    activities = visible,
                    selectedId = selected,
                    expanded = expanded,
                    showControls = controls,
                    callbacks = cb,
                    systemDark = dark,
                    modifier = Modifier,
                    screenWidth = screenW,
                )
            }
        }
        view = cv
        params = lp
        wm.addView(cv, lp)
        lifecycleOwner.resume()
    }

    private fun applyOffsets(lp: WindowManager.LayoutParams, s: IslandSettings) {
        val d = resources.displayMetrics.density
        lp.x = (s.offsetXDp * d).toInt()
        lp.y = (s.offsetYDp * d).toInt()
    }

    // ------------------------------------------------------------------ state wiring

    private fun observe() {
        val repo = IslandRuntime.settingsRepo

        // Settings: keep the runtime snapshot fresh, reposition, start/stop monitors
        scope.launch {
            repo.flow.collect { s ->
                IslandRuntime.settings = s
                val lp = params
                val v = view
                if (lp != null && v != null) {
                    applyOffsets(lp, s)
                    runCatching { wm.updateViewLayout(v, lp) }
                }
            }
        }
        scope.launch {
            repo.flow.map { it.copy(blockedPackages = emptySet()) }.distinctUntilChanged().collect {
                monitors.apply(it)
            }
        }
        // Monitors that need the notification listener retry when it connects
        scope.launch {
            IslandRuntime.listenerConnected.collect { connected ->
                if (connected) {
                    monitors.retryAll()
                    WbcwNotificationListener.replayActive()
                }
            }
        }
        scope.launch {
            IslandRuntime.refreshTick.collect { monitors.retryAll() }
        }

        // Which activities may be shown right now
        scope.launch {
            combine(
                IslandHub.activities, repo.flow, IslandRuntime.inGame, IslandRuntime.isLandscape
            ) { all, s, game, land -> filterVisible(all, s, game, land) }
                .distinctUntilChanged()
                .collect { list -> onVisibleChanged(list) }
        }

        // Haptics on expand/collapse
        scope.launch {
            IslandUiState.expanded.distinctUntilChanged().collect {
                if (IslandRuntime.settings.haptics) {
                    view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }

        // Auto-collapse after inactivity (except for things that need a decision)
        scope.launch {
            combine(IslandUiState.expanded, IslandUiState.touchTick, IslandUiState.showControls) { e, _, c -> e to c }
                .collect { (expanded, controls) ->
                    autoCollapse?.cancel()
                    if (expanded) {
                        autoCollapse = launch {
                            delay(if (controls) 10_000 else 8_000)
                            val cur = IslandUiState.current()
                            if (cur != null && !needsDecision(cur)) IslandUiState.collapse()
                        }
                    }
                }
        }
    }

    private fun filterVisible(
        all: List<IslandActivity>, s: IslandSettings, game: Boolean, landscape: Boolean,
    ): List<IslandActivity> {
        if (!s.enabled) return emptyList()
        if (landscape && s.hideInLandscape) return emptyList()
        return all.filter { a ->
            if (!s.allows(a)) return@filter false
            if (game) when (s.gameMode) {
                1 -> a.priority >= Priority.ALARM   // minimal: calls and alarms only
                2 -> false                          // hidden
                else -> true
            } else true
        }
    }

    private fun onVisibleChanged(list: List<IslandActivity>) {
        IslandUiState.visible.value = list
        val ui = IslandUiState
        val top = list.firstOrNull()

        val prevSelected = ui.selectedId.value
        val selectedGone = prevSelected != null && list.none { it.id == prevSelected }
        if (selectedGone) ui.selectedId.value = null

        if (top == null) {
            ui.collapse()
            lastAutoFp = null
            return
        }
        // The card that was open disappeared (banner expired, call ended...): fold back to compact
        if (selectedGone && ui.expanded.value) ui.collapse()

        // First time something that wants attention reaches the top: bring it to the front and expand
        if (top.autoExpand && top.fingerprint != lastAutoFp) {
            lastAutoFp = top.fingerprint
            ui.selectedId.value = top.id
            ui.showControls.value = false
            ui.expanded.value = true
            ui.touch()
        }
        // A ringing call turned into an active one: shrink back to the compact view
        if (top.type == ActivityType.CALL && (top.payload as? CallPayload)?.state == CallState.ACTIVE &&
            lastAutoFp != null && lastAutoFp!!.startsWith("call:RINGING")
        ) {
            lastAutoFp = top.fingerprint
            ui.collapse()
        }
        if (top.type == ActivityType.CALL && top.autoExpand) lastAutoFp = top.fingerprint
    }

    /** Never auto-collapse a ringing call, a finished timer or a ringing alarm. */
    private fun needsDecision(a: IslandActivity): Boolean = when (val p = a.payload) {
        is CallPayload -> p.state == CallState.RINGING
        is TimerPayload -> p.finished
        else -> a.priority >= Priority.ALARM
    }

    companion object {
        private const val NOTIF_ID = 4101
        const val ACTION_STOP = "com.wbcw.dynamicisland.STOP"

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, IslandOverlayService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, IslandOverlayService::class.java))
        }
    }
}
