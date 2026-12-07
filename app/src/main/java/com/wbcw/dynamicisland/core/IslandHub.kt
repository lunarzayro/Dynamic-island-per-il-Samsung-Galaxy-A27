package com.wbcw.dynamicisland.core

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for every live activity. Monitors (battery, media, calls...) and the
 * notification router publish here; the overlay service observes [activities].
 * All mutations are marshalled to the main thread.
 */
object IslandHub {
    private val main = Handler(Looper.getMainLooper())
    private val _activities = MutableStateFlow<List<IslandActivity>>(emptyList())
    val activities: StateFlow<List<IslandActivity>> = _activities.asStateFlow()

    private val dismissed = HashMap<String, String>()
    private val expiry = HashMap<String, Runnable>()

    private val order = compareByDescending<IslandActivity> { it.priority }
        .thenByDescending { it.postedAt }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    fun get(id: String): IslandActivity? = _activities.value.firstOrNull { it.id == id }
    fun contains(id: String): Boolean = get(id) != null

    /** Insert or replace an activity (by id). Ignored if the user dismissed this exact fingerprint. */
    fun post(activity: IslandActivity) = onMain {
        if (dismissed[activity.id] == activity.fingerprint) return@onMain
        cancelExpiry(activity.id)
        val old = _activities.value.firstOrNull { it.id == activity.id }
        // Keep ordering stable for in-place updates (e.g. music progress)
        val a = if (old != null && old.fingerprint == activity.fingerprint) activity.copy(postedAt = old.postedAt) else activity
        _activities.value = (_activities.value.filter { it.id != a.id } + a).sortedWith(order)
        a.expiresAtElapsed?.let { at ->
            val r = Runnable { expiry.remove(a.id); removeInternal(a.id) }
            expiry[a.id] = r
            main.postDelayed(r, (at - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        }
    }

    /** Called by the source when the activity is genuinely over. Also forgets any dismissal. */
    fun remove(id: String) = onMain {
        dismissed.remove(id)
        cancelExpiry(id)
        removeInternal(id)
    }

    /** Called by the user (swipe up while collapsed). Hidden until the source changes the fingerprint. */
    fun dismiss(id: String) = onMain {
        val a = get(id) ?: return@onMain
        dismissed[id] = a.fingerprint
        cancelExpiry(id)
        removeInternal(id)
    }

    fun removeWhere(predicate: (IslandActivity) -> Boolean) = onMain {
        _activities.value.filter(predicate).forEach {
            dismissed.remove(it.id)
            cancelExpiry(it.id)
        }
        _activities.value = _activities.value.filterNot(predicate)
    }

    fun clearAll() = onMain {
        expiry.values.forEach(main::removeCallbacks)
        expiry.clear()
        dismissed.clear()
        _activities.value = emptyList()
    }

    private fun removeInternal(id: String) {
        if (_activities.value.any { it.id == id }) {
            _activities.value = _activities.value.filter { it.id != id }
        }
    }

    private fun cancelExpiry(id: String) {
        expiry.remove(id)?.let(main::removeCallbacks)
    }
}
