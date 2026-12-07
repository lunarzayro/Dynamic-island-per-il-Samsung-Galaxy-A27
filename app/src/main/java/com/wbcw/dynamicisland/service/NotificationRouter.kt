package com.wbcw.dynamicisland.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.ActionButton
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.core.NotificationPayload
import com.wbcw.dynamicisland.core.Priority
import com.wbcw.dynamicisland.core.TimerKind
import com.wbcw.dynamicisland.core.TimerPayload
import com.wbcw.dynamicisland.monitor.Activities
import com.wbcw.dynamicisland.monitor.AudioRecordMonitor
import com.wbcw.dynamicisland.monitor.CallInfoStore
import com.wbcw.dynamicisland.monitor.HotspotMonitor
import com.wbcw.dynamicisland.util.BitmapUtils
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * Turns real status-bar notifications into island activities:
 *  - dialer notification  -> caller name / photo / buttons (for [CallInfoStore])
 *  - ongoing navigation, screen / voice recording, hotspot, downloads, file transfers
 *  - clock-app timers and stopwatches (mirrored from the chronometer), ringing alarms
 *  - everything else audible -> notification banner (per-app filter applies)
 *
 * Recognition of system features (screen recorder, hotspot, voice recorder) is heuristic: it relies on
 * package names and keywords and may need tuning for a given One UI version.
 */
object NotificationRouter {

    private val CLOCK_PKGS = setOf(
        "com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock"
    )
    private val NAV_PKGS = setOf(
        "com.google.android.apps.maps", "com.waze", "com.here.app.maps", "com.sygic.aura", "net.osmand", "net.osmand.plus"
    )
    private val SYSTEM_PKGS = setOf("android", "com.android.systemui", "com.android.settings")
    private val TRANSFER_PKGS = setOf("com.samsung.android.app.sharelive", "com.android.bluetooth")
    private val TRANSFER_WORDS = listOf(
        "transfer", "trasferimento", "trasferendo", "invio", "invio di", "sending", "copying", "copia", "quick share", "nearby"
    )

    private val ANSWER_WORDS = listOf("answer", "rispondi", "accept", "accetta")
    private val DECLINE_WORDS = listOf("decline", "rifiuta", "reject", "ignore", "ignora", "dismiss")
    private val HANGUP_WORDS = listOf("hang up", "hangup", "end call", "termina", "riaggancia", "chiudi")

    /** notification key -> island activity id, so removal of the notification removes the island card. */
    private val registered = ConcurrentHashMap<String, String>()
    private val callKeys = ConcurrentHashMap.newKeySet<String>()
    private val mirrorTotals = ConcurrentHashMap<String, Long>()

    private val iconCache = LruCache<String, android.graphics.Bitmap>(32)

