package com.wbcw.dynamicisland.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** Settings store: one JSON blob in SharedPreferences, exposed as a StateFlow. */
class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("wbcw_settings", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _flow = MutableStateFlow(load())
    val flow: StateFlow<IslandSettings> = _flow.asStateFlow()
    val value: IslandSettings get() = _flow.value

    @Synchronized
    fun update(block: (IslandSettings) -> IslandSettings) {
        val next = block(_flow.value)
        if (next == _flow.value) return
        _flow.value = next
        prefs.edit().putString(KEY, json.encodeToString(IslandSettings.serializer(), next)).apply()
    }

    private fun load(): IslandSettings = try {
        prefs.getString(KEY, null)
            ?.let { json.decodeFromString(IslandSettings.serializer(), it) }
            ?: IslandSettings()
    } catch (_: Exception) {
        IslandSettings()
    }

    private companion object { const val KEY = "settings_json" }
}
