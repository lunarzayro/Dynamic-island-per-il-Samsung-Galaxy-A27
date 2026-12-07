package com.wbcw.dynamicisland.core

import kotlinx.coroutines.flow.MutableStateFlow

/** UI state of the real overlay island (shared by the service and its gesture callbacks). */
object IslandUiState {
    val expanded = MutableStateFlow(false)
    val selectedId = MutableStateFlow<String?>(null)
    val showControls = MutableStateFlow(false)

    /** Activities currently allowed to be displayed (already filtered by settings, game mode, ...). */
    val visible = MutableStateFlow<List<IslandActivity>>(emptyList())

    /** Bumped on every user interaction; resets the auto-collapse timer. */
    val touchTick = MutableStateFlow(0)

    fun touch() { touchTick.value = touchTick.value + 1 }

    fun current(): IslandActivity? {
        val list = visible.value
        val id = selectedId.value
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    fun collapse() {
        expanded.value = false
        showControls.value = false
    }
}
