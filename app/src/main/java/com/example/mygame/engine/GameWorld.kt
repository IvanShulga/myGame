package com.example.mygame.engine

import com.example.mygame.model.DashGhost
import com.example.mygame.model.FacingDirection
import com.example.mygame.model.Platform
import com.example.mygame.model.Player
import com.example.mygame.model.Projectile
import com.example.mygame.model.RoomFactory
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure simulation & physics engine decoupled from Android Views and Canvas.
 * Operates exclusively in virtual world coordinates (1280x720) with delta-time steps.
 */
class GameWorld {
    val state: GameState

    init {
        val initialRoom = RoomFactory.createTestSector()
        val player = Player(x = initialRoom.spawnX, y = initialRoom.spawnY)
        state = GameState(room = initialRoom, player = player)
    }

    fun update(dt: Float, input: InputState) {
        if (input.pauseJustPressed) {
            state.isPaused = !state.isPaused
        }
        if (state.isPaused || dt <= 0f) {
            return
        }

        state.elapsedTime += dt
        updatePlayer(dt, input)
        updateProjectiles(dt)
    }

    private fun updatePlayer(dt: Float, input: InputState) {
        val player = state.player
        val stats = player.stats

        // 1. Tick cooldowns & visual timers
        if (player.dashCooldownTimer > 0f) {
            player.dashCooldownTimer = max(0f, player.dashCooldownTimer - dt)
        }
        if (player.attackCooldownTimer > 0f) {
            player.attackCooldownTimer = max(0f, player.attackCooldownTimer - dt)
        }
        if (player.muzzleFlashTimer > 0f) {
            player.muzzleFlashTimer = max(0f, player.muzzleFlashTimer - dt)
        }
        if (player.dropThroughTimer > 0f) {
            player.dropThroughTimer = max(0f, player.dropThroughTimer - dt)
        }
        if (player.jumpBufferTimer > 0f) {
            player.jumpBufferTimer = max(0f, player.jumpBufferTimer - dt)
        }
        updateDashGhosts(player, dt)

        // 2. Update facing direction when not locked inside a dash
        val moveAxis = input.moveAxis
        if (!player.isDashing) {
            if (moveAxis < 0f) {
                player.facing = FacingDirection.LEFT
            } else if (moveAxis > 0f) {
                player.facing = FacingDirection.RIGHT
            }
        }

        // 3. Dash activation (horizontal impulse with brief invulnerability window)
        if (input.dashJustPressed && player.canDash) {
            if (moveAxis < 0f) {
                player.facing = FacingDirection.LEFT
            } else if (moveAxis > 0f) {
                player.facing = FacingDirection.RIGHT
            }
            player.isDashing = true
            player.isInvulnerable = true
            player.dashTimer = stats.dashDuration
            player.dashCooldownTimer = stats.dashCooldown
            player.dashDirection = player.facing.sign
            player.dashTrailTimer = 0f
            player.vx = player.dashDirection * stats.dashSpeed
            player.vy = 0f
            player.jumpBufferTimer = 0f
            player.dashGhosts.add(DashGhost(player.x, player.y, 0.55f))
        }

        // 4. Drop down through thin (isOneWay) platforms
        if (input.dropJustPressed && player.isGrounded && player.standingOnOneWay && !player.isDashing) {
            player.dropThroughTimer = stats.dropThroughDuration
            player.isGrounded = false
            player.standingOnOneWay = false
            player.coyoteTimer = 0f
            player.y += 2f
            player.vy = max(player.vy, 140f)
        }

        // 5. Queue jump input for responsive buffered jumping
        if (input.jumpJustPressed) {
            player.jumpBufferTimer = stats.jumpBufferTime
        }

        // 6. Horizontal & vertical velocity update
        if (player.isDashing) {
            player.dashTimer -= dt
            player.dashTrailTimer += dt
            if (player.dashTrailTimer >= DASH_GHOST_INTERVAL) {
                player.dashTrailTimer = 0f
                player.dashGhosts.add(DashGhost(player.x, player.y, 0.50f))
            }

            player.vx = player.dashDirection * stats.dashSpeed
            player.vy = 0f

            if (player.dashTimer <= 0f) {
                player.isDashing = false
                player.isInvulnerable = false
                player.dashTimer = 0f
                // Carry a controlled portion of dash momentum into normal movement
                player.vx = player.dashDirection * stats.moveSpeed * 0.65f
            }
        } else {
            val targetVx = moveAxis * stats.moveSpeed
            val accel = when {
                moveAxis != 0f && player.isGrounded -> stats.groundAcceleration
                moveAxis != 0f && !player.isGrounded -> stats.airAcceleration
                player.isGrounded -> stats.groundDeceleration
                else -> stats.airDeceleration
            }
            player.vx = moveTowards(player.vx, targetVx, accel * dt)

            // Execute buffered jump if within coyote time
            if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
                player.vy = stats.jumpVelocity
                player.isGrounded = false
                player.standingOnOneWay = false
                player.coyoteTimer = 0f
                player.jumpBufferTimer = 0f
                player.dropThroughTimer = 0f
            }

            // Apply gravity
            player.vy = min(player.vy + stats.gravity * dt, stats.maxFallSpeed)
        }

