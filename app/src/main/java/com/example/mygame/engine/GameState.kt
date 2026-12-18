package com.example.mygame.engine

import com.example.mygame.model.Enemy
import com.example.mygame.model.MutationType
import com.example.mygame.model.Player
import com.example.mygame.model.Projectile
import com.example.mygame.model.Room
import com.example.mygame.model.UpgradeModule

enum class GamePhase {
    START_MENU,
    PLAYING,
    PAUSED,
    MODULE_DRAFT,
    CLONE_REBIRTH,
    VICTORY
}

/**
 * Central mutable state snapshot of the current roguelike run.
 */
class GameState(
    var phase: GamePhase,
    var room: Room,
    val player: Player,
    val enemies: MutableList<Enemy> = mutableListOf(),
    val projectiles: MutableList<Projectile> = mutableListOf(),
    var cloneNumber: Int = 1,
    var activeMutation: MutationType,
    var nextMutationPreview: MutationType = activeMutation,
    val activeModules: MutableList<UpgradeModule> = mutableListOf(),
    var draftOptions: List<UpgradeModule> = emptyList(),
    var pendingNextSector: Int = 2,
    var elapsedTime: Float = 0f
) {
    val isPaused: Boolean
        get() = phase == GamePhase.PAUSED

    val activeBoss: Enemy?
        get() = enemies.firstOrNull { it.isBoss && it.isAlive }
}
