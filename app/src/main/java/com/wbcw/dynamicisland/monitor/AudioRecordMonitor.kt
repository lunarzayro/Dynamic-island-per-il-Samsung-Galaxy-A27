package com.wbcw.dynamicisland.monitor

import android.content.Context
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandHub

/**
 * Generic "microphone in use" indicator based on AudioRecordingCallback.
 * Android does not tell us which app is recording; when a voice-recorder notification is present
 * the router publishes the richer version under the same id and this monitor stays out of the way.
 */
class AudioRecordMonitor(ctx: Context) : Monitor(ctx) {

    private val am = ctx.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private val callback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) = handle(configs)
    }

    override fun onStart() {
        am.registerAudioRecordingCallback(callback, handler)
        handle(am.activeRecordingConfigurations)
    }

    override fun onStop() {
        runCatching { am.unregisterAudioRecordingCallback(callback) }
        if (IslandHub.get(ID)?.fingerprint == FP) IslandHub.remove(ID)
    }

    private fun handle(configs: List<AudioRecordingConfiguration>) {
        val inCall = IslandHub.contains(CallMonitor.ID)
        val active = configs.any { !it.isClientSilenced && it.clientAudioSource !in IGNORED_SOURCES } && !inCall
        val existing = IslandHub.get(ID)
        if (active) {
            if (existing == null) {
                IslandHub.post(
                    Activities.persistent(
                        ID,
                        GenericPayload(
                            kind = GenericKind.AUDIO_REC,
                            title = "Microfono in uso",
                            subtitle = "Registrazione audio",
                            startedAtElapsed = SystemClock.elapsedRealtime(),
                        ),
                        fingerprint = FP,
                    )
                )
            }
        } else if (existing?.fingerprint == FP) {
            IslandHub.remove(ID)
        }
    }

    companion object {
        const val ID = "audiorec"
        private const val FP = "audiorec:mic"
        // Hotword / echo reference / radio tuner: internal sources, not user-facing recording
        private val IGNORED_SOURCES = setOf(1999, 1998, 1997)
    }
}