    fun onPosted(
        sbn: StatusBarNotification,
        rankingMap: NotificationListenerService.RankingMap?,
        initial: Boolean,
    ) {
        val s = IslandRuntime.settings
        if (!IslandRuntime.serviceRunning || !s.enabled) return
        val ctx = IslandRuntime.appContext
        val pkg = sbn.packageName
        if (pkg == ctx.packageName) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val category = n.category
        val ongoing = sbn.isOngoing || (n.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val key = sbn.key

        // 1) Calls: only harvest caller info, the CallMonitor owns the activity
        if (category == Notification.CATEGORY_CALL) {
            handleCall(ctx, sbn, n, title)
            return
        }
        // 2) Media notifications: MediaMonitor owns them
        if (category == Notification.CATEGORY_TRANSPORT || extras.containsKey("android.mediaSession")) return

        // 3) Known system/ongoing kinds
        val classified = classify(ctx, sbn, n, title, ongoing)
        if (classified != null) {
            registered[key] = classified.id
            IslandHub.post(classified)
            return
        }
        // It used to be e.g. a download and no longer is (finished): drop the old card
        registered.remove(key)?.let(IslandHub::remove)

        // 4) Regular notification banner
        if (ongoing || initial) return
        if (!s.fNotifications || pkg in s.blockedPackages) return
        if (!(ctx.getSystemService(PowerManager::class.java)).isInteractive) return
        if (isSilent(sbn, rankingMap)) return

        val (messageTitle, body) = messageContent(n, title)
        if (messageTitle.isBlank() && body.isBlank()) return

        val id = "n:$key"
        registered[key] = id
        IslandHub.post(
            IslandActivity(
                id = id,
                type = ActivityType.NOTIFICATION,
                priority = Priority.TRANSIENT,
                payload = NotificationPayload(
                    key = key,
                    pkg = pkg,
                    appName = appLabel(ctx, pkg),
                    appIcon = appIcon(ctx, pkg),
                    title = messageTitle,
                    text = body,
                    intent = n.contentIntent,
                    actions = actionsOf(n),
                ),
                fingerprint = "n:$key:${sbn.postTime}",
                autoExpand = true,
                expiresAtElapsed = SystemClock.elapsedRealtime() + s.notificationSeconds * 1000L,
            )
        )
    }

    fun onRemoved(sbn: StatusBarNotification) {
        registered.remove(sbn.key)?.let(IslandHub::remove)
        mirrorTotals.remove(sbn.key)
        if (callKeys.remove(sbn.key)) {
            CallInfoStore.info = null
        }
    }

    // ------------------------------------------------------------------ calls

    private fun handleCall(ctx: Context, sbn: StatusBarNotification, n: Notification, title: String) {
        var answer: PendingIntent? = null
        var decline: PendingIntent? = null
        var hangup: PendingIntent? = null
        n.actions?.forEach { a ->
            val t = a.title?.toString()?.lowercase().orEmpty()
            when {
                ANSWER_WORDS.any(t::contains) -> answer = a.actionIntent
                DECLINE_WORDS.any(t::contains) -> decline = a.actionIntent
                HANGUP_WORDS.any(t::contains) -> hangup = a.actionIntent
            }
        }
        val photo = runCatching {
            n.getLargeIcon()?.loadDrawable(ctx)?.let { BitmapUtils.drawableToBitmap(it, 128) }
        }.getOrNull()
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        callKeys += sbn.key
        CallInfoStore.info = CallInfoStore.Info(
            name = title, subtitle = text, photo = photo, pkg = sbn.packageName,
            answer = answer, decline = decline, hangup = hangup,
        )
        CallInfoStore.onChanged?.invoke()
    }

    // --------------------------------------------------------- classification

    private fun classify(
        ctx: Context,
        sbn: StatusBarNotification,
        n: Notification,
        title: String,
        ongoing: Boolean,
    ): IslandActivity? {
        val s = IslandRuntime.settings
        val pkg = sbn.packageName
        val key = sbn.key
        val extras = n.extras
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val hay = "$title $text".lowercase()
        val category = n.category

        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val hasProgress = progressMax > 0 || indeterminate
        val showChrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val countDown = extras.getBoolean("android.chronometerCountDown", false)
        val nowElapsed = SystemClock.elapsedRealtime()
        // Notification.when is wall-clock time: convert to the elapsedRealtime base
        val whenElapsed = n.`when` + (nowElapsed - System.currentTimeMillis())

        // Clock-app timer / stopwatch, mirrored from the notification chronometer
        if (ongoing && showChrono && pkg in CLOCK_PKGS) {
            if (!s.fTimer) return null
            val payload = if (countDown) {
                val total = mirrorTotals.getOrPut(key) { max(whenElapsed - nowElapsed, 1L) }
                TimerPayload(
                    TimerKind.COUNTDOWN, title.ifBlank { "Timer" }, running = true,
                    startElapsed = 0, endElapsed = whenElapsed, totalMs = total, frozenMs = 0, controllable = false
                )
            } else {
                TimerPayload(
                    TimerKind.STOPWATCH, title.ifBlank { "Cronometro" }, running = true,
                    startElapsed = whenElapsed, endElapsed = 0, totalMs = 0, frozenMs = 0, controllable = false
                )
            }
            return IslandActivity(
                id = "clk:$key", type = ActivityType.TIMER, priority = Priority.TIMER,
                payload = payload, fingerprint = "clk:$key"
            )
        }

        // Ringing alarm
        if (category == Notification.CATEGORY_ALARM && !(ongoing && showChrono)) {
            if (!s.fAlarms) return null
            return Activities.persistent(
                "alarm:$key",
                GenericPayload(
                    GenericKind.ALARM, title.ifBlank { "Sveglia" }, text, pkg = pkg,
                    icon = appIcon(ctx, pkg), intent = n.contentIntent, actions = actionsOf(n)
                ),
                fingerprint = "alarm:$key:${sbn.postTime}",
                autoExpand = true,
            )
        }

        // Navigation
        if (ongoing && (pkg in NAV_PKGS || category == "navigation")) {
            if (!s.fNavigation) return null
            return Activities.persistent(
                "nav",
                GenericPayload(
                    GenericKind.NAVIGATION, title.ifBlank { "Navigazione" }, text, pkg = pkg,
                    icon = appIcon(ctx, pkg), intent = n.contentIntent
                )
            )
        }

        // Screen recording
        if (ongoing && isScreenRecord(pkg, hay)) {
            if (!s.fScreenRec) return null
            return Activities.persistent(
                "screenrec",
                GenericPayload(
                    GenericKind.SCREEN_REC, "Registrazione schermo", text.ifBlank { appLabel(ctx, pkg) },
                    pkg = pkg, intent = n.contentIntent,
                    startedAtElapsed = if (showChrono) whenElapsed else nowElapsed,
                    actions = actionsOf(n)
                )
            )
        }

        // Voice recorder (richer than the generic microphone indicator, same id)
        if (ongoing && isVoiceRecorder(pkg)) {
            if (!s.fAudioRec) return null
            return Activities.persistent(
                AudioRecordMonitor.ID,
                GenericPayload(
                    GenericKind.AUDIO_REC, "Registrazione audio", appLabel(ctx, pkg), pkg = pkg,
                    intent = n.contentIntent,
                    startedAtElapsed = if (showChrono) whenElapsed else nowElapsed,
                    actions = actionsOf(n)
                ),
                fingerprint = "audiorec:notif"
            )
        }

        // Hotspot (fallback when the AP-state broadcast is not delivered)
        if (ongoing && pkg in SYSTEM_PKGS + "com.samsung.android.app.sidegesturepad" &&
            (hay.contains("hotspot") || hay.contains("tethering") || hay.contains("condivisione"))
        ) {
            if (!s.fHotspot) return null
            return Activities.persistent(
                HotspotMonitor.ID,
                GenericPayload(
                    GenericKind.HOTSPOT, "Hotspot attivo", text, pkg = pkg, intent = n.contentIntent,
                    startedAtElapsed = nowElapsed
                )
            )
        }

        // Downloads / file transfers
        if (hasProgress && (ongoing || category == Notification.CATEGORY_PROGRESS)) {
            val isTransfer = pkg in TRANSFER_PKGS || TRANSFER_WORDS.any(hay::contains)
            if (isTransfer && !s.fTransfers) return null
            if (!isTransfer && !s.fDownloads) return null
            val progress = if (!indeterminate && progressMax > 0)
                extras.getInt(Notification.EXTRA_PROGRESS, 0).toFloat() / progressMax else null
            return Activities.persistent(
                (if (isTransfer) "tr:" else "dl:") + key,
                GenericPayload(
                    if (isTransfer) GenericKind.TRANSFER else GenericKind.DOWNLOAD,
                    title.ifBlank { appLabel(ctx, pkg) }, text, progress = progress, pkg = pkg,
                    icon = appIcon(ctx, pkg), intent = n.contentIntent, actions = actionsOf(n)
                )
            )
        }
        return null
    }

    private fun isScreenRecord(pkg: String, hay: String): Boolean =
        pkg.contains("screenrecord") || pkg.contains("smartcapture") ||
            hay.contains("screen record") || hay.contains("registrazione schermo") ||
            hay.contains("registrazione dello schermo")

    private fun isVoiceRecorder(pkg: String): Boolean =
        pkg == "com.sec.android.app.voicenote" || pkg == "com.google.android.apps.recorder" ||
            (pkg.contains("recorder") && !pkg.contains("screen"))

    // ---------------------------------------------------------------- helpers

    private fun isSilent(sbn: StatusBarNotification, rankingMap: NotificationListenerService.RankingMap?): Boolean {
        val rank = NotificationListenerService.Ranking()
        return rankingMap != null && rankingMap.getRanking(sbn.key, rank) &&
            rank.importance < NotificationManager.IMPORTANCE_DEFAULT
    }

    /** Returns (title, body). For chats the last message and, in groups, its sender. */
    @Suppress("DEPRECATION")
    private fun messageContent(n: Notification, title: String): Pair<String, String> {
        val extras = n.extras
        // Chats: use the AndroidX parser (the platform one is hidden API)
        val style = androidx.core.app.NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val last = style?.messages?.lastOrNull()
        if (style != null && last != null) {
            val sender = last.person?.name?.toString()
            val body = last.text?.toString().orEmpty()
            return title to if (style.isGroupConversation && !sender.isNullOrBlank()) "$sender: $body" else body
        }
        val body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull()?.toString()
            ?: ""
        return title to body
    }

    /** Up to two real notification buttons (reply-style actions with text input are skipped). */
    private fun actionsOf(n: Notification): List<ActionButton> =
        n.actions.orEmpty()
            .filter { it.actionIntent != null && !it.title.isNullOrBlank() && it.remoteInputs.isNullOrEmpty() }
            .take(2)
            .map { ActionButton(it.title.toString(), it.actionIntent) }

    private fun appLabel(ctx: Context, pkg: String): String = runCatching {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun appIcon(ctx: Context, pkg: String): android.graphics.Bitmap? {
        iconCache.get(pkg)?.let { return it }
        val bmp = runCatching {
            BitmapUtils.drawableToBitmap(ctx.packageManager.getApplicationIcon(pkg), 96)
        }.getOrNull()
        if (bmp != null) iconCache.put(pkg, bmp)
        return bmp
    }
}
