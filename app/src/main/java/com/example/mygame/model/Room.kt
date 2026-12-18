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

data class EscapePod(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    var isActive: Boolean = false
) : Aabb {
    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height
}

class Room(
    val sectorNumber: Int,
    val totalSectors: Int,
    val name: String,
    val width: Float,
    val height: Float,
    val spawnX: Float,
    val spawnY: Float,
    val platforms: List<Platform>,
    val hazards: List<Hazard>,
    val initialEnemies: List<Enemy>,
    val cloneCapsule: CloneCapsule,
    val exitGate: ExitGate? = null,
    val escapePod: EscapePod? = null
)

object RoomFactory {
    const val TOTAL_SECTORS = 4

    private const val WALL_THICKNESS = 48f
    private const val CEILING_HEIGHT = 48f
    private const val FLOOR_Y = 640f

    fun createSector(sectorNumber: Int): Room = when (sectorNumber) {
        1 -> createSector1()
        2 -> createSector2()
        3 -> createSector3()
        4 -> createSector4()
        else -> createSector1()
    }

    /**
     * Sector 1: Introductory combat chamber with 2 MELEE patrol drones.
     */
    private fun createSector1(): Room {
        val platforms = baseShellPlatforms() + listOf(
            Platform(240f, 530f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(520f, 435f, 240f, 28f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            Platform(830f, 530f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(220f, 325f, 220f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(840f, 325f, 220f, 24f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM)
        )

        val enemies = listOf(
            Enemy.createMelee(
                x = 760f,
                surfaceY = FLOOR_Y,
                patrolMinX = 460f,
                patrolMaxX = 1080f
            ),
            Enemy.createMelee(
                x = 610f,
                surfaceY = 435f,
                patrolMinX = 524f,
                patrolMaxX = 756f
            )
        )

        return buildStandardRoom(
            sectorNumber = 1,
            name = "Камера клонування",
            platforms = platforms,
            hazards = emptyList(),
            enemies = enemies
        )
    }

    /**
     * Sector 2: Containment bay with MELEE + RANGED enemies and a central energy plate hazard.
     */
    private fun createSector2(): Room {
        val platforms = baseShellPlatforms() + listOf(
            Platform(220f, 535f, 180f, 24f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            Platform(470f, 515f, 260f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(840f, 430f, 250f, 26f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            Platform(250f, 405f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(560f, 315f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM)
        )

        val hazards = listOf(
            Hazard(
                x = 500f,
                y = FLOOR_Y - 18f,
                width = 200f,
                height = 18f,
                damage = 15,
                type = HazardType.ENERGY_PLATE
            )
        )

        val enemies = listOf(
            Enemy.createMelee(
                x = 860f,
                surfaceY = FLOOR_Y,
                patrolMinX = 720f,
                patrolMaxX = 1090f
            ),
            Enemy.createRanged(
                x = 960f,
                surfaceY = 430f,
                patrolMinX = 848f,
                patrolMaxX = 1082f
            )
        )

        return buildStandardRoom(
            sectorNumber = 2,
            name = "Відсік утримання",
            platforms = platforms,
            hazards = hazards,
            enemies = enemies
        )
    }

    /**
     * Sector 3: Technical corridor with all 3 standard enemy archetypes + 2 floor hazards.
     */
    private fun createSector3(): Room {
        val platforms = baseShellPlatforms() + listOf(
            Platform(250f, 525f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(530f, 460f, 200f, 26f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            Platform(790f, 525f, 210f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(210f, 345f, 230f, 24f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            Platform(820f, 345f, 240f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM)
        )

        val hazards = listOf(
            Hazard(
                x = 310f,
                y = FLOOR_Y - 20f,
                width = 150f,
                height = 20f,
                damage = 15,
                type = HazardType.LASER_SPIKES
            ),
            Hazard(
                x = 760f,
                y = FLOOR_Y - 18f,
                width = 160f,
                height = 18f,
                damage = 15,
                type = HazardType.ENERGY_PLATE
            )
        )

        val enemies = listOf(
            Enemy.createMelee(
                x = 605f,
                surfaceY = 460f,
                patrolMinX = 534f,
                patrolMaxX = 726f
            ),
            Enemy.createRanged(
                x = 940f,
                surfaceY = 345f,
                patrolMinX = 828f,
                patrolMaxX = 1052f
            ),
            Enemy.createChaser(
                x = 1010f,
                surfaceY = FLOOR_Y
            )
        )

        return buildStandardRoom(
            sectorNumber = 3,
            name = "Технічний коридор",
            platforms = platforms,
            hazards = hazards,
            enemies = enemies
        )
    }

    /**
     * Sector 4: Final Escape Airlock boss arena with "Вартовий шлюзу" and the Escape Pod.
     */
    private fun createSector4(): Room {
        val w = WorldConfig.WORLD_WIDTH
        val h = WorldConfig.WORLD_HEIGHT

        val platforms = baseShellPlatforms() + listOf(
            // Symmetrical arena catwalks for dodging horizontal boss dashes and fan volleys
            Platform(190f, 525f, 220f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(870f, 525f, 220f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(510f, 420f, 260f, 16f, isOneWay = true, kind = PlatformKind.ONE_WAY_PLATFORM),
            Platform(240f, 320f, 180f, 22f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM),
            Platform(860f, 320f, 180f, 22f, isOneWay = false, kind = PlatformKind.SOLID_PLATFORM)
        )

        val boss = Enemy.createBoss(x = 870f, surfaceY = FLOOR_Y)

        val cloneCapsule = CloneCapsule(
            x = 84f,
            y = FLOOR_Y - 116f,
            width = 76f,
            height = 116f
        )

        val escapePod = EscapePod(
            x = w - WALL_THICKNESS - 108f,
            y = FLOOR_Y - 136f,
            width = 96f,
            height = 136f,
            isActive = false
        )

        return Room(
            sectorNumber = 4,
            totalSectors = TOTAL_SECTORS,
            name = "Рятувальний шлюз",
            width = w,
            height = h,
            spawnX = 110f,
            spawnY = FLOOR_Y - 64f,
            platforms = platforms,
            hazards = emptyList(),
            initialEnemies = listOf(boss),
            cloneCapsule = cloneCapsule,
            exitGate = null,
            escapePod = escapePod
        )
    }

    private fun baseShellPlatforms(): List<Platform> {
        val w = WorldConfig.WORLD_WIDTH
        val h = WorldConfig.WORLD_HEIGHT
        return listOf(
            Platform(0f, 0f, WALL_THICKNESS, h, isOneWay = false, kind = PlatformKind.WALL),
            Platform(w - WALL_THICKNESS, 0f, WALL_THICKNESS, h, isOneWay = false, kind = PlatformKind.WALL),
            Platform(0f, 0f, w, CEILING_HEIGHT, isOneWay = false, kind = PlatformKind.CEILING),
            Platform(0f, FLOOR_Y, w, h - FLOOR_Y, isOneWay = false, kind = PlatformKind.FLOOR)
        )
    }

    private fun buildStandardRoom(
        sectorNumber: Int,
        name: String,
        platforms: List<Platform>,
        hazards: List<Hazard>,
        enemies: List<Enemy>
    ): Room {
        val w = WorldConfig.WORLD_WIDTH
        val h = WorldConfig.WORLD_HEIGHT

        val cloneCapsule = CloneCapsule(
            x = 84f,
            y = FLOOR_Y - 116f,
            width = 76f,
            height = 116f
        )

        val exitGate = ExitGate(
            x = w - WALL_THICKNESS - 84f,
            y = FLOOR_Y - 140f,
            width = 84f,
            height = 140f,
            isOpen = enemies.isEmpty()
        )

        return Room(
            sectorNumber = sectorNumber,
            totalSectors = TOTAL_SECTORS,
            name = name,
            width = w,
            height = h,
            spawnX = 110f,
            spawnY = FLOOR_Y - 64f,
            platforms = platforms,
            hazards = hazards,
            initialEnemies = enemies,
            cloneCapsule = cloneCapsule,
            exitGate = exitGate,
            escapePod = null
        )
    }
}
