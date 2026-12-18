package com.example.mygame.model

class Projectile(
    var x: Float,
    var y: Float,
    val width: Float = 24f,
    val height: Float = 8f,
    val vx: Float,
    val vy: Float = 0f,
    val damage: Int = 20,
    val fromPlayer: Boolean = true,
    var isActive: Boolean = true,
    var lifeTime: Float = 0f,
    val maxLifeTime: Float = 2.0f
) : Aabb {
    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height
}
