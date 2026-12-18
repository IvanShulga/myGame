package com.example.mygame.model

data class CloneCapsule(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
) : Aabb {
    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height
}

data class ExitGate(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    var isOpen: Boolean = false
) : Aabb {
    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height
}

class Room(
    val sectorNumber: Int,
    val name: String,
    val width: Float,
    val height: Float,
    val spawnX: Float,
    val spawnY: Float,
    val platforms: List<Platform>,
    val cloneCapsule: CloneCapsule,
    val exitGate: ExitGate
)

object RoomFactory {
    /**
     * Iteration 1 test chamber: enclosed ship sector with 5 platforms at varied heights
     * (2 solid bulkheads + 3 thin one-way catwalks), damaged clone capsule on the left,
     * and locked exit airlock on the right.
     */
    fun createTestSector(): Room {
        val w = WorldConfig.WORLD_WIDTH
        val h = WorldConfig.WORLD_HEIGHT
        val wallThickness = 48f
        val ceilingHeight = 48f
        val floorY = 640f
        val floorHeight = h - floorY

        val platforms = listOf(
            // Enclosing walls, ceiling, and floor
            Platform(0f, 0f, wallThickness, h, isOneWay = false, kind = PlatformKind.WALL),
            Platform(w - wallThickness, 0f, wallThickness, h, isOneWay = false, kind = PlatformKind.WALL),
            Platform(0f, 0f, w, ceilingHeight, isOneWay = false, kind = PlatformKind.CEILING),
            Platform(0f, floorY, w, floorHeight, isOneWay = false, kind = PlatformKind.FLOOR),

            // 5 interior platforms (mix of solid and thin isOneWay platforms)
            // 1. Low-left thin catwalk (drop-through testable)
            Platform(240f, 530f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            // 2. Mid-center solid deck bulkhead (blocks from below & sides)
            Platform(520f, 435f, 240f, 28f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            // 3. Low-right thin catwalk
            Platform(830f, 530f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            // 4. Upper-left thin catwalk (drops neatly onto low-left)
            Platform(220f, 325f, 220f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            // 5. Upper-right solid maintenance platform
            Platform(840f, 325f, 220f, 24f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM)
        )

        val cloneCapsule = CloneCapsule(
            x = 84f,
            y = floorY - 116f,
            width = 76f,
            height = 116f
        )

        val exitGate = ExitGate(
            x = w - wallThickness - 84f,
            y = floorY - 140f,
            width = 84f,
            height = 140f,
            isOpen = false
        )

        return Room(
            sectorNumber = 1,
            name = "Камера клонування",
            width = w,
            height = h,
            spawnX = 110f,
            spawnY = floorY - 64f,
            platforms = platforms,
            cloneCapsule = cloneCapsule,
            exitGate = exitGate
        )
    }
}
