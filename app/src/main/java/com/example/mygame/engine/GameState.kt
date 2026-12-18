package com.example.mygame.engine

import com.example.mygame.model.Enemy
import com.example.mygame.model.Player
import com.example.mygame.model.Projectile
import com.example.mygame.model.Room

/**
 * Central mutable state snapshot of the current run.
 * Designed to be extended with active modules, mutations, and boss state
 * in Iteration 3 without breaking GameWorld or GameRenderer boundaries.
 */
class GameState(
    var room: Room,
    val player: Player,
    val enemies: MutableList<Enemy> = mutableListOf(),
    val projectiles: MutableList<Projectile> = mutableListOf(),
    var isPaused: Boolean = false,
    var elapsedTime: Float = 0f
)
