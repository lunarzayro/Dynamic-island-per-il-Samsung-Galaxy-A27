package com.wbcw.dynamicisland.util

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.wbcw.dynamicisland.service.WbcwNotificationListener

/** Every permission the app can use, with how to check and request it. */
enum class Perm(
    val title: String,
    val why: String,
    val required: Boolean,
    val runtime: Array<String> = emptyArray(),
) {
    OVERLAY("Mostra sopra altre app", "Disegna l'isola in cima allo schermo.", true),
    NOTIF_ACCESS(
        "Accesso alle notifiche",
        "Notifiche, musica (controlli multimediali), navigazione, download, registrazioni e timer dell'app Orologio.",
        true,
    ),
    POST_NOTIF(
        "Notifica del servizio",
        "Mostra la notifica discreta del servizio e l'avviso di batteria carica.",
        false,
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray(),
    ),
    PHONE(
        "Telefono",
        "Rileva chiamate in arrivo e in corso; permette di rispondere e terminare dall'isola.",
        false,
        arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS),
    ),
    CALENDAR("Calendario", "Mostra i prossimi eventi nei 10 minuti prima dell'inizio.", false, arrayOf(Manifest.permission.READ_CALENDAR)),
    BLUETOOTH(
        "Bluetooth (nome dispositivo)",
        "Mostra il nome delle cuffie e dei dispositivi che si connettono.",
        false,
        if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_CONNECT) else emptyArray(),
    ),
    USAGE("Accesso all'utilizzo", "Serve solo per la modalità gioco: riconosce se in primo piano c'è un gioco.", false),
    BATTERY_OPT(
        "Ignora ottimizzazione batteria",
        "Evita che One UI chiuda il servizio in background.",
        false,
    );

    /** Permissions of this kind that are granted by the platform on this Android version. */
    val applicable: Boolean get() = when (this) {
        POST_NOTIF -> Build.VERSION.SDK_INT >= 33
        BLUETOOTH -> Build.VERSION.SDK_INT >= 31
        else -> true
    }
}

object Permissions {

    fun isGranted(ctx: Context, p: Perm): Boolean = when (p) {
        Perm.OVERLAY -> Settings.canDrawOverlays(ctx)
        Perm.NOTIF_ACCESS -> NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        Perm.USAGE -> usageGranted(ctx)
        Perm.BATTERY_OPT -> ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
        else -> !p.applicable || p.runtime.all { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun usageGranted(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29)
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else
            @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Intent for permissions that live in a system settings screen (null for runtime ones). */
    fun settingsIntent(ctx: Context, p: Perm): Intent? = when (p) {
        Perm.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
        Perm.NOTIF_ACCESS -> notificationAccessIntent(ctx)
        Perm.USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        Perm.BATTERY_OPT -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
        else -> null
    }

    private fun notificationAccessIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(ctx, WbcwNotificationListener::class.java).flattenToString(),
            )
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }

    /** The "App info" screen, where Android 13+ hides the "Allow restricted settings" menu for sideloaded apps. */
    fun appInfoIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun missingRequired(ctx: Context): List<Perm> = Perm.entries.filter { it.required && !isGranted(ctx, it) }
}
