package com.salyvn.omnibounties.listener

import com.salyvn.omnibounties.bounty.BountyManager
import com.salyvn.omnibounties.bounty.BountyObjective
import io.lumine.mythic.bukkit.MythicBukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.inventory.CraftItemEvent
import org.bukkit.event.player.PlayerFishEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

/**
 * Translates vanilla and MythicMobs events into bounty progress updates and handles
 * async player data preload/unload on join and quit.
 */
class BountyProgressListener(private val manager: BountyManager) : Listener {

    private val mythicPresent: Boolean =
        try { Class.forName("io.lumine.mythic.bukkit.MythicBukkit"); true } catch (_: Throwable) { false }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) {
        manager.preloadAsync(event.player.uniqueId)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        manager.unloadAsync(event.player.uniqueId)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onEntityDeath(event: EntityDeathEvent) {
        val killer = event.entity.killer ?: return

        if (mythicPresent) {
            val mythicId = runCatching {
                MythicBukkit.inst().mobManager.getActiveMob(event.entity.uniqueId).orElse(null)?.type?.internalName
            }.getOrNull()
            if (mythicId != null) {
                manager.recordProgress(killer, BountyObjective.KILL_MYTHIC, mythicId)
                return
            }
        }

        if (event.entity is Player) {
            manager.recordProgress(killer, BountyObjective.KILL_PLAYER, "*")
        } else {
            manager.recordProgress(killer, BountyObjective.KILL_MOB, event.entity.type.name)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        manager.recordProgress(event.player, BountyObjective.BREAK_BLOCK, event.block.type.name)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onFish(event: PlayerFishEvent) {
        if (event.state == PlayerFishEvent.State.CAUGHT_FISH) {
            manager.recordProgress(event.player, BountyObjective.FISH, "*")
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onCraft(event: CraftItemEvent) {
        val player = event.whoClicked as? Player ?: return
        val result = event.recipe.result
        val amount = result.amount.coerceAtLeast(1)
        manager.recordProgress(player, BountyObjective.CRAFT, result.type.name, amount)
    }
}
