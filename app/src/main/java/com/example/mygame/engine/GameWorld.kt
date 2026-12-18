package com.example.mygame.engine

import com.example.mygame.model.DashGhost
import com.example.mygame.model.Enemy
import com.example.mygame.model.EnemyType
import com.example.mygame.model.FacingDirection
import com.example.mygame.model.Platform
import com.example.mygame.model.Player
import com.example.mygame.model.Projectile
import com.example.mygame.model.RoomFactory
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure simulation & physics engine decoupled from Android Views and Canvas.
 * Operates exclusively in virtual world coordinates (1280x720) with delta-time steps.
 */
class GameWorld {
    val state: GameState

    init {
        val initialRoom = RoomFactory.createSector(1)
        val player = Player(x = initialRoom.spawnX, y = initialRoom.spawnY)
        state = GameState(
            room = initialRoom,
            player = player,
            enemies = initialRoom.initialEnemies.toMutableList()
        )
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
        updateEnemies(dt)
        updateProjectiles(dt)
        checkPlayerHazardsAndContacts()

        if (state.player.hp <= 0) {
            restartRunFromSector1()
            return
        }

        updateGateAndProgression()
    }

    fun loadSector(sectorNumber: Int, preservePlayerHp: Boolean) {
        val nextRoom = RoomFactory.createSector(sectorNumber)
        state.room = nextRoom
        state.enemies.clear()
        state.enemies.addAll(nextRoom.initialEnemies)
        state.projectiles.clear()

        if (preservePlayerHp) {
            state.player.resetForNewSector(nextRoom.spawnX, nextRoom.spawnY)
        } else {
            state.player.resetAt(nextRoom.spawnX, nextRoom.spawnY)
        }
    }

    private fun restartRunFromSector1() {
        loadSector(sectorNumber = 1, preservePlayerHp = false)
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
        if (player.hurtInvulnTimer > 0f) {
            player.hurtInvulnTimer = max(0f, player.hurtInvulnTimer - dt)
        }
        if (player.hitFlashTimer > 0f) {
            player.hitFlashTimer = max(0f, player.hitFlashTimer - dt)
        }
        if (player.knockbackTimer > 0f) {
            player.knockbackTimer = max(0f, player.knockbackTimer - dt)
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

        // 3. Dash activation (horizontal impulse with invulnerability window)
        if (input.dashJustPressed && player.canDash) {
            if (moveAxis < 0f) {
                player.facing = FacingDirection.LEFT
            } else if (moveAxis > 0f) {
                player.facing = FacingDirection.RIGHT
            }
            player.isDashing = true
            player.dashTimer = stats.dashDuration
            player.dashCooldownTimer = stats.dashCooldown
            player.dashDirection = player.facing.sign
            player.dashTrailTimer = 0f
            player.knockbackTimer = 0f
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
                player.dashTimer = 0f
                player.vx = player.dashDirection * stats.moveSpeed * 0.65f
            }
        } else {
            if (player.knockbackTimer > 0f) {
                player.vx = moveTowards(player.vx, 0f, KNOCKBACK_DRAG * dt)
            } else {
                val targetVx = moveAxis * stats.moveSpeed
                val accel = when {
                    moveAxis != 0f && player.isGrounded -> stats.groundAcceleration
                    moveAxis != 0f && !player.isGrounded -> stats.airAcceleration
                    player.isGrounded -> stats.groundDeceleration
                    else -> stats.airDeceleration
                }
                player.vx = moveTowards(player.vx, targetVx, accel * dt)
            }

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
        moveAndCollidePlayerX(player, platforms, dt)
        moveAndCollidePlayerY(player, platforms, dt)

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

    private fun moveAndCollidePlayerX(player: Player, platforms: List<Platform>, dt: Float) {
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
                player.dashTimer = 0f
            }
        }
    }

