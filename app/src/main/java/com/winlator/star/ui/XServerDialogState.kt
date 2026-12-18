package com.winlator.star.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Store-port shim.
 *
 * Bannerlator's real XServerDialogState is the whole in-game UI hub and reaches into its cast /
 * reshade / controller-test modules. The port only needs the achievement pill queue, so this file
 * exposes exactly that surface (same names, same shapes) and nothing else.
 */
object XServerDialogState {

    data class AchievementPill(
        val id: Long,
        val name: String,
        val description: String?,
        val iconPath: String?,
    )

    private val _achievementPills = MutableStateFlow<List<AchievementPill>>(emptyList())
    val achievementPills: StateFlow<List<AchievementPill>> = _achievementPills

    private var nextPillId = 1L

    /** Called by AchievementWatcher / SteamAchievementStore when an achievement unlocks in-game. */
    fun showAchievementToast(name: String, description: String?, iconPath: String?) {
        val pill = AchievementPill(nextPillId++, name, description, iconPath)
        _achievementPills.value = _achievementPills.value + pill
    }

    /** Called by the overlay once a pill's ~4.5 s lifecycle ends. */
    fun removeAchievementPill(id: Long) {
        _achievementPills.value = _achievementPills.value.filterNot { it.id == id }
    }
}
