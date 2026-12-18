package com.example.mygame.model

import kotlin.math.max

enum class EnemyType {
    /** Patrols a platform/zone, notices the player at medium distance, deals contact damage. */
    MELEE,

    /** Holds position/spacing, telegraphs briefly (~0.3s) and fires an enemy projectile. */
    RANGED,

    /** Smaller, faster hunter that actively chases horizontally and leaps onto ledges. */
    CHASER
}

class Enemy(
    val type: EnemyType,
    var x: Float,
    var y: Float,
    val width: Float,
    val height: Float,
    val maxHp: Int,
    val contactDamage: Int,
    val moveSpeed: Float,
    val chaseSpeed: Float = moveSpeed,
    val patrolMinX: Float = 48f,
    val patrolMaxX: Float = WorldConfig.WORLD_WIDTH - 48f - width,
    val fireCooldown: Float = 1.8f,
    val telegraphDuration: Float = 0.30f,
    val projectileSpeed: Float = 520f,
    val projectileDamage: Int = 15,
    val jumpVelocity: Float = -720f,
    var facing: FacingDirection = FacingDirection.LEFT
) : Aabb {
    var vx: Float = 0f
    var vy: Float = 0f
    var hp: Int = maxHp

    var isGrounded: Boolean = false
    var hitFlashTimer: Float = 0f

    var attackCooldownTimer: Float = fireCooldown * 0.5f
    var telegraphTimer: Float = 0f
    var isTelegraphing: Boolean = false

    var jumpCooldownTimer: Float = 0f

    override val left: Float get() = x
    override val top: Float get() = y
    override val right: Float get() = x + width
    override val bottom: Float get() = y + height

    val isAlive: Boolean
        get() = hp > 0

    val hpRatio: Float
        get() = if (maxHp > 0) (hp.toFloat() / maxHp.toFloat()).coerceIn(0f, 1f) else 0f

    fun takeDamage(amount: Int) {
        if (amount <= 0 || !isAlive) return
        hp = max(0, hp - amount)
        hitFlashTimer = HIT_FLASH_DURATION
    }

    companion object {
        const val HIT_FLASH_DURATION = 0.12f

        fun createMelee(
            x: Float,
            surfaceY: Float,
            patrolMinX: Float,
            patrolMaxX: Float
        ): Enemy {
            val width = 44f
            val height = 56f
            return Enemy(
                type = EnemyType.MELEE,
                x = x,
                y = surfaceY - height,
                width = width,
                height = height,
                maxHp = 60,
                contactDamage = 18,
                moveSpeed = 135f,
                chaseSpeed = 205f,
                patrolMinX = patrolMinX,
                patrolMaxX = max(patrolMinX, patrolMaxX - width)
            )
        }

        fun createRanged(
            x: Float,
            surfaceY: Float,
            patrolMinX: Float,
            patrolMaxX: Float
        ): Enemy {
            val width = 40f
            val height = 48f
            return Enemy(
                type = EnemyType.RANGED,
                x = x,
                y = surfaceY - height,
                width = width,
                height = height,
                maxHp = 40,
                contactDamage = 12,
                moveSpeed = 110f,
                chaseSpeed = 110f,
                patrolMinX = patrolMinX,
                patrolMaxX = max(patrolMinX, patrolMaxX - width),
                fireCooldown = 1.85f,
                telegraphDuration = 0.30f,
                projectileSpeed = 520f,
                projectileDamage = 15
            )
        }

        fun createChaser(
            x: Float,
            surfaceY: Float
        ): Enemy {
            val width = 32f
            val height = 36f
            return Enemy(
                type = EnemyType.CHASER,
                x = x,
                y = surfaceY - height,
                width = width,
                height = height,
                maxHp = 40,
                contactDamage = 15,
                moveSpeed = 275f,
                chaseSpeed = 275f,
                patrolMinX = 48f,
                patrolMaxX = WorldConfig.WORLD_WIDTH - 48f - width,
                jumpVelocity = -720f
            )
        }
    }
}
