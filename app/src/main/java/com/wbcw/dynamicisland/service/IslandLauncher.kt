package com.wbcw.dynamicisland.service

import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.telecom.TelecomManager
import com.wbcw.dynamicisland.MainActivity
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.CallPayload
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.MusicPayload
import com.wbcw.dynamicisland.core.NotificationPayload

/** Opens the app / screen linked to an activity. */
object IslandLauncher {

    fun send(ctx: Context, pi: PendingIntent) {
        try {
            // Android 14+: the sender must opt in to let the PendingIntent start an activity while we are
            // in the background. The visible overlay window makes this legitimate.
            val options = if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            } else null
            pi.send(ctx, 0, null, null, null, null, options)
        } catch (_: PendingIntent.CanceledException) {
        } catch (_: SecurityException) {
        }
    }

    fun start(ctx: Context, intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

    fun launchPackage(ctx: Context, pkg: String?): Boolean {
        if (pkg == null) return false
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return start(ctx, intent)
    }

    fun openFor(ctx: Context, a: IslandActivity) {
        when (val p = a.payload) {
            is NotificationPayload -> {
                val pi = p.intent
                if (pi != null) send(ctx, pi) else launchPackage(ctx, p.pkg)
            }
            is MusicPayload -> launchPackage(ctx, p.pkg)
            is CallPayload -> {
                if (!launchPackage(ctx, p.pkg)) {
                    val dialer = ctx.getSystemService(TelecomManager::class.java).defaultDialerPackage
                    if (!launchPackage(ctx, dialer)) start(ctx, Intent(Intent.ACTION_DIAL))
                }
            }
            is GenericPayload -> openGeneric(ctx, p)
            else -> when (a.type) {
                ActivityType.CHARGING -> start(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
                ActivityType.TIMER -> start(ctx, Intent(AlarmClock.ACTION_SHOW_TIMERS))
                else -> start(ctx, Intent(ctx, MainActivity::class.java))
            }
        }
    }

    private fun openGeneric(ctx: Context, p: GenericPayload) {
        p.intent?.let { send(ctx, it); return }
        if (launchPackage(ctx, p.pkg)) return
        val fallback = when (p.kind) {
            GenericKind.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            GenericKind.WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
            GenericKind.HOTSPOT -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            GenericKind.RINGER -> Intent(Settings.ACTION_SOUND_SETTINGS)
            GenericKind.ALARM -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            GenericKind.CALENDAR -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            GenericKind.AUDIO_REC, GenericKind.SCREEN_REC, GenericKind.NAVIGATION,
            GenericKind.DOWNLOAD, GenericKind.TRANSFER -> Intent(ctx, MainActivity::class.java)
        }
        start(ctx, fallback)
    }
}
