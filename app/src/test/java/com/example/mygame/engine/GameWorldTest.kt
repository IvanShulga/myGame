package com.example.mygame.engine

import com.example.mygame.model.BossAction
import com.example.mygame.model.Enemy
import com.example.mygame.model.FacingDirection
import com.example.mygame.model.ModuleCatalog
import com.example.mygame.model.MutationType
import com.example.mygame.model.PlayerStats
import com.example.mygame.model.Projectile
import com.example.mygame.model.UpgradeModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameWorldTest {

    private fun playingWorld(
        mutation: MutationType = MutationType.ACCELERATED_REFLEXES,
        seed: Int = 42
    ): GameWorld = GameWorld(
        initialPhase = GamePhase.PLAYING,
        initialMutation = mutation,
        random = Random(seed)
    )

    @Test
    fun startMenuFreezesWorldUntilStartRun() {
        val world = GameWorld(
            initialPhase = GamePhase.START_MENU,
            initialMutation = MutationType.STABLE_GENOME,
            random = Random(1)
        )
        assertEquals(GamePhase.START_MENU, world.state.phase)

        val xBefore = world.state.player.x
        world.update(0.05f, InputState(moveRight = true, attackJustPressed = true))
        assertEquals("Simulation must remain frozen on START_MENU", xBefore, world.state.player.x, 0.001f)
        assertTrue(world.state.projectiles.isEmpty())

        world.update(0.016f, InputState(uiAction = UiAction.START_RUN))
        assertEquals(GamePhase.PLAYING, world.state.phase)
    }

    @Test
    fun startingMutationAppliesToPlayerStats() {
        val base = PlayerStats()

        val armorWorld = playingWorld(mutation = MutationType.REINFORCED_ARMOR)
        assertEquals(base.maxHp + 30, armorWorld.state.player.maxHp)
        assertEquals(base.maxHp + 30, armorWorld.state.player.hp)
        assertEquals(base.moveSpeed * 0.92f, armorWorld.state.player.stats.moveSpeed, 0.01f)

        val lightWorld = playingWorld(mutation = MutationType.LIGHT_BONES)
        assertEquals(base.maxHp - 10, lightWorld.state.player.maxHp)
        assertEquals(base.moveSpeed * 1.15f, lightWorld.state.player.stats.moveSpeed, 0.01f)

        val emitterWorld = playingWorld(mutation = MutationType.OVERLOADED_EMITTER)
        assertEquals(25, emitterWorld.state.player.stats.projectileDamage)
        assertEquals(base.attackCooldown * 1.15f, emitterWorld.state.player.stats.attackCooldown, 0.001f)
    }

    @Test
    fun playerMovesRightAndStopsAtWall() {
        val world = playingWorld()
        world.state.enemies.clear()
        world.state.enemies.add(Enemy.createMelee(x = 600f, surfaceY = 325f, patrolMinX = 580f, patrolMaxX = 640f))
        val startX = world.state.player.x

        repeat(60) {
            world.update(0.016f, InputState(moveRight = true))
        }
        assertTrue("Player should move right", world.state.player.x > startX + 200f)
        assertEquals(FacingDirection.RIGHT, world.state.player.facing)

        repeat(400) {
            world.update(0.016f, InputState(moveRight = true))
        }
        assertTrue("Player should stay inside room wall", world.state.player.right <= 1232.01f)
    }

    @Test
    fun playerJumpsWithCoyoteTime() {
        val world = playingWorld()
        world.update(0.016f, InputState())
        assertTrue(world.state.player.isGrounded)

        world.state.player.isGrounded = false
        world.state.player.y -= 10f
        world.update(0.05f, InputState())
        assertTrue("Coyote timer should still be active", world.state.player.coyoteTimer > 0f)

        world.update(0.016f, InputState(jumpJustPressed = true, jumpHeld = true))
        assertTrue("Player should launch upward during coyote time", world.state.player.vy < -500f)
    }

    @Test
    fun playerDropsThroughOneWayPlatform() {
        val world = playingWorld()
        val oneWay = world.state.room.platforms.first { it.isOneWay }
        val player = world.state.player

        player.x = oneWay.left + 40f
        player.y = oneWay.top - player.height - 2f
        player.vy = 100f
        repeat(5) {
            world.update(0.016f, InputState())
        }
        assertTrue("Player should land on one-way platform", player.isGrounded)
        assertTrue("Player should be flagged as standing on one-way platform", player.standingOnOneWay)

        world.update(0.016f, InputState(dropJustPressed = true, dropHeld = true))
        repeat(15) {
            world.update(0.016f, InputState())
        }
        assertTrue("Player should fall below the one-way platform", player.top > oneWay.bottom)
    }

    @Test
    fun dashGrantsInvulnerabilityAndRespectsCooldown() {
        val world = playingWorld(mutation = MutationType.STABLE_GENOME)
        val player = world.state.player
        val startX = player.x

        world.update(0.016f, InputState(dashJustPressed = true, dashHeld = true))
        assertTrue("Dash should activate", player.isDashing)
        assertTrue("Dash should grant invulnerability", player.isInvulnerable)
        assertFalse("Dash should enter cooldown", player.canDash)

        repeat(12) {
            world.update(0.016f, InputState())
        }
        assertFalse("Dash should end after duration", player.isDashing)
        assertFalse("Invulnerability should end after dash", player.isInvulnerable)
        assertTrue("Player should have dashed forward", player.x > startX + 100f)

        repeat(60) {
            world.update(0.016f, InputState())
        }
        assertTrue("Dash should be ready again after cooldown", player.canDash)
    }

    @Test
    fun projectileSpawnsAndDestroysOnWallImpact() {
        val world = playingWorld()
        world.state.enemies.clear()
        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        assertEquals(1, world.state.projectiles.size)

        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        assertEquals(1, world.state.projectiles.size)

        repeat(120) {
            world.update(0.016f, InputState())
        }
        assertTrue("Projectile should be destroyed upon wall impact", world.state.projectiles.isEmpty())
    }

    @Test
    fun doublePulseModuleFiresMultipleVerticallyOffsetProjectiles() {
        val world = playingWorld()
        world.state.enemies.clear()
        ModuleCatalog.applyTo(UpgradeModule.DOUBLE_PULSE, world.state.player)

        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        assertEquals(2, world.state.projectiles.size)
        assertTrue(
            "Volley projectiles should have distinct vertical positions",
            world.state.projectiles[0].y != world.state.projectiles[1].y
        )
    }

    @Test
    fun pauseFreezesSimulationAndResumesViaUiAction() {
        val world = playingWorld()
        world.update(0.016f, InputState(pauseJustPressed = true))
        assertEquals(GamePhase.PAUSED, world.state.phase)
        assertTrue(world.state.isPaused)

        val xBefore = world.state.player.x
        world.update(0.05f, InputState(moveRight = true, attackJustPressed = true))
        assertEquals(xBefore, world.state.player.x, 0.001f)
        assertTrue(world.state.projectiles.isEmpty())

        world.update(0.016f, InputState(uiAction = UiAction.RESUME_GAME))
        assertEquals(GamePhase.PLAYING, world.state.phase)
    }

    @Test
    fun enemyTakesDamageAndDiesFromPlayerProjectiles() {
        val world = playingWorld()
        val player = world.state.player
        world.state.enemies.clear()

        val target = Enemy.createMelee(
            x = player.right + 120f,
            surfaceY = 640f,
            patrolMinX = player.right + 100f,
            patrolMaxX = player.right + 220f
        )
        world.state.enemies.add(target)
        val initialEnemyHp = target.hp

        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        repeat(15) {
            world.update(0.016f, InputState())
        }
        assertEquals(initialEnemyHp - player.stats.projectileDamage, target.hp)
        assertTrue("Projectile should disappear after hitting enemy", world.state.projectiles.isEmpty())

        repeat(45) {
            world.update(0.02f, InputState(attackHeld = true))
        }
        assertFalse("Enemy should be dead", target.isAlive)
        assertTrue("Dead enemy should be removed from room", world.state.enemies.isEmpty())
    }

    @Test
    fun playerTakesNoDamageDuringDashInvulnerability() {
        val world = playingWorld()
        val player = world.state.player
        world.state.enemies.clear()

        val blocker = Enemy.createMelee(
            x = player.right + 20f,
            surfaceY = 640f,
            patrolMinX = player.right,
            patrolMaxX = player.right + 100f
        )
        world.state.enemies.add(blocker)
        world.state.projectiles.add(
            Projectile(
                x = player.centerX,
                y = player.centerY,
                vx = -400f,
                damage = 25,
                fromPlayer = false
            )
        )

        world.update(0.016f, InputState(dashJustPressed = true, dashHeld = true))
        repeat(5) {
            world.update(0.016f, InputState())
        }

        assertEquals("Player should take zero damage while dashing", player.maxHp, player.hp)
    }

    @Test
    fun enteringOpenGateOpensModuleDraftAndAppliesSelectedModule() {
        val world = playingWorld(mutation = MutationType.ACCELERATED_REFLEXES, seed = 7)
        val player = world.state.player
        val gate = world.state.room.exitGate!!

        assertFalse("Gate should be locked while enemies remain", gate.isOpen)

        player.hp = 70
        world.state.enemies.clear()
        world.update(0.016f, InputState())
        assertTrue("Gate should open once room is cleared", gate.isOpen)

        // Touch the open exit gate -> enters MODULE_DRAFT
        player.x = gate.left + 10f
        player.y = gate.bottom - player.height
        world.update(0.016f, InputState())

        assertEquals(GamePhase.MODULE_DRAFT, world.state.phase)
        assertEquals(3, world.state.draftOptions.size)
        assertEquals(3, world.state.draftOptions.toSet().size)

        // Force a deterministic option in slot 0 to verify stat modification cleanly
        world.state.draftOptions = listOf(
            UpgradeModule.PLASMA_CORE,
            UpgradeModule.AFTERBURNER,
            UpgradeModule.FAST_RELOAD
        )
        val damageBefore = player.stats.projectileDamage

        world.update(0.016f, InputState(uiAction = UiAction.SELECT_MODULE_0))

        assertEquals(GamePhase.PLAYING, world.state.phase)
        assertEquals("Should advance to Sector 2", 2, world.state.room.sectorNumber)
        assertEquals("HP should carry over across sectors", 70, player.hp)
        assertTrue("PLASMA_CORE should increase projectile damage", player.stats.projectileDamage > damageBefore)
        assertEquals(listOf(UpgradeModule.PLASMA_CORE), world.state.activeModules)
        assertTrue("Draft options should clear after selection", world.state.draftOptions.isEmpty())
    }

    @Test
    fun bossEntersPhase2BelowHalfHpAndFiresFanVolley() {
        val world = playingWorld()
        world.loadSector(4, preservePlayerHp = false)

        val boss = world.state.activeBoss
        assertNotNull("Sector 4 should contain the boss", boss)
        boss!!
        assertEquals(1, boss.bossPhase)

        // Reduce to exactly 50% HP -> still Phase 1
        boss.takeDamage(boss.maxHp / 2)
        assertEquals(1, boss.bossPhase)

        // 1 more damage drops below 50% -> Phase 2
        boss.takeDamage(1)
        assertEquals(2, boss.bossPhase)

        // Trigger Phase 2 burst telegraph completion and verify 3-projectile spread fan
        boss.bossAction = BossAction.TELEGRAPH_BURST
        boss.bossStateTimer = 0.01f
        world.state.projectiles.clear()

        world.update(0.02f, InputState())

        val enemyBolts = world.state.projectiles.filter { !it.fromPlayer }
        assertEquals("Boss Phase 2 should fire a 3-projectile fan", 3, enemyBolts.size)
        val distinctVy = enemyBolts.map { it.vy }.toSet()
        assertEquals("Fan projectiles should travel at 3 distinct angles", 3, distinctVy.size)
    }

    @Test
    fun defeatingBossActivatesEscapePodAndTouchingItTriggersVictory() {
        val world = playingWorld()
        world.loadSector(4, preservePlayerHp = false)

        val pod = world.state.room.escapePod
        assertNotNull("Sector 4 should have an EscapePod", pod)
        pod!!
        assertFalse("EscapePod must be locked while boss is alive", pod.isActive)

        // Defeat boss
        world.state.enemies.clear()
        world.update(0.016f, InputState())
        assertTrue("EscapePod should activate once boss is defeated", pod.isActive)

        // Walk player into active EscapePod
        val player = world.state.player
        player.x = pod.left + 12f
        player.y = pod.bottom - player.height
        world.update(0.016f, InputState())

        assertEquals(GamePhase.VICTORY, world.state.phase)

        // Starting a new run after victory resets state cleanly
        world.update(0.016f, InputState(uiAction = UiAction.NEW_RUN_AFTER_VICTORY))
        assertEquals(GamePhase.PLAYING, world.state.phase)
        assertEquals(1, world.state.room.sectorNumber)
        assertEquals(1, world.state.cloneNumber)
        assertTrue(world.state.activeModules.isEmpty())
    }

    @Test
    fun playerDeathTriggersCloneRebirthAndCleanReset() {
        val world = playingWorld(mutation = MutationType.LIGHT_BONES, seed = 99)
        world.loadSector(2, preservePlayerHp = false)
        ModuleCatalog.applyTo(UpgradeModule.PLASMA_CORE, world.state.player)
        world.state.activeModules.add(UpgradeModule.PLASMA_CORE)

        val player = world.state.player
        val hazard = world.state.room.hazards.first()

        // Lethal contact with hazard
        player.hp = 10
        player.x = hazard.left + 20f
        player.y = hazard.top - player.height + 6f
        world.update(0.016f, InputState())

        assertEquals(GamePhase.CLONE_REBIRTH, world.state.phase)
        assertEquals(1, world.state.cloneNumber)
        val previewedMutation = world.state.nextMutationPreview

        // Spawn next clone via ACTION_UP UI action
        world.update(0.016f, InputState(uiAction = UiAction.SPAWN_NEW_CLONE))

        assertEquals(GamePhase.PLAYING, world.state.phase)
        assertEquals("Clone counter should increment on rebirth", 2, world.state.cloneNumber)
        assertEquals("Previewed mutation should become active", previewedMutation, world.state.activeMutation)
        assertEquals("Should reset back to Sector 1", 1, world.state.room.sectorNumber)
        assertTrue("Active modules must be cleared on rebirth", world.state.activeModules.isEmpty())
        assertEquals("HP must be restored to new clone's maxHp", player.maxHp, player.hp)
        assertTrue("Projectiles must be cleared on rebirth", world.state.projectiles.isEmpty())
    }
}
