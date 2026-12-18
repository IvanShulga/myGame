package com.example.mygame.engine

import com.example.mygame.model.Enemy
import com.example.mygame.model.FacingDirection
import com.example.mygame.model.Projectile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameWorldTest {

    @Test
    fun playerMovesRightAndStopsAtWall() {
        val world = GameWorld()
        // Keep one out-of-the-way enemy so the gate stays closed during pure wall-collision testing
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
        val world = GameWorld()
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
        val world = GameWorld()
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
        val world = GameWorld()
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
        val world = GameWorld()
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
    fun pauseFreezesSimulation() {
        val world = GameWorld()
        world.update(0.016f, InputState(pauseJustPressed = true))
        assertTrue(world.state.isPaused)

        val xBefore = world.state.player.x
        world.update(0.05f, InputState(moveRight = true, attackJustPressed = true))
        assertEquals(xBefore, world.state.player.x, 0.001f)
        assertTrue(world.state.projectiles.isEmpty())

        world.update(0.016f, InputState(pauseJustPressed = true))
        assertFalse(world.state.isPaused)
    }

    @Test
    fun enemyTakesDamageAndDiesFromPlayerProjectiles() {
        val world = GameWorld()
        val player = world.state.player
        world.state.enemies.clear()

        // Place a melee enemy (60 HP) directly ahead of the player on the floor
        val target = Enemy.createMelee(
            x = player.right + 120f,
            surfaceY = 640f,
            patrolMinX = player.right + 100f,
            patrolMaxX = player.right + 220f
        )
        world.state.enemies.add(target)
        val initialEnemyHp = target.hp

        // Fire first shot and let it impact
        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        repeat(15) {
            world.update(0.016f, InputState())
        }
        assertEquals(initialEnemyHp - player.stats.projectileDamage, target.hp)
        assertTrue("Projectile should disappear after hitting enemy", world.state.projectiles.isEmpty())

        // Keep firing until enemy is destroyed (60 HP / 20 dmg = 3 total hits)
        repeat(45) {
            world.update(0.02f, InputState(attackHeld = true))
        }
        assertFalse("Enemy should be dead", target.isAlive)
        assertTrue("Dead enemy should be removed from room", world.state.enemies.isEmpty())
    }

    @Test
    fun playerTakesNoDamageDuringDashInvulnerability() {
        val world = GameWorld()
        val player = world.state.player
        world.state.enemies.clear()

        // Place enemy directly in the player's dash path and an enemy projectile overlapping the player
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

        // Dash straight through both enemy and enemy projectile
        world.update(0.016f, InputState(dashJustPressed = true, dashHeld = true))
        repeat(5) {
            world.update(0.016f, InputState())
        }

        assertEquals("Player should take zero damage while dashing", player.maxHp, player.hp)
    }

    @Test
    fun playerHurtTriggersIFramesAndDeathRestartsSector1() {
        val world = GameWorld()
        world.loadSector(2, preservePlayerHp = false)
        val player = world.state.player
        val hazard = world.state.room.hazards.first()

        // Drop player directly onto the hazard
        player.x = hazard.left + 20f
        player.y = hazard.top - player.height + 6f
        world.update(0.016f, InputState())

        val hpAfterHit = player.hp
        assertTrue("Hazard should damage player", hpAfterHit < player.maxHp)
        assertTrue("Hurt i-frames should activate", player.isHurtInvulnerable)

        // Next frame overlapping hazard should not deal extra damage during i-frames
        player.x = hazard.left + 20f
        player.y = hazard.top - player.height + 6f
        world.update(0.016f, InputState())
        assertEquals("I-frames should prevent instant repeated damage", hpAfterHit, player.hp)

        // Lethal hit should restart the run cleanly from Sector 1 with full HP
        player.hurtInvulnTimer = 0f
        player.hp = 10
        player.x = hazard.left + 20f
        player.y = hazard.top - player.height + 6f
        world.update(0.016f, InputState())

        assertEquals("Death should restart at Sector 1", 1, world.state.room.sectorNumber)
        assertEquals("Death restart should restore full HP", player.maxHp, player.hp)
    }

    @Test
    fun exitGateUnlocksOnClearAndTransitionsToNextSectorPreservingHp() {
        val world = GameWorld()
        val player = world.state.player

        assertEquals(1, world.state.room.sectorNumber)
        assertFalse("Gate should be locked while enemies remain", world.state.room.exitGate.isOpen)

        // Simulate partial damage before clearing Sector 1
        player.hp = 72
        world.state.enemies.clear()
        world.update(0.016f, InputState())
        assertTrue("Gate should open once all enemies are defeated", world.state.room.exitGate.isOpen)

        // Add an active projectile to verify cleanup on transition
        world.state.projectiles.add(Projectile(x = 300f, y = 300f, vx = 200f, fromPlayer = true))

        // Move player into the open exit gate
        val gate = world.state.room.exitGate
        player.x = gate.left + 10f
        player.y = gate.bottom - player.height
        world.update(0.016f, InputState())

        assertEquals("Should advance automatically to Sector 2", 2, world.state.room.sectorNumber)
        assertEquals("Player HP should carry over to next sector", 72, player.hp)
        assertEquals("Player should spawn on the left side of Sector 2", world.state.room.spawnX, player.x, 1f)
        assertTrue("Projectiles should clear on sector transition", world.state.projectiles.isEmpty())
        assertFalse("New sector gate should start locked", world.state.room.exitGate.isOpen)
        assertTrue("Sector 2 should contain hazards", world.state.room.hazards.isNotEmpty())
        assertTrue("Sector 2 should contain enemies", world.state.enemies.isNotEmpty())
    }

    @Test
    fun clearingSector3LoopsBackToSector1WithFullHp() {
        val world = GameWorld()
        world.loadSector(3, preservePlayerHp = false)
        val player = world.state.player
        player.hp = 55

        assertEquals(3, world.state.room.sectorNumber)
        assertEquals(3, world.state.enemies.size)

        world.state.enemies.clear()
        val gate = world.state.room.exitGate
        player.x = gate.left + 10f
        player.y = gate.bottom - player.height
        world.update(0.016f, InputState())

        assertEquals("Exiting Sector 3 should reset to Sector 1 (v0.2 stub)", 1, world.state.room.sectorNumber)
        assertEquals("Resetting after Sector 3 should restore full HP", player.maxHp, player.hp)
    }
}
