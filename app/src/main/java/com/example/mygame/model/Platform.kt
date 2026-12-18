package com.example.mygame.model

enum class PlatformKind {
    WALL,
    FLOOR,
    CEILING,
    SOLID_PLATFORM,
    ONE_WAY_PLATFORM
}

/**
 * Static level geometry. When [isOneWay] is true, the player can jump up through
 * the platform from below, land on top of it, and intentionally drop down through it.
 */
data class Platform(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val isOneWay: Boolean = false,
    val kind: PlatformKind = if (isOneWay) PlatformKind.ONE_WAY_PLATFORM else PlatformKind.SOLID_PLATFORM
) : Aabb {
    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height
}
