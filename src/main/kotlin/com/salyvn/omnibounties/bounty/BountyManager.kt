package com.salyvn.omnibounties.bounty

import com.salyvn.omnibounties.config.BountyConfig
import com.salyvn.omnibounties.reward.RewardService
import com.salyvn.omnibounties.store.PlayerBountyData
import com.salyvn.omnibounties.store.PlayerBountyStore
import com.salyvn.omnibounties.util.TextUtil
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Owns bounty rotation and per-player progress mutation. Each player is assigned a
 * weighted subset of daily and weekly contracts, refreshed when their rotation window elapses.
 */
class BountyManager(
    private val plugin: JavaPlugin,
    private val config: BountyConfig,
    private val store: PlayerBountyStore,
    private val rewardService: RewardService,
) {
    private var autosaveTask: ScheduledTask? = null

    private val templatesById: Map<String, BountyTemplate>
        get() = config.templates.associateBy { it.id }

    private val dailyWindowMs: Long
        get() = config.dailyHours * 60L * 60L * 1000L

    private val weeklyWindowMs: Long
        get() = config.weeklyDays * 24L * 60L * 60L * 1000L

    fun start() {
        autosaveTask = plugin.server.asyncScheduler.runAtFixedRate(
            plugin,
            { _ -> store.saveAll() },
            5L,
            5L,
            TimeUnit.MINUTES,
        )
    }

    fun shutdown() {
        autosaveTask?.cancel()
        autosaveTask = null
        store.saveAll()
    }

    fun reload() {
        store.pruneMissing(templatesById.keys)
    }

    /** Get (or assign) the active bounties for a player, refreshing expired rotations. */
    fun activeBounties(player: Player): List<Pair<BountyTemplate, PlayerBountyProgress>> {
        val data = store.get(player.uniqueId)
        val now = System.currentTimeMillis()
        var dirty = false

        if (now >= data.dailyExpiry) {
            assignRotation(data, BountyRotation.DAILY, config.dailyCount)
            data.dailyExpiry = now + dailyWindowMs
            dirty = true
        }
        if (now >= data.weeklyExpiry) {
            assignRotation(data, BountyRotation.WEEKLY, config.weeklyCount)
            data.weeklyExpiry = now + weeklyWindowMs
            dirty = true
        }
        if (dirty) store.markDirty(player.uniqueId)

        return data.active.mapNotNull { progress ->
            val template = templatesById[progress.templateId] ?: return@mapNotNull null
            template to progress
        }
    }

    /** Immediately force-rotates a player's DAILY or WEEKLY contract pool. */
    fun forceRotate(player: Player, rotation: BountyRotation): Int {
        val data = store.get(player.uniqueId)
        val now = System.currentTimeMillis()
        val count = if (rotation == BountyRotation.DAILY) config.dailyCount else config.weeklyCount
        assignRotation(data, rotation, count)
        if (rotation == BountyRotation.DAILY) {
            data.dailyExpiry = now + dailyWindowMs
        } else {
            data.weeklyExpiry = now + weeklyWindowMs
        }
        store.markDirty(player.uniqueId)
        return data.active.count { templatesById[it.templateId]?.rotation == rotation }
    }

    /** Immediately force-rotates the specified pool for all online players. */
    fun forceRotateAll(rotation: BountyRotation): Int {
        val players = plugin.server.onlinePlayers.toList()
        players.forEach { forceRotate(it, rotation) }
        return players.size
    }

    /** Adds sample progress to all incomplete active contracts (admin testing helper). */
    fun addSampleProgress(player: Player, amount: Int = 5): Int {
        val active = activeBounties(player)
        var updated = 0
        for ((template, progress) in active) {
            if (progress.completed) continue
            progress.progress = (progress.progress + amount).coerceAtMost(template.amount)
            updated++
            if (progress.progress >= template.amount) {
                progress.completed = true
                player.sendMessage(
                    TextUtil.colorize("&a&lBounty complete! &f${template.displayName} &7- claim with &e/bounty claim"),
                )
            }
        }
        if (updated > 0) store.markDirty(player.uniqueId)
        return updated
    }

    /** Marks the first incomplete contract as completed so an admin can test claiming immediately. */
    fun completeNextForTest(player: Player): BountyTemplate? {
        val active = activeBounties(player)
        val next = active.firstOrNull { !it.second.completed } ?: return null
        next.second.progress = next.first.amount
        next.second.completed = true
        store.markDirty(player.uniqueId)
        return next.first
    }

    private fun assignRotation(data: PlayerBountyData, rotation: BountyRotation, count: Int) {
        val keepIds = data.active.filter { p ->
            templatesById[p.templateId]?.rotation != rotation
        }.map { it.templateId }.toSet()

        data.active.removeAll { p -> templatesById[p.templateId]?.rotation == rotation }

        val pool = config.byRotation(rotation).filter { it.id !in keepIds }
        val drawn = BountySampler.weightedSample(pool, count)
        for (template in drawn) {
            data.active.add(PlayerBountyProgress(template.id, 0, completed = false, claimed = false))
        }
    }

    /** Record progress toward any matching active bounty for [player]. */
    fun recordProgress(player: Player, objective: BountyObjective, targetKey: String, amount: Int = 1) {
        if (amount <= 0) return
        val active = activeBounties(player)
        var changed = false
        for ((template, progress) in active) {
            if (progress.completed) continue
            if (template.objective != objective) continue
            if (!template.matches(targetKey)) continue

            progress.progress += amount
            changed = true
            if (progress.progress >= template.amount) {
                progress.progress = template.amount
                progress.completed = true
                player.sendMessage(
                    TextUtil.colorize("&a&lBounty complete! &f${template.displayName} &7- claim with &e/bounty claim"),
                )
            }
        }
        if (changed) store.markDirty(player.uniqueId)
    }

    /** Claim a single completed-but-unclaimed bounty by template ID. */
    fun claimSingle(player: Player, templateId: String): Boolean {
        val active = activeBounties(player)
        val match = active.firstOrNull { it.first.id == templateId } ?: return false
        val (template, progress) = match
        if (!progress.completed || progress.claimed) return false
        rewardService.grant(player, template)
        progress.claimed = true
        store.markDirty(player.uniqueId)
        return true
    }

    /** Claim all completed-but-unclaimed bounties. Returns count claimed. */
    fun claimCompleted(player: Player): Int {
        val active = activeBounties(player)
        var claimed = 0
        for ((template, progress) in active) {
            if (progress.completed && !progress.claimed) {
                rewardService.grant(player, template)
                progress.claimed = true
                claimed++
            }
        }
        if (claimed > 0) store.markDirty(player.uniqueId)
        return claimed
    }

    fun dailyRemainingMs(player: Player): Long {
        val expiry = store.get(player.uniqueId).dailyExpiry
        return (expiry - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun weeklyRemainingMs(player: Player): Long {
        val expiry = store.get(player.uniqueId).weeklyExpiry
        return (expiry - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun preloadAsync(uuid: UUID) {
        plugin.server.asyncScheduler.runNow(plugin) { _ -> store.preload(uuid) }
    }

    fun unloadAsync(uuid: UUID) {
        plugin.server.asyncScheduler.runNow(plugin) { _ -> store.unload(uuid) }
    }

    fun uuidActive(uuid: UUID): List<PlayerBountyProgress> = store.get(uuid).active
}
