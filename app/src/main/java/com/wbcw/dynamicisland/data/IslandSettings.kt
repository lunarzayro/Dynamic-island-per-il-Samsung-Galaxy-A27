package com.wbcw.dynamicisland.data

import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandActivity
import kotlinx.serialization.Serializable

/** Every user-tunable value. Persisted as a single JSON string (see [SettingsRepository]). */
@Serializable
data class IslandSettings(
    val enabled: Boolean = false,
    val alwaysOn: Boolean = false,
    /** Shows a purple outline + crosshair so the pill can be aligned with the camera hole. */
    val calibration: Boolean = false,

    // ---- Geometry (dp) ----
    val collapsedWidthDp: Int = 120,
    val collapsedHeightDp: Int = 32,
    /** Dead zone in the middle of the compact island, kept free for the camera hole. */
    val cameraGapDp: Int = 34,
    val expandedWidthDp: Int = 360,
    val expandedHeightPct: Int = 100,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 0,
    val cornerExpandedDp: Int = 36,

    // ---- Look ----
    /** 0 = black, 1 = auto (black in dark mode, white in light mode), 2 = glass */
    val islandTheme: Int = 0,
    val accentColor: Long = 0xFF9B5CFF,
    val opacityPct: Int = 100,

    // ---- Animations ----
    /** 0 = elastic, 1 = soft, 2 = sober/fast */
    val animStyle: Int = 0,
    val animSpeedPct: Int = 100,
    val bouncePct: Int = 55,
    val liquidEffect: Boolean = true,
    val blurEffect: Boolean = true,
    val haptics: Boolean = true,
    val waveform: Boolean = true,

    // ---- Features ----
    val fMusic: Boolean = true,
    val fCalls: Boolean = true,
    val fTimer: Boolean = true,
    val fCharging: Boolean = true,
    val fNotifications: Boolean = true,
    val fNavigation: Boolean = true,
    val fAudioRec: Boolean = true,
    val fScreenRec: Boolean = true,
    val fRinger: Boolean = true,
    val fHotspot: Boolean = true,
    val fBluetooth: Boolean = true,
    val fWifi: Boolean = true,
    val fAlarms: Boolean = true,
    val fCalendar: Boolean = true,
    val fDownloads: Boolean = true,
    val fTransfers: Boolean = true,

    // ---- Behaviour ----
    val notificationSeconds: Int = 5,
    val blockedPackages: Set<String> = emptySet(),
    /** 0 = normal, 1 = minimal (calls and alarms only), 2 = hidden while a game is in foreground */
    val gameMode: Int = 0,
    val hideInLandscape: Boolean = true,
) {
    /**
     * Starting values for the Samsung Galaxy A27 5G (6.7" FHD+ AMOLED 120 Hz, punch-hole front camera,
     * Android 16 / One UI 8.5). Samsung does not publish the hole position, so these are estimates:
     * use the calibration mode to fine-tune offsets and size on the real device.
     */
    fun withA27Preset() = copy(
        collapsedWidthDp = 120,
        collapsedHeightDp = 32,
        cameraGapDp = 34,
        expandedWidthDp = 360,
        expandedHeightPct = 100,
        offsetXDp = 0,
        offsetYDp = 0,
        cornerExpandedDp = 36,
    )

    /** Features that require the notification listener to be useful. */
    fun allows(a: IslandActivity): Boolean = when (a.type) {
        ActivityType.CALL -> fCalls
        ActivityType.MUSIC -> fMusic
        ActivityType.TIMER -> fTimer
        ActivityType.CHARGING -> fCharging
        ActivityType.NOTIFICATION -> fNotifications
        ActivityType.GENERIC -> when ((a.payload as GenericPayload).kind) {
            GenericKind.NAVIGATION -> fNavigation
            GenericKind.AUDIO_REC -> fAudioRec
            GenericKind.SCREEN_REC -> fScreenRec
            GenericKind.DOWNLOAD -> fDownloads
            GenericKind.TRANSFER -> fTransfers
            GenericKind.RINGER -> fRinger
            GenericKind.HOTSPOT -> fHotspot
            GenericKind.BLUETOOTH -> fBluetooth
            GenericKind.WIFI -> fWifi
            GenericKind.ALARM -> fAlarms
            GenericKind.CALENDAR -> fCalendar
        }
    }
}
