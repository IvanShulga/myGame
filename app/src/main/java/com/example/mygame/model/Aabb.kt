package com.example.mygame.model

/**
 * Axis-Aligned Bounding Box contract shared by world entities,
 * platforms, projectiles, and future enemies/hazards.
 */
interface Aabb {
    val left: Float
    val top: Float
    val right: Float
    val bottom: Float

    val centerX: Float
        get() = (left + right) * 0.5f

    val centerY: Float
        get() = (top + bottom) * 0.5f

    fun intersects(other: Aabb): Boolean {
        return left < other.right &&
            right > other.left &&
            top < other.bottom &&
            bottom > other.top
    }
}
