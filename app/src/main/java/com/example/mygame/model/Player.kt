package com.example.mygame.model

enum class FacingDirection(val sign: Float) {
    LEFT(-1f),
    RIGHT(1f)
}

data class DashGhost(
    val x: Float,
    val y: Float,
    var alpha: Float
)

/**
 * Modifiable gameplay statistics for the player.
 * Adjusted cleanly by clone mutations at run start and upgrade modules between sectors.
 */
data class PlayerStats(
    var moveSpeed: Float = 380f,
    var groundAcceleration: Float = 3200f,
    var groundDeceleration: Float = 3800f,
    var airAcceleration: Float = 2200f,
    var airDeceleration: Float = 1200f,
    var gravity: Float = 1950f,
    var maxFallSpeed: Float = 1050f,
    var jumpVelocity: Float = -760f,
    var coyoteTime: Float = 0.10f,
    var jumpBufferTime: Float = 0.10f,
    var dropThroughDuration: Float = 0.22f,
    var dashSpeed: Float = 940f,
    var dashDuration: Float = 0.15f,
    var dashCooldown: Float = 1.0f,
    var attackCooldown: Float = 0.25f,
    var projectileSpeed: Float = 960f,
    var projectileDamage: Int = 20,
    var projectileCount: Int = 1,
    var hurtInvulnerabilityDuration: Float = 0.80f,
    var knockbackVx: Float = 320f,
    var knockbackVy: Float = -260f,
    var maxHp: Int = 100
)

class Player(
    var x: Float,
    var y: Float,
    val width: Float = 40f,
    val height: Float = 64f,
    var stats: PlayerStats = PlayerStats()
) : Aabb {
    var vx: Float = 0f
    var vy: Float = 0f
    var facing: FacingDirection = FacingDirection.RIGHT

    var hp: Int = stats.maxHp
    val maxHp: Int
        get() = stats.maxHp

    var isGrounded: Boolean = false
    var standingOnOneWay: Boolean = false
    var coyoteTimer: Float = 0f
    var jumpBufferTimer: Float = 0f
    var dropThroughTimer: Float = 0f

    var isDashing: Boolean = false
    var dashTimer: Float = 0f
    var dashCooldownTimer: Float = 0f
    var dashDirection: Float = 1f
    var dashTrailTimer: Float = 0f

    var hurtInvulnTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var knockbackTimer: Float = 0f

    var attackCooldownTimer: Float = 0f
    var muzzleFlashTimer: Float = 0f

    val dashGhosts: MutableList<DashGhost> = mutableListOf()

    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height

    val isInvulnerable: Boolean
        get() = isDashing || hurtInvulnTimer > 0f

    val isHurtInvulnerable: Boolean
        get() = hurtInvulnTimer > 0f

    val canDash: Boolean
        get() = !isDashing && dashCooldownTimer <= 0f

    val canShoot: Boolean
        get() = attackCooldownTimer <= 0f

    val dashReadyRatio: Float
        get() = if (stats.dashCooldown <= 0f) {
            1f
        } else {
            1f - (dashCooldownTimer / stats.dashCooldown).coerceIn(0f, 1f)
        }

    /**
     * Reposition player at the entrance of a new sector while preserving current HP & stats.
     */
    fun resetForNewSector(spawnX: Float, spawnY: Float) {
        x = spawnX
        y = spawnY
        vx = 0f
        vy = 0f
        facing = FacingDirection.RIGHT
        isGrounded = false
        standingOnOneWay = false
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        dropThroughTimer = 0f
        isDashing = false
        dashTimer = 0f
        dashCooldownTimer = 0f
        dashDirection = 1f
        dashTrailTimer = 0f
        hitFlashTimer = 0f
        knockbackTimer = 0f
        attackCooldownTimer = 0f
        muzzleFlashTimer = 0f
        dashGhosts.clear()
    }

    /**
     * Full position/HP reset preserving current stats.
     */
    fun resetAt(spawnX: Float, spawnY: Float) {
        resetForNewSector(spawnX, spawnY)
        hp = stats.maxHp
        hurtInvulnTimer = 0f
    }

    /**
     * Starts a fresh run: resets PlayerStats to base values, applies the clone's mutation,
     * and restores full HP at the spawn point.
     */
    fun resetForNewRun(spawnX: Float, spawnY: Float, mutation: MutationType) {
        stats = PlayerStats()
        MutationCatalog.applyTo(mutation, stats)
        resetAt(spawnX, spawnY)
    }
}