        // 7. Integrate position with separated X / Y AABB collision resolution
        val platforms = state.room.platforms
        moveAndCollideX(player, platforms, dt)
        moveAndCollideY(player, platforms, dt)

        // 8. Refresh or decay coyote time after resolving ground contact
        if (player.isGrounded) {
            player.coyoteTimer = stats.coyoteTime
        } else {
            player.coyoteTimer = max(0f, player.coyoteTimer - dt)
        }

        // 9. Ranged attack (energy projectile in facing direction)
        if ((input.attackJustPressed || input.attackHeld) && player.canShoot) {
            spawnPlayerProjectile(player)
        }
    }

    private fun moveAndCollideX(player: Player, platforms: List<Platform>, dt: Float) {
        player.x += player.vx * dt

        for (i in platforms.indices) {
            val platform = platforms[i]
            if (platform.isOneWay) continue
            if (!player.intersects(platform)) continue

            if (player.vx > 0f) {
                player.x = platform.left - player.width
            } else if (player.vx < 0f) {
                player.x = platform.right
            }
            player.vx = 0f

            if (player.isDashing) {
                player.isDashing = false
                player.isInvulnerable = false
                player.dashTimer = 0f
            }
        }
    }

    private fun moveAndCollideY(player: Player, platforms: List<Platform>, dt: Float) {
        val prevBottom = player.bottom
        player.y += player.vy * dt
        player.isGrounded = false
        player.standingOnOneWay = false

        for (i in platforms.indices) {
            val platform = platforms[i]

            if (platform.isOneWay) {
                if (player.dropThroughTimer > 0f || player.vy < 0f) continue
                val overlapsHorizontally = player.right > platform.left && player.left < platform.right
                val crossedTop = prevBottom <= platform.top + ONE_WAY_SNAP_TOLERANCE &&
                    player.bottom >= platform.top
                if (overlapsHorizontally && crossedTop) {
                    player.y = platform.top - player.height
                    player.vy = 0f
                    player.isGrounded = true
                    player.standingOnOneWay = true
                }
            } else {
                if (!player.intersects(platform)) continue

                if (player.vy >= 0f) {
                    player.y = platform.top - player.height
                    player.vy = 0f
                    player.isGrounded = true
                    player.standingOnOneWay = false
                } else {
                    player.y = platform.bottom
                    player.vy = 0f
                }
            }
        }
    }

    private fun spawnPlayerProjectile(player: Player) {
        val stats = player.stats
        val projectileWidth = 24f
        val projectileHeight = 8f
        val spawnX = if (player.facing == FacingDirection.RIGHT) {
            player.right + 2f
        } else {
            player.left - projectileWidth - 2f
        }
        val spawnY = player.top + player.height * 0.42f - projectileHeight * 0.5f

        val projectile = Projectile(
            x = spawnX,
            y = spawnY,
            width = projectileWidth,
            height = projectileHeight,
            vx = player.facing.sign * stats.projectileSpeed,
            damage = stats.projectileDamage,
            fromPlayer = true
        )

        state.projectiles.add(projectile)
        player.attackCooldownTimer = stats.attackCooldown
        player.muzzleFlashTimer = MUZZLE_FLASH_DURATION
    }

    private fun updateProjectiles(dt: Float) {
        val projectiles = state.projectiles
        val platforms = state.room.platforms
        val roomWidth = state.room.width
        val roomHeight = state.room.height

        for (i in projectiles.lastIndex downTo 0) {
            val p = projectiles[i]
            if (!p.isActive) {
                projectiles.removeAt(i)
                continue
            }

            p.x += p.vx * dt
            p.y += p.vy * dt
            p.lifeTime += dt

            val outOfBounds = p.right < 0f || p.left > roomWidth || p.bottom < 0f || p.top > roomHeight
            if (outOfBounds || p.lifeTime >= p.maxLifeTime) {
                p.isActive = false
            } else {
                for (j in platforms.indices) {
                    val platform = platforms[j]
                    if (!platform.isOneWay && p.intersects(platform)) {
                        p.isActive = false
                        break
                    }
                }
            }

            if (!p.isActive) {
                projectiles.removeAt(i)
            }
        }
    }

    private fun updateDashGhosts(player: Player, dt: Float) {
        val ghosts = player.dashGhosts
        for (i in ghosts.lastIndex downTo 0) {
            val ghost = ghosts[i]
            ghost.alpha -= dt * DASH_GHOST_FADE_SPEED
            if (ghost.alpha <= 0f) {
                ghosts.removeAt(i)
            }
        }
    }

    private fun moveTowards(current: Float, target: Float, maxDelta: Float): Float {
        return if (abs(target - current) <= maxDelta) {
            target
        } else if (target > current) {
            current + maxDelta
        } else {
            current - maxDelta
        }
    }

    private companion object {
        const val ONE_WAY_SNAP_TOLERANCE = 8f
        const val DASH_GHOST_INTERVAL = 0.025f
        const val DASH_GHOST_FADE_SPEED = 2.8f
        const val MUZZLE_FLASH_DURATION = 0.06f
    }
}
