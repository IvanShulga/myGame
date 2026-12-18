package com.example.mygame.engine

import com.example.mygame.model.FacingDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameWorldTest {

    @Test
    fun playerMovesRightAndStopsAtWall() {
        val world = GameWorld()
        val startX = world.state.player.x

        repeat(60) {
            world.update(0.016f, InputState(moveRight = true))
        }
        assertTrue("Player should move right", world.state.player.x > startX + 200f)
        assertEquals(FacingDirection.RIGHT, world.state.player.facing)

        // Keep running until reaching the right wall
        repeat(400) {
            world.update(0.016f, InputState(moveRight = true))
        }
        assertTrue("Player should stay inside room wall", world.state.player.right <= 1232.01f)
    }

    @Test
    fun playerJumpsWithCoyoteTime() {
        val world = GameWorld()
        // Settle on floor
        world.update(0.016f, InputState())
        assertTrue(world.state.player.isGrounded)

        // Simulate walking off an edge (not grounded for 0.05s, within 0.10s coyote time)
        world.state.player.isGrounded = false
        world.state.player.y -= 10f
        world.update(0.05f, InputState())
        assertTrue("Coyote timer should still be active", world.state.player.coyoteTimer > 0f)

        // Press jump during coyote window
        world.update(0.016f, InputState(jumpJustPressed = true, jumpHeld = true))
        assertTrue("Player should launch upward during coyote time", world.state.player.vy < -500f)
    }

    @Test
    fun playerDropsThroughOneWayPlatform() {
        val world = GameWorld()
        val oneWay = world.state.room.platforms.first { it.isOneWay }
        val player = world.state.player

        // Place player directly above the one-way platform and let them land
        player.x = oneWay.left + 40f
        player.y = oneWay.top - player.height - 2f
        player.vy = 100f
        repeat(5) {
            world.update(0.016f, InputState())
        }
        assertTrue("Player should land on one-way platform", player.isGrounded)
        assertTrue("Player should be flagged as standing on one-way platform", player.standingOnOneWay)

        // Trigger drop-through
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

        // Advance past dash duration (0.15s)
        repeat(12) {
            world.update(0.016f, InputState())
        }
        assertFalse("Dash should end after duration", player.isDashing)
        assertFalse("Invulnerability should end after dash", player.isInvulnerable)
        assertTrue("Player should have dashed forward", player.x > startX + 100f)

        // Advance past 1.0s cooldown
        repeat(60) {
            world.update(0.016f, InputState())
        }
        assertTrue("Dash should be ready again after cooldown", player.canDash)
    }

    @Test
    fun projectileSpawnsAndDestroysOnWallImpact() {
        val world = GameWorld()
        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        assertEquals(1, world.state.projectiles.size)

        // Firing immediately again is blocked by 0.25s cooldown
        world.update(0.016f, InputState(attackJustPressed = true, attackHeld = true))
        assertEquals(1, world.state.projectiles.size)

        // Advance until projectile hits right wall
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
}
