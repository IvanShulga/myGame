package com.example.mygame.model

enum class HazardType {
    LASER_SPIKES,
    ENERGY_PLATE
}

/**
 * Static environmental hazard placed on floors or platforms that deals contact damage.
 */
data class Hazard(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val damage: Int = 15,
    val type: HazardType = HazardType.LASER_SPIKES
) : Aabb {
    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height
}
