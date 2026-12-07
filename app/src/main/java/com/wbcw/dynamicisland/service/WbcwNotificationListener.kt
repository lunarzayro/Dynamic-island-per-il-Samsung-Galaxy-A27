package com.wbcw.dynamicisland.service

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.wbcw.dynamicisland.core.IslandRuntime

/**
 * Required by Android to read notifications and other apps' MediaSessions.
 * Everything is forwarded to [NotificationRouter] / [com.wbcw.dynamicisland.monitor.MediaMonitor].
 */
class WbcwNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        IslandRuntime.listenerConnected.value = true
        replayActive()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        IslandRuntime.listenerConnected.value = false
        if (IslandRuntime.settings.enabled) {
            runCatching { requestRebind(ComponentName(this, WbcwNotificationListener::class.java)) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        NotificationRouter.onPosted(sbn, rankingMap, initial = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        NotificationRouter.onRemoved(sbn)
    }

    companion object {
        @Volatile private var instance: WbcwNotificationListener? = null

        /** Re-process ongoing notifications (navigation, downloads, timers...) already in the shade. */
        fun replayActive() {
            val l = instance ?: return
            runCatching {
                val ranking = l.currentRanking
                l.activeNotifications?.forEach { NotificationRouter.onPosted(it, ranking, initial = true) }
            }
        }
    }
}
