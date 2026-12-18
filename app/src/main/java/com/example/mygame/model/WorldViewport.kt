package com.example.mygame.model

import kotlin.math.min

/**
 * Virtual coordinate system constants for rooms.
 * All physics and level geometry operate in logical 1280x720 world units,
 * scaled uniformly to fit any smartphone aspect ratio without distortion.
 */
object WorldConfig {
    const val WORLD_WIDTH = 1280f
    const val WORLD_HEIGHT = 720f
}

/**
 * Maps logical world coordinates (1280x720) to physical screen pixels
 * while preserving the 16:9 aspect ratio via uniform scaling and centering.
 */
class WorldViewport {
    var screenWidth: Int = WorldConfig.WORLD_WIDTH.toInt()
        private set
    var screenHeight: Int = WorldConfig.WORLD_HEIGHT.toInt()
        private set
    var scale: Float = 1f
        private set
    var offsetX: Float = 0f
        private set
    var offsetY: Float = 0f
        private set

    val contentLeft: Float
        get() = offsetX
    val contentTop: Float
        get() = offsetY
    val contentRight: Float
        get() = offsetX + WorldConfig.WORLD_WIDTH * scale
    val contentBottom: Float
        get() = offsetY + WorldConfig.WORLD_HEIGHT * scale

    fun update(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        screenWidth = width
        screenHeight = height

        val scaleX = width.toFloat() / WorldConfig.WORLD_WIDTH
        val scaleY = height.toFloat() / WorldConfig.WORLD_HEIGHT
        scale = min(scaleX, scaleY)

        offsetX = (width - WorldConfig.WORLD_WIDTH * scale) * 0.5f
        offsetY = (height - WorldConfig.WORLD_HEIGHT * scale) * 0.5f
    }

    fun worldToScreenX(worldX: Float): Float = offsetX + worldX * scale
    fun worldToScreenY(worldY: Float): Float = offsetY + worldY * scale
    fun screenToWorldX(screenX: Float): Float = (screenX - offsetX) / scale
    fun screenToWorldY(screenY: Float): Float = (screenY - offsetY) / scale
}
