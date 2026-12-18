package com.example.mygame.model

import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Temporary in-run upgrade modules offered in 1-of-3 drafts between sectors.
 */
enum class UpgradeModule(
    val title: String,
    val description: String
) {
    AFTERBURNER(
        title = "Форсаж",
        description = "+15% швидкість руху"
    ),
    PLASMA_CORE(
        title = "Плазмове ядро",
        description = "+30% шкода пострілів"
    ),
    FAST_RELOAD(
        title = "Швидка перезарядка",
        description = "-20% кулдаун атаки"
    ),
    NANO_SHIELD(
        title = "Нано-щит",
        description = "+25 макс. ХП та +25 поточного ХП"
    ),
    PHASE_BOOSTER(
        title = "Фазовий прискорювач",
        description = "-25% кд ривка та +15% дистанція ривка"
    ),
    MED_INJECTOR(
        title = "Мед-ін'єктор",
        description = "Відновлення +40 ХП"
    ),
    DOUBLE_PULSE(
        title = "Подвійний імпульс",
        description = "+1 снаряд у залпі (макс. 3)"
    )
}

object ModuleCatalog {
    const val MAX_PROJECTILES_PER_VOLLEY = 3

    /**
     * Draws up to [count] unique random modules eligible for the current player build.
     */
    fun drawDraftOptions(
        player: Player,
        count: Int = 3,
        random: Random = Random.Default
    ): List<UpgradeModule> {
        val eligible = UpgradeModule.entries.filter { module ->
            if (module == UpgradeModule.DOUBLE_PULSE) {
                player.stats.projectileCount < MAX_PROJECTILES_PER_VOLLEY
            } else {
                true
            }
        }.toMutableList()

        eligible.shuffle(random)
        return eligible.take(min(count, eligible.size))
    }

    fun applyTo(module: UpgradeModule, player: Player) {
        val stats = player.stats
        when (module) {
            UpgradeModule.AFTERBURNER -> {
                stats.moveSpeed *= 1.15f
            }

            UpgradeModule.PLASMA_CORE -> {
                stats.projectileDamage = (stats.projectileDamage * 1.30f).roundToInt()
            }

            UpgradeModule.FAST_RELOAD -> {
                stats.attackCooldown = (stats.attackCooldown * 0.80f).coerceAtLeast(0.08f)
            }

            UpgradeModule.NANO_SHIELD -> {
                stats.maxHp += 25
                player.hp = min(stats.maxHp, player.hp + 25)
            }

            UpgradeModule.PHASE_BOOSTER -> {
                stats.dashCooldown = (stats.dashCooldown * 0.75f).coerceAtLeast(0.25f)
                stats.dashSpeed *= 1.15f
            }

            UpgradeModule.MED_INJECTOR -> {
                player.hp = min(stats.maxHp, player.hp + 40)
            }

            UpgradeModule.DOUBLE_PULSE -> {
                stats.projectileCount = min(MAX_PROJECTILES_PER_VOLLEY, stats.projectileCount + 1)
            }
        }
    }
}
