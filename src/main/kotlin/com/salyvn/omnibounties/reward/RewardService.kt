package com.salyvn.omnibounties.reward

import com.salyvn.omnibounties.OmniBountiesPlugin
import com.salyvn.omnibounties.bounty.BountyTemplate
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.entity.Player

/**
 * Grants bounty rewards: console commands (global region thread), optional Vault money, and vanilla XP.
 * Vault is a soft dependency; money rewards are skipped when Vault is absent or economy.enabled is false.
 */
class RewardService(private val plugin: OmniBountiesPlugin) {

    private var economy: Economy? = null

    init {
        if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
            val rsp = Bukkit.getServicesManager().getRegistration(Economy::class.java)
            economy = rsp?.provider
            if (economy != null) plugin.logger.info("Hooked Vault economy for bounty rewards.")
        }
    }

    /** Grant all rewards from [template] to [player] safely on Paper and Folia. */
    fun grant(player: Player, template: BountyTemplate) {
        if (template.rewardCommands.isNotEmpty()) {
            val playerName = player.name
            val commands = template.rewardCommands
                .map { it.replace("%player%", playerName).removePrefix("/") }
                .filter { it.isNotBlank() }
            if (commands.isNotEmpty()) {
                plugin.server.globalRegionScheduler.run(plugin) { _ ->
                    val console = Bukkit.getConsoleSender()
                    for (cmd in commands) {
                        Bukkit.dispatchCommand(console, cmd)
                    }
                }
            }
        }
        if (plugin.bountyConfig.economyEnabled && template.rewardMoney > 0.0) {
            economy?.depositPlayer(player, template.rewardMoney)
        }
        if (template.rewardXp > 0) {
            player.scheduler.run(plugin, { _ ->
                if (player.isOnline) player.giveExp(template.rewardXp)
            }, null)
        }
    }

    fun hasEconomy(): Boolean = economy != null && plugin.bountyConfig.economyEnabled
}
