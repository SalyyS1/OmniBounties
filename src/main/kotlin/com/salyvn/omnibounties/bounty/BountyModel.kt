package com.salyvn.omnibounties.bounty

import java.util.concurrent.ThreadLocalRandom

/** Objective kinds a bounty can track. */
enum class BountyObjective {
    KILL_MOB,        // vanilla EntityType kills
    KILL_MYTHIC,     // MythicMobs internal mob id kills (soft dep)
    KILL_PLAYER,     // PvP kills
    BREAK_BLOCK,     // block break (mining/gathering)
    FISH,            // items fished
    CRAFT,           // items crafted
}

/** Rotation cadence for a bounty pool. */
enum class BountyRotation {
    DAILY,
    WEEKLY,
}

/**
 * Static bounty definition loaded from config. Immutable template; per-player
 * progress lives in [PlayerBountyProgress].
 */
data class BountyTemplate(
    val id: String,
    val displayName: String,
    val objective: BountyObjective,
    /** Target key: EntityType name, MythicMobs id, Material name, or "*" for any. */
    val target: String,
    val amount: Int,
    val rotation: BountyRotation,
    val weight: Int,
    val lore: List<String>,
    /** Reward commands run as console; supports %player% placeholder. */
    val rewardCommands: List<String>,
    val rewardMoney: Double,
    val rewardXp: Int,
) {
    /** True if the given target key satisfies this bounty (supports wildcard). */
    fun matches(key: String): Boolean = target == "*" || target.equals(key, ignoreCase = true)
}

/** Mutable per-player progress on a single active bounty. */
data class PlayerBountyProgress(
    val templateId: String,
    var progress: Int,
    var completed: Boolean,
    var claimed: Boolean,
)

/** Pure weighted sampler without replacement for bounty rotation pools. */
object BountySampler {
    fun weightedSample(pool: List<BountyTemplate>, count: Int): List<BountyTemplate> {
        if (pool.isEmpty() || count <= 0) return emptyList()
        val remaining = pool.toMutableList()
        val result = mutableListOf<BountyTemplate>()
        val rng = ThreadLocalRandom.current()
        repeat(minOf(count, pool.size)) {
            val totalWeight = remaining.sumOf { it.weight.coerceAtLeast(1) }
            var roll = rng.nextInt(totalWeight)
            val iterator = remaining.iterator()
            while (iterator.hasNext()) {
                val t = iterator.next()
                roll -= t.weight.coerceAtLeast(1)
                if (roll < 0) {
                    result.add(t)
                    iterator.remove()
                    break
                }
            }
        }
        return result
    }
}
