package com.example.mygame.model

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Starting clone mutations rolled for each clone rebirth.
 * Adjusts base [PlayerStats] for the entire run.
 */
enum class MutationType(
    val title: String,
    val description: String
) {
    LIGHT_BONES(
        title = "Легкі кістки",
        description = "+15% швидкість руху, -10 макс. ХП"
    ),
    REINFORCED_ARMOR(
        title = "Підсилена броня",
        description = "+30 макс. ХП, -8% швидкість руху"
    ),
    OVERLOADED_EMITTER(
        title = "Перевантажений емітер",
        description = "+25% шкода пострілів, +15% кд атаки"
    ),
    ACCELERATED_REFLEXES(
        title = "Прискорені рефлекси",
        description = "-25% кулдаун ривка"
    ),
    STABLE_GENOME(
        title = "Стабільний геном",
        description = "+10 макс. ХП, -10% кулдаун атаки"
    )
}

object MutationCatalog {
    fun random(random: Random = Random.Default, exclude: MutationType? = null): MutationType {
        val all = MutationType.entries
        val pool = if (exclude != null && all.size > 1) {
            all.filter { it != exclude }
        } else {
            all
        }
        return pool[random.nextInt(pool.size)]
    }

    fun applyTo(mutation: MutationType, stats: PlayerStats) {
        when (mutation) {
            MutationType.LIGHT_BONES -> {
                stats.moveSpeed *= 1.15f
                stats.maxHp = (stats.maxHp - 10).coerceAtLeast(30)
            }

            MutationType.REINFORCED_ARMOR -> {
                stats.maxHp += 30
                stats.moveSpeed *= 0.92f
            }

            MutationType.OVERLOADED_EMITTER -> {
                stats.projectileDamage = (stats.projectileDamage * 1.25f).roundToInt()
                stats.attackCooldown *= 1.15f
            }

            MutationType.ACCELERATED_REFLEXES -> {
                stats.dashCooldown = (stats.dashCooldown * 0.75f).coerceAtLeast(0.25f)
            }

            MutationType.STABLE_GENOME -> {
                stats.maxHp += 10
                stats.attackCooldown = (stats.attackCooldown * 0.90f).coerceAtLeast(0.08f)
            }
        }
    }
}