    private fun moveAndCollidePlayerY(player: Player, platforms: List<Platform>, dt: Float) {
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

    private fun updateEnemies(dt: Float) {
        val enemies = state.enemies
        val player = state.player
        val platforms = state.room.platforms

        for (i in enemies.lastIndex downTo 0) {
            val enemy = enemies[i]
            if (!enemy.isAlive) {
                enemies.removeAt(i)
                continue
            }

            if (enemy.hitFlashTimer > 0f) {
                enemy.hitFlashTimer = max(0f, enemy.hitFlashTimer - dt)
            }
            if (enemy.attackCooldownTimer > 0f) {
                enemy.attackCooldownTimer = max(0f, enemy.attackCooldownTimer - dt)
            }
            if (enemy.jumpCooldownTimer > 0f) {
                enemy.jumpCooldownTimer = max(0f, enemy.jumpCooldownTimer - dt)
            }

            when (enemy.type) {
                EnemyType.MELEE -> updateMeleeAi(enemy, player)
                EnemyType.RANGED -> updateRangedAi(enemy, player, dt)
                EnemyType.CHASER -> updateChaserAi(enemy, player, dt)
            }

            // Apply gravity & resolve AABB collisions
            enemy.vy = min(enemy.vy + ENEMY_GRAVITY * dt, ENEMY_MAX_FALL_SPEED)
            val hitWallX = moveAndCollideEnemyX(enemy, platforms, dt)
            moveAndCollideEnemyY(enemy, platforms, dt)

            if (hitWallX) {
                when (enemy.type) {
                    EnemyType.MELEE, EnemyType.RANGED -> {
                        enemy.facing = if (enemy.facing == FacingDirection.LEFT) {
                            FacingDirection.RIGHT
                        } else {
                            FacingDirection.LEFT
                        }
                    }

                    EnemyType.CHASER -> {
                        if (enemy.isGrounded && enemy.jumpCooldownTimer <= 0f) {
                            enemy.vy = enemy.jumpVelocity
                            enemy.isGrounded = false
                            enemy.jumpCooldownTimer = CHASER_JUMP_COOLDOWN
                        }
                    }
                }
            }
        }
    }

    private fun updateMeleeAi(enemy: Enemy, player: Player) {
        val dx = player.centerX - enemy.centerX
        val dy = player.centerY - enemy.centerY
        val seesPlayer = abs(dx) <= MELEE_DETECT_RANGE_X && abs(dy) <= MELEE_DETECT_RANGE_Y

        if (seesPlayer) {
            val targetFacing = if (dx < 0f) FacingDirection.LEFT else FacingDirection.RIGHT
            enemy.facing = targetFacing
            val desiredVx = if (abs(dx) < 8f) 0f else targetFacing.sign * enemy.chaseSpeed
            // Keep melee drone within its assigned patrol zone / platform
            val blockedAtLeft = enemy.x <= enemy.patrolMinX && desiredVx < 0f
            val blockedAtRight = enemy.x >= enemy.patrolMaxX && desiredVx > 0f
            enemy.vx = if (blockedAtLeft || blockedAtRight) 0f else desiredVx
        } else {
            if (enemy.x <= enemy.patrolMinX) {
                enemy.x = enemy.patrolMinX
                enemy.facing = FacingDirection.RIGHT
            } else if (enemy.x >= enemy.patrolMaxX) {
                enemy.x = enemy.patrolMaxX
                enemy.facing = FacingDirection.LEFT
            }
            enemy.vx = enemy.facing.sign * enemy.moveSpeed
        }
    }

    private fun updateRangedAi(enemy: Enemy, player: Player, dt: Float) {
        val dx = player.centerX - enemy.centerX
        val dy = player.centerY - enemy.centerY
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        if (distance <= RANGED_DETECT_RANGE) {
            enemy.facing = if (dx < 0f) FacingDirection.LEFT else FacingDirection.RIGHT
        }

        if (enemy.isTelegraphing) {
            enemy.vx = 0f
            enemy.telegraphTimer -= dt
            if (enemy.telegraphTimer <= 0f) {
                enemy.isTelegraphing = false
                enemy.telegraphTimer = 0f
                enemy.attackCooldownTimer = enemy.fireCooldown
                spawnEnemyProjectile(enemy, player)
            }
            return
        }

        // Maintain comfortable spacing within its patrol bounds
        if (distance <= RANGED_DETECT_RANGE) {
            val desiredVx = when {
                abs(dx) < RANGED_MIN_SPACING -> -enemy.facing.sign * enemy.moveSpeed
                abs(dx) > RANGED_MAX_SPACING -> enemy.facing.sign * enemy.moveSpeed
                else -> 0f
            }
            val blockedAtLeft = enemy.x <= enemy.patrolMinX && desiredVx < 0f
            val blockedAtRight = enemy.x >= enemy.patrolMaxX && desiredVx > 0f
            enemy.vx = if (blockedAtLeft || blockedAtRight) 0f else desiredVx

            if (enemy.attackCooldownTimer <= 0f && distance <= RANGED_FIRE_RANGE) {
                enemy.isTelegraphing = true
                enemy.telegraphTimer = enemy.telegraphDuration
                enemy.vx = 0f
            }
        } else {
            enemy.vx = 0f
        }
    }

    private fun updateChaserAi(enemy: Enemy, player: Player, dt: Float) {
        val dx = player.centerX - enemy.centerX
        if (abs(dx) > 6f) {
            enemy.facing = if (dx < 0f) FacingDirection.LEFT else FacingDirection.RIGHT
            val targetVx = enemy.facing.sign * enemy.chaseSpeed
            enemy.vx = moveTowards(enemy.vx, targetVx, CHASER_ACCEL * dt)
        } else {
            enemy.vx = moveTowards(enemy.vx, 0f, CHASER_ACCEL * dt)
        }

        if (enemy.isGrounded && enemy.jumpCooldownTimer <= 0f) {
            val playerAbove = player.bottom < enemy.top + 12f && abs(dx) < 340f
            val hazardAhead = isHazardDirectlyAhead(enemy)
            if (playerAbove || hazardAhead) {
                enemy.vy = enemy.jumpVelocity
                enemy.isGrounded = false
                enemy.jumpCooldownTimer = CHASER_JUMP_COOLDOWN
            }
        }
    }

    private fun isHazardDirectlyAhead(enemy: Enemy): Boolean {
        val hazards = state.room.hazards
        val lookAhead = 34f
        val probeX = if (enemy.facing == FacingDirection.RIGHT) {
            enemy.right + lookAhead
        } else {
            enemy.left - lookAhead
        }
        for (i in hazards.indices) {
            val h = hazards[i]
            val nearFloorLevel = abs(enemy.bottom - h.bottom) <= 24f
            if (nearFloorLevel && probeX >= h.left && probeX <= h.right) {
                return true
            }
        }
        return false
    }

    private fun moveAndCollideEnemyX(enemy: Enemy, platforms: List<Platform>, dt: Float): Boolean {
        enemy.x += enemy.vx * dt
        var hitSolid = false

        for (i in platforms.indices) {
            val platform = platforms[i]
            if (platform.isOneWay) continue
            if (!enemy.intersects(platform)) continue

            if (enemy.vx > 0f) {
                enemy.x = platform.left - enemy.width
            } else if (enemy.vx < 0f) {
                enemy.x = platform.right
            }
            enemy.vx = 0f
            hitSolid = true
        }
        return hitSolid
    }

    private fun moveAndCollideEnemyY(enemy: Enemy, platforms: List<Platform>, dt: Float) {
        val prevBottom = enemy.bottom
        enemy.y += enemy.vy * dt
        enemy.isGrounded = false

        for (i in platforms.indices) {
            val platform = platforms[i]
            if (platform.isOneWay) {
                if (enemy.vy < 0f) continue
                val overlapsHorizontally = enemy.right > platform.left && enemy.left < platform.right
                val crossedTop = prevBottom <= platform.top + ONE_WAY_SNAP_TOLERANCE &&
                    enemy.bottom >= platform.top
                if (overlapsHorizontally && crossedTop) {
                    enemy.y = platform.top - enemy.height
                    enemy.vy = 0f
                    enemy.isGrounded = true
                }
            } else {
                if (!enemy.intersects(platform)) continue
                if (enemy.vy >= 0f) {
                    enemy.y = platform.top - enemy.height
                    enemy.vy = 0f
                    enemy.isGrounded = true
                } else {
                    enemy.y = platform.bottom
                    enemy.vy = 0f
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

        state.projectiles.add(
            Projectile(
                x = spawnX,
                y = spawnY,
                width = projectileWidth,
                height = projectileHeight,
                vx = player.facing.sign * stats.projectileSpeed,
                damage = stats.projectileDamage,
                fromPlayer = true
            )
        )
        player.attackCooldownTimer = stats.attackCooldown
        player.muzzleFlashTimer = MUZZLE_FLASH_DURATION
    }

    private fun spawnEnemyProjectile(enemy: Enemy, player: Player) {
        val projectileWidth = 18f
        val projectileHeight = 10f
        val spawnX = if (enemy.facing == FacingDirection.RIGHT) {
            enemy.right + 2f
        } else {
            enemy.left - projectileWidth - 2f
        }
        val spawnY = enemy.centerY - projectileHeight * 0.5f

        val dx = player.centerX - (spawnX + projectileWidth * 0.5f)
        val dy = player.centerY - (spawnY + projectileHeight * 0.5f)
        val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)

        state.projectiles.add(
            Projectile(
                x = spawnX,
                y = spawnY,
                width = projectileWidth,
                height = projectileHeight,
                vx = (dx / len) * enemy.projectileSpeed,
                vy = (dy / len) * enemy.projectileSpeed,
                damage = enemy.projectileDamage,
                fromPlayer = false,
                maxLifeTime = 3.0f
            )
        )
    }

    private fun updateProjectiles(dt: Float) {
        val projectiles = state.projectiles
        val platforms = state.room.platforms
        val enemies = state.enemies
        val player = state.player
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
            }

            if (p.isActive) {
                for (j in platforms.indices) {
                    val platform = platforms[j]
                    if (!platform.isOneWay && p.intersects(platform)) {
                        p.isActive = false
                        break
                    }
                }
            }

            if (p.isActive) {
                if (p.fromPlayer) {
                    for (j in enemies.lastIndex downTo 0) {
                        val enemy = enemies[j]
                        if (enemy.isAlive && p.intersects(enemy)) {
                            enemy.takeDamage(p.damage)
                            p.isActive = false
                            if (!enemy.isAlive) {
                                enemies.removeAt(j)
                            }
                            break
                        }
                    }
                } else {
                    if (p.intersects(player) && !player.isInvulnerable) {
                        damagePlayer(p.damage, p.centerX)
                        p.isActive = false
                    }
                }
            }

            if (!p.isActive) {
                projectiles.removeAt(i)
            }
        }
    }

    private fun checkPlayerHazardsAndContacts() {
        val player = state.player
        if (player.isInvulnerable) return

        val enemies = state.enemies
        for (i in enemies.indices) {
            val enemy = enemies[i]
            if (enemy.isAlive && player.intersects(enemy)) {
                damagePlayer(enemy.contactDamage, enemy.centerX)
                return
            }
        }

        val hazards = state.room.hazards
        for (i in hazards.indices) {
            val hazard = hazards[i]
            if (player.intersects(hazard)) {
                damagePlayer(hazard.damage, hazard.centerX)
                return
            }
        }
    }

    private fun damagePlayer(amount: Int, sourceCenterX: Float) {
        val player = state.player
        if (player.isInvulnerable || amount <= 0) return

        player.hp = max(0, player.hp - amount)
        player.hurtInvulnTimer = player.stats.hurtInvulnerabilityDuration
        player.hitFlashTimer = PLAYER_HIT_FLASH_DURATION
        player.knockbackTimer = PLAYER_KNOCKBACK_DURATION

        val knockDir = if (player.centerX < sourceCenterX) -1f else 1f
        player.vx = knockDir * player.stats.knockbackVx
        player.vy = player.stats.knockbackVy
        player.isGrounded = false
        player.standingOnOneWay = false
    }

    private fun updateGateAndProgression() {
        val gate = state.room.exitGate
        gate.isOpen = state.enemies.isEmpty()

        if (gate.isOpen && state.player.intersects(gate)) {
            if (state.room.sectorNumber < state.room.totalSectors) {
                loadSector(
                    sectorNumber = state.room.sectorNumber + 1,
                    preservePlayerHp = true
                )
            } else {
                // Temporary v0.2 loop until Final Boss & Escape Pod are added in Iteration 3
                restartRunFromSector1()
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

        const val PLAYER_HIT_FLASH_DURATION = 0.14f
        const val PLAYER_KNOCKBACK_DURATION = 0.15f
        const val KNOCKBACK_DRAG = 1400f

        const val ENEMY_GRAVITY = 1950f
        const val ENEMY_MAX_FALL_SPEED = 1050f

        const val MELEE_DETECT_RANGE_X = 340f
        const val MELEE_DETECT_RANGE_Y = 130f

        const val RANGED_DETECT_RANGE = 780f
        const val RANGED_FIRE_RANGE = 680f
        const val RANGED_MIN_SPACING = 210f
        const val RANGED_MAX_SPACING = 520f

        const val CHASER_ACCEL = 1650f
        const val CHASER_JUMP_COOLDOWN = 0.65f
    }
}
