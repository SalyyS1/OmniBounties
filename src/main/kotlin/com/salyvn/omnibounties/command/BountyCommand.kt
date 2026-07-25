package com.salyvn.omnibounties.command

import com.salyvn.omnibounties.OmniBountiesPlugin
import com.salyvn.omnibounties.util.TextUtil
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import org.bukkit.Bukkit
import org.bukkit.entity.Player

/**
 * Registers the /bounty command tree via the Paper Lifecycle + Brigadier API:
 *   /bounty         -> open Daily & Weekly Contract Board GUI
 *   /bounty claim   -> claim all completed bounties
 *   /bounty version -> display plugin version, hooks, and async update status
 *   /bounty admin   -> open Admin Control Panel GUI (perm: omnibounties.admin)
 *   /bounty reload  -> reload config.yml (perm: omnibounties.admin)
 */
class BountyCommand(private val plugin: OmniBountiesPlugin) {

    fun register() {
        plugin.lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) { event ->
            val root = Commands.literal("bounty")
                .requires { it.sender.hasPermission("omnibounties.use") }
                .executes { ctx ->
                    val player = ctx.source.sender as? Player
                    if (player == null) {
                        ctx.source.sender.sendMessage(TextUtil.colorize("&cPlayers only."))
                        return@executes 1
                    }
                    plugin.bountyGui.open(player)
                    1
                }
                .then(
                    Commands.literal("claim")
                        .requires { it.sender.hasPermission("omnibounties.use") }
                        .executes { ctx ->
                            val player = ctx.source.sender as? Player ?: run {
                                ctx.source.sender.sendMessage(TextUtil.colorize("&cPlayers only."))
                                return@executes 1
                            }
                            val n = plugin.bountyManager.claimCompleted(player)
                            if (n > 0) {
                                player.sendMessage(TextUtil.colorize("&aClaimed &e$n &abounty reward(s)."))
                            } else {
                                player.sendMessage(TextUtil.colorize("&7No completed bounties to claim."))
                            }
                            1
                        },
                )
                .then(
                    Commands.literal("version")
                        .requires { it.sender.hasPermission("omnibounties.use") }
                        .executes { ctx ->
                            val sender = ctx.source.sender
                            sender.sendMessage(TextUtil.colorize("&6OmniBounties &fv${plugin.pluginMeta.version}"))
                            sender.sendMessage(TextUtil.colorize("&7Server: &f${Bukkit.getName()} ${Bukkit.getMinecraftVersion()} &7(Folia-safe)"))
                            sender.sendMessage(
                                TextUtil.colorize(
                                    "&7Vault Economy: " + if (plugin.rewardService.hasEconomy()) "&aHooked" else "&7Not hooked",
                                ),
                            )
                            sender.sendMessage(TextUtil.colorize(plugin.updateChecker.statusLine()))
                            1
                        },
                )
                .then(
                    Commands.literal("admin")
                        .requires { it.sender.hasPermission("omnibounties.admin") }
                        .executes { ctx ->
                            val player = ctx.source.sender as? Player ?: run {
                                ctx.source.sender.sendMessage(TextUtil.colorize("&cPlayers only."))
                                return@executes 1
                            }
                            plugin.bountyGui.openAdmin(player)
                            1
                        },
                )
                .then(
                    Commands.literal("reload")
                        .requires { it.sender.hasPermission("omnibounties.admin") }
                        .executes { ctx ->
                            plugin.reload()
                            ctx.source.sender.sendMessage(TextUtil.colorize("&aOmniBounties reloaded."))
                            1
                        },
                )
                .build()

            event.registrar().register(root, "Bounty board commands", listOf("bounties"))
        }
    }
}
