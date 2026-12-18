package com.example.mygame.engine

import com.example.mygame.model.Player
import com.example.mygame.model.Projectile
import com.example.mygame.model.Room

/**
 * Central mutable state snapshot of the current run.
 * Designed to be extended with enemies, hazards, active modules, and mutations
 * in subsequent iterations without breaking GameWorld or GameRenderer boundaries.
 */
class GameState(
    var room: Room,
    val player: Player,
    val projectiles: MutableList<Projectile> = mutableListOf(),
    var isPaused: Boolean = false,
    var elapsedTime: Float = 0f
)
