package com.wbcw.dynamicisland.monitor

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.wbcw.dynamicisland.core.ActivityType
import com.wbcw.dynamicisland.core.CallPayload
import com.wbcw.dynamicisland.core.CallState
import com.wbcw.dynamicisland.core.IslandActivity
import com.wbcw.dynamicisland.core.IslandHub
import com.wbcw.dynamicisland.core.Priority

/** Caller details harvested from the dialer's call notification (name + contact photo + buttons). */
object CallInfoStore {
    data class Info(
        val name: String,
        val subtitle: String,
        val photo: Bitmap?,
        val pkg: String?,
        val answer: PendingIntent?,
        val decline: PendingIntent?,
        val hangup: PendingIntent?,
    )

    @Volatile var info: Info? = null
    @Volatile var onChanged: (() -> Unit)? = null
}

/**
 * Detects incoming / ongoing calls through TelephonyCallback (API 31+) or PhoneStateListener.
 * Name and photo come from the dialer notification (no contacts permission needed).
 * Answer / end use TelecomManager (ANSWER_PHONE_CALLS) with the notification buttons as fallback.
 */
class CallMonitor(ctx: Context) : Monitor(ctx) {

    private val tm = ctx.getSystemService(TelephonyManager::class.java)
    private val audio = ctx.getSystemService(AudioManager::class.java)

    private var registered = false
    private var state = TelephonyManager.CALL_STATE_IDLE
    private var activeStart = 0L
    private var telephonyCallback: Any? = null
    private var legacyListener: Any? = null

    private val micReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (state == TelephonyManager.CALL_STATE_OFFHOOK) publish()
        }
    }

    override fun onStart() {
        CallInfoStore.onChanged = { if (state != TelephonyManager.CALL_STATE_IDLE) publish() }
        ContextCompat.registerReceiver(
            ctx, micReceiver, IntentFilter(AudioManager.ACTION_MICROPHONE_MUTE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        register()
    }

    override fun retry() = register()

    @SuppressLint("MissingPermission")
    private fun register() {
        if (!running || registered) return
        if (ctx.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) registerModern() else registerLegacy()
        registered = true
    }

    @RequiresApi(Build.VERSION_CODES.S)
    @SuppressLint("MissingPermission")
    private fun registerModern() {
        val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) = handle(state)
        }
        tm.registerTelephonyCallback(ctx.mainExecutor, cb)
        telephonyCallback = cb
    }

    @Suppress("DEPRECATION")
    private fun registerLegacy() {
        val l = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) = handle(state)
        }
        tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
        legacyListener = l
    }

    override fun onStop() {
        CallInfoStore.onChanged = null
        runCatching { ctx.unregisterReceiver(micReceiver) }
        if (registered) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
            } else {
                @Suppress("DEPRECATION")
                (legacyListener as? PhoneStateListener)?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
            }
        }
        registered = false
        telephonyCallback = null
        legacyListener = null
        state = TelephonyManager.CALL_STATE_IDLE
        IslandHub.remove(ID)
    }

    private fun handle(newState: Int) {
        val prev = state
        state = newState
        when (newState) {
            TelephonyManager.CALL_STATE_IDLE -> IslandHub.remove(ID)
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (prev != TelephonyManager.CALL_STATE_OFFHOOK) activeStart = SystemClock.elapsedRealtime()
                publish()
            }
            TelephonyManager.CALL_STATE_RINGING -> publish()
        }
    }

    private fun publish() {
        val ringing = state == TelephonyManager.CALL_STATE_RINGING
        val callState = if (ringing) CallState.RINGING else CallState.ACTIVE
        val info = CallInfoStore.info
        val name = info?.name?.takeIf { it.isNotBlank() }
            ?: if (ringing) "Chiamata in arrivo" else "Chiamata in corso"
        IslandHub.post(
            IslandActivity(
                id = ID,
                type = ActivityType.CALL,
                priority = Priority.CALL,
                payload = CallPayload(
                    state = callState,
                    name = name,
                    subtitle = info?.subtitle?.takeIf { it.isNotBlank() }
                        ?: if (ringing) "Telefono" else "Chiamata in corso",
                    photo = info?.photo,
                    startedAtElapsed = activeStart,
                    micMuted = audio.isMicrophoneMute,
                    pkg = info?.pkg,
                ),
                fingerprint = "call:$callState",
                autoExpand = ringing,
            )
        )
    }

    companion object {
        const val ID = "call"

        private fun granted(ctx: Context, perm: String) =
            ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

        @Suppress("DEPRECATION")
        @SuppressLint("MissingPermission")
        fun answer(ctx: Context) {
            if (granted(ctx, Manifest.permission.ANSWER_PHONE_CALLS)) {
                try {
                    ctx.getSystemService(TelecomManager::class.java).acceptRingingCall()
                    return
                } catch (_: SecurityException) { /* fall through */ }
            }
            CallInfoStore.info?.answer?.let { runCatching { it.send() } }
        }

        /** Ends an ongoing call or rejects a ringing one. */
        @Suppress("DEPRECATION")
        @SuppressLint("MissingPermission")
        fun end(ctx: Context) {
            if (granted(ctx, Manifest.permission.ANSWER_PHONE_CALLS)) {
                try {
                    if (ctx.getSystemService(TelecomManager::class.java).endCall()) return
                } catch (_: SecurityException) { /* fall through */ }
            }
            val info = CallInfoStore.info
            (info?.decline ?: info?.hangup)?.let { runCatching { it.send() } }
        }

        /** Not every dialer lets third-party apps change the mute state; the indicator always reflects the real state. */
        fun toggleMute(ctx: Context) {
            val am = ctx.getSystemService(AudioManager::class.java)
            runCatching { am.isMicrophoneMute = !am.isMicrophoneMute }
        }
    }
}
