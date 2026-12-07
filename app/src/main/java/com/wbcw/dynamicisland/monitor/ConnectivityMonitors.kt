package com.wbcw.dynamicisland.monitor

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.wbcw.dynamicisland.core.GenericKind
import com.wbcw.dynamicisland.core.GenericPayload
import com.wbcw.dynamicisland.core.IslandHub

/** Base for monitors that only listen to one broadcast. */
abstract class ReceiverMonitor(ctx: Context, private val filter: IntentFilter) : Monitor(ctx) {
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onBroadcast(intent)
    }

    protected abstract fun onBroadcast(intent: Intent)
    protected open fun onExtraStart() {}
    protected open fun onExtraStop() {}

    override fun onStart() {
        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onExtraStart()
    }

    override fun onStop() {
        runCatching { ctx.unregisterReceiver(receiver) }
        onExtraStop()
    }
}

/** Silent / vibrate / ring switch. */
class RingerMonitor(ctx: Context) : ReceiverMonitor(ctx, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)) {
    override fun onBroadcast(intent: Intent) {
        val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
        val (title, variant) = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> "Silenzioso" to 0
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrazione" to 1
            AudioManager.RINGER_MODE_NORMAL -> "Suoneria" to 2
            else -> return
        }
        IslandHub.post(Activities.transient("ringer", GenericKind.RINGER, title, "Modalità audio", variant, 2500))
    }

    override fun onExtraStop() = IslandHub.remove("ringer")
}

/** Bluetooth device connect/disconnect and adapter on/off. */
class BluetoothMonitor(ctx: Context) : ReceiverMonitor(
    ctx,
    IntentFilter().apply {
        addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
    }
) {
    @Suppress("DEPRECATION")
    override fun onBroadcast(intent: Intent) {
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                // Without BLUETOOTH_CONNECT (Android 12+) the name is unavailable: degrade gracefully
                val name = runCatching { device?.name }.getOrNull() ?: "Dispositivo Bluetooth"
                val isAudio = runCatching {
                    device?.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
                }.getOrDefault(false)
                val connected = intent.action == BluetoothDevice.ACTION_ACL_CONNECTED
                IslandHub.post(
                    Activities.transient(
                        "bt", GenericKind.BLUETOOTH, name,
                        if (connected) "Connesso" else "Disconnesso",
                        variant = if (isAudio) 1 else 0, durationMs = 3500
                    )
                )
            }
            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                    BluetoothAdapter.STATE_ON ->
                        IslandHub.post(Activities.transient("bt", GenericKind.BLUETOOTH, "Bluetooth", "Attivato"))
                    BluetoothAdapter.STATE_OFF ->
                        IslandHub.post(Activities.transient("bt", GenericKind.BLUETOOTH, "Bluetooth", "Disattivato", variant = 2))
                }
            }
        }
    }

    override fun onExtraStop() = IslandHub.remove("bt")
}

/** Wi-Fi on/off and (re)connection. */
class WifiMonitor(ctx: Context) : ReceiverMonitor(ctx, IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION)) {
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)
    private var startedAt = 0L

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // The system replays the current network on registration: ignore it
            if (SystemClock.elapsedRealtime() - startedAt < 1500) return
            IslandHub.post(Activities.transient("wifi", GenericKind.WIFI, "Wi-Fi", "Connesso"))
        }
    }

    override fun onBroadcast(intent: Intent) {
        when (intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1)) {
            WifiManager.WIFI_STATE_ENABLED ->
                if (SystemClock.elapsedRealtime() - startedAt > 1500)
                    IslandHub.post(Activities.transient("wifi", GenericKind.WIFI, "Wi-Fi", "Attivato"))
            WifiManager.WIFI_STATE_DISABLED ->
                IslandHub.post(Activities.transient("wifi", GenericKind.WIFI, "Wi-Fi", "Disattivato", variant = 1))
        }
    }

    override fun onExtraStart() {
        startedAt = SystemClock.elapsedRealtime()
        val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        runCatching { cm.registerNetworkCallback(req, callback) }
    }

    override fun onExtraStop() {
        runCatching { cm.unregisterNetworkCallback(callback) }
        IslandHub.remove("wifi")
    }
}

/**
 * Personal hotspot. Uses the (hidden but still broadcast) AP state change. On One UI versions that do
 * not deliver it, the notification router also recognises the system "hotspot" notification.
 */
class HotspotMonitor(ctx: Context) : ReceiverMonitor(ctx, IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED")) {
    override fun onBroadcast(intent: Intent) {
        val state = intent.getIntExtra("wifi_state", -1)
        when (state) {
            13 -> IslandHub.post( // WIFI_AP_STATE_ENABLED
                Activities.persistent(
                    ID,
                    GenericPayload(
                        kind = GenericKind.HOTSPOT,
                        title = "Hotspot attivo",
                        subtitle = "Condivisione connessione",
                        startedAtElapsed = SystemClock.elapsedRealtime(),
                    )
                )
            )
            11, 14 -> IslandHub.remove(ID) // DISABLED / FAILED
        }
    }

    override fun onExtraStop() = IslandHub.remove(ID)

    companion object { const val ID = "hotspot" }
}
