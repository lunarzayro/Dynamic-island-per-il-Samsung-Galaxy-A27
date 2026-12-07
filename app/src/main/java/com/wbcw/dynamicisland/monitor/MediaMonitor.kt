package com.wbcw.dynamicisland.monitor

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.core.MusicPayload
import com.wbcw.dynamicisland.core.Priority
import com.wbcw.dynamicisland.service.WbcwNotificationListener
import com.wbcw.dynamicisland.util.BitmapUtils

/**
 * Mirrors the active MediaSession (Spotify, YouTube Music, any player that publishes a session).
 * Android only exposes other apps' sessions to an enabled NotificationListener, hence the dependency
 * on [WbcwNotificationListener].
 */
class MediaMonitor(ctx: Context) : Monitor(ctx) {

    private val msm = ctx.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(ctx, WbcwNotificationListener::class.java)

    private var registered = false
    private var controllers: List<MediaController> = emptyList()
    private val callbacks = mutableListOf<Pair<MediaController, MediaController.Callback>>()
    private val pausedSince = HashMap<String, Long>()

    // Album-art processing cache (avoid rescaling on every playback-state tick)
    private var lastArtSrc: Bitmap? = null
    private var lastArt: Bitmap? = null
    private var lastAccent: Int = DEFAULT_ACCENT

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> setControllers(list ?: emptyList()) }

    override fun onStart() = tryRegister()

    override fun retry() = tryRegister()

    private fun tryRegister() {
        if (!running || registered) return
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, component)
            registered = true
            setControllers(msm.getActiveSessions(component))
        } catch (_: SecurityException) {
            // Notification access not granted yet; retried when the listener connects.
        }
    }

    override fun onStop() {
        if (registered) runCatching { msm.removeOnActiveSessionsChangedListener(sessionsListener) }
        registered = false
        unregisterCallbacks()
        controllers = emptyList()
        pausedSince.clear()
        IslandRuntime.mediaController = null
        IslandHub.remove(ID)
    }

    private fun unregisterCallbacks() {
        callbacks.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
        callbacks.clear()
    }

    private fun setControllers(list: List<MediaController>) {
        unregisterCallbacks()
        controllers = list.filter { it.packageName != ctx.packageName }
        controllers.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
                override fun onSessionDestroyed() = refresh()
            }
            c.registerCallback(cb)
            callbacks += c to cb
        }
        refresh()
    }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        controllers.forEach { c ->
            if (c.playbackState?.state == PlaybackState.STATE_PAUSED) pausedSince.getOrPut(c.packageName) { now }
            else pausedSince.remove(c.packageName)
        }

        val playing = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val chosen = playing ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED &&
                now - (pausedSince[it.packageName] ?: now) < PAUSE_KEEP_MS
        }
        val md = chosen?.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""

        if (chosen == null || md == null || (title.isNullOrBlank() && artist.isBlank())) {
            IslandRuntime.mediaController = null
            IslandHub.remove(ID)
            return
        }
        IslandRuntime.mediaController = chosen

        val state = chosen.playbackState
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        val src = md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (src !== lastArtSrc) {
            lastArtSrc = src
            lastArt = src?.let { BitmapUtils.scaleDown(it) }
            lastAccent = src?.let { BitmapUtils.dominantColor(it, DEFAULT_ACCENT) } ?: DEFAULT_ACCENT
        }

        val payload = MusicPayload(
            title = title ?: "",
            artist = artist,
            art = lastArt,
            accent = lastAccent,
            isPlaying = isPlaying,
            positionMs = state?.position?.coerceAtLeast(0) ?: 0,
            durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
            updatedAtElapsed = state?.lastPositionUpdateTime?.takeIf { it > 0 } ?: now,
            speed = state?.playbackSpeed ?: 1f,
            pkg = chosen.packageName,
        )
        val pausedAt = pausedSince[chosen.packageName]
        IslandHub.post(
            IslandActivity(
                id = ID,
                type = ActivityType.MUSIC,
                priority = Priority.MUSIC,
                payload = payload,
                // Track change brings the island back even if the user swiped it away
                fingerprint = "${chosen.packageName}|$title|$artist",
                expiresAtElapsed = pausedAt?.let { it + PAUSE_KEEP_MS },
            )
        )
    }

    companion object {
        const val ID = "music"
        private const val PAUSE_KEEP_MS = 45_000L
        private const val DEFAULT_ACCENT = 0xFFB98CFF.toInt()
    }
}
