package com.salyvn.omnibounties.gui

import com.salyvn.omnibounties.OmniBountiesPlugin
import com.salyvn.omnibounties.bounty.BountyRotation
import com.salyvn.omnibounties.bounty.BountyTemplate
import com.salyvn.omnibounties.bounty.PlayerBountyProgress
import com.salyvn.omnibounties.util.TextUtil
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack

/**
 * Config-driven native Paper Chest GUIs for OmniBounties:
 * - /bounty       : Daily & Weekly Contract Board (click-to-claim, live timers, progress bars)
 * - /bounty admin : Admin Control Panel (force-rotate pools, sample progress, claim-test, reload)
 */
class BountyGui(private val plugin: OmniBountiesPlugin) : Listener {

    private class BoardHolder(val slotToTemplateId: Map<Int, String>) : InventoryHolder {
        lateinit var inv: Inventory
        override fun getInventory(): Inventory = inv
    }

    private class AdminHolder : InventoryHolder {
        lateinit var inv: Inventory
        override fun getInventory(): Inventory = inv
    }

    fun open(player: Player) {
        val cfg = plugin.bountyConfig.gui.board
        val size = cfg.rows * 9
        val bounties = plugin.bountyManager.activeBounties(player)
        val daily = bounties.filter { it.first.rotation == BountyRotation.DAILY }
        val weekly = bounties.filter { it.first.rotation == BountyRotation.WEEKLY }
        val slotMap = linkedMapOf<Int, String>()

        val holder = BoardHolder(slotMap)
        val inv = Bukkit.createInventory(holder, size, TextUtil.guiComponent(cfg.title))
        holder.inv = inv

        fillBackground(inv, cfg.fillerMaterial)

        val claimableCount = bounties.count { it.second.completed && !it.second.claimed }
        val claimedCount = bounties.count { it.second.claimed }
        val dailyTimer = TextUtil.formatDuration(plugin.bountyManager.dailyRemainingMs(player))
        val weeklyTimer = TextUtil.formatDuration(plugin.bountyManager.weeklyRemainingMs(player))

        if (cfg.infoSlot in 0 until size) {
            inv.setItem(
                cfg.infoSlot,
                makeItem(
                    Material.BOOK,
                    "&6&lContract Summary",
                    listOf(
                        "&7Active Contracts: &f${bounties.size}",
                        "&7Ready to Claim: &a$claimableCount",
                        "&7Claimed This Cycle: &f$claimedCount",
                        "",
                        "&7Daily Reset: &e$dailyTimer",
                        "&7Weekly Reset: &d$weeklyTimer",
                    ),
                ),
            )
        }

        if (cfg.dailyHeaderSlot in 0 until size) {
            inv.setItem(
                cfg.dailyHeaderSlot,
                makeItem(
                    Material.SUNFLOWER,
                    "&e&lDaily Contracts",
                    listOf(
                        "&7Refreshes every &f${plugin.bountyConfig.dailyHours}h&7.",
                        "&7Next rotation: &e$dailyTimer",
                    ),
                ),
            )
        }

        if (cfg.weeklyHeaderSlot in 0 until size) {
            inv.setItem(
                cfg.weeklyHeaderSlot,
                makeItem(
                    Material.NETHER_STAR,
                    "&d&lWeekly Contracts",
                    listOf(
                        "&7Refreshes every &f${plugin.bountyConfig.weeklyDays}d&7.",
                        "&7Next rotation: &d$weeklyTimer",
                    ),
                ),
            )
        }

        daily.forEachIndexed { idx, (template, progress) ->
            val slot = cfg.dailySlots.getOrNull(idx) ?: return@forEachIndexed
            if (slot !in 0 until size) return@forEachIndexed
            slotMap[slot] = template.id
            inv.setItem(slot, buildContractItem(template, progress))
        }

        weekly.forEachIndexed { idx, (template, progress) ->
            val slot = cfg.weeklySlots.getOrNull(idx) ?: return@forEachIndexed
            if (slot !in 0 until size) return@forEachIndexed
            slotMap[slot] = template.id
            inv.setItem(slot, buildContractItem(template, progress))
        }

        if (cfg.claimAllSlot in 0 until size) {
            inv.setItem(
                cfg.claimAllSlot,
                makeItem(
                    if (claimableCount > 0) Material.EMERALD_BLOCK else Material.CHEST,
                    if (claimableCount > 0) "&a&lClaim All Rewards ($claimableCount)" else "&7Claim All Rewards",
                    if (claimableCount > 0) {
                        listOf("&7You have &a$claimableCount &7completed contract(s).", "", "&eClick to claim all")
                    } else {
                        listOf("&7Complete contracts to unlock rewards.")
                    },
                ),
            )
        }

        if (player.hasPermission("omnibounties.admin") && cfg.adminSlot in 0 until size) {
            inv.setItem(
                cfg.adminSlot,
                makeItem(
                    Material.COMPARATOR,
                    "&6Admin Control Panel",
                    listOf(
                        "&7Force-rotate pools, inject test progress,",
                        "&7test reward claims, and reload config.",
                        "",
                        "&eClick to open /bounty admin",
                    ),
                ),
            )
        }

        if (cfg.closeSlot in 0 until size) {
            inv.setItem(cfg.closeSlot, makeItem(Material.BARRIER, "&cClose", listOf("&7Close contract board.")))
        }

        player.openInventory(inv)
    }

    fun openAdmin(player: Player) {
        if (!player.hasPermission("omnibounties.admin")) {
            player.sendMessage(TextUtil.colorize("&cYou do not have permission to open the admin panel."))
            return
        }
        val cfg = plugin.bountyConfig.gui.admin
        val size = cfg.rows * 9
        val holder = AdminHolder()
        val inv = Bukkit.createInventory(holder, size, TextUtil.guiComponent(cfg.title))
        holder.inv = inv

        fillBackground(inv, cfg.fillerMaterial)

        if (cfg.rotateDailySlot in 0 until size) {
            inv.setItem(
                cfg.rotateDailySlot,
                makeItem(
                    Material.CLOCK,
                    "&eForce-Rotate Daily Pool",
                    listOf(
                        "&7Immediately draws fresh DAILY contracts.",
                        "&7Pool size: &f${plugin.bountyConfig.byRotation(BountyRotation.DAILY).size} templates",
                        "",
                        "&eLeft-Click: &fRotate for yourself",
                        "&6Shift-Click: &fRotate for ALL online players",
                    ),
                ),
            )
        }

        if (cfg.rotateWeeklySlot in 0 until size) {
            inv.setItem(
                cfg.rotateWeeklySlot,
                makeItem(
                    Material.RECOVERY_COMPASS,
                    "&dForce-Rotate Weekly Pool",
                    listOf(
                        "&7Immediately draws fresh WEEKLY contracts.",
                        "&7Pool size: &f${plugin.bountyConfig.byRotation(BountyRotation.WEEKLY).size} templates",
                        "",
                        "&eLeft-Click: &fRotate for yourself",
                        "&6Shift-Click: &fRotate for ALL online players",
                    ),
                ),
            )
        }

        if (cfg.sampleProgressSlot in 0 until size) {
            inv.setItem(
                cfg.sampleProgressSlot,
                makeItem(
                    Material.EXPERIENCE_BOTTLE,
                    "&bAdd Sample Progress (+5)",
                    listOf(
                        "&7Adds +5 progress to all your active",
                        "&7incomplete contracts for quick QA.",
                        "",
                        "&eClick to add +5 progress",
                    ),
                ),
            )
        }

        if (cfg.claimTestSlot in 0 until size) {
            inv.setItem(
                cfg.claimTestSlot,
                makeItem(
                    Material.GOLD_INGOT,
                    "&aComplete & Claim Test",
                    listOf(
                        "&7Verify completion notices and reward pipelines",
                        "&7(Vault economy, XP, and console commands).",
                        "",
                        "&eLeft-Click: &fComplete next active contract",
                        "&6Right-Click: &fClaim all completed contracts",
                    ),
                ),
            )
        }

        if (cfg.reloadSlot in 0 until size) {
            inv.setItem(
                cfg.reloadSlot,
                makeItem(
                    Material.EMERALD,
                    "&aReload Configuration",
                    listOf(
                        "&7Hot-reload config.yml and prune removed",
                        "&7templates from cached player sessions.",
                        "",
                        "&eClick to reload",
                    ),
                ),
            )
        }

        if (cfg.statusSlot in 0 until size) {
            val dailyCount = plugin.bountyConfig.byRotation(BountyRotation.DAILY).size
            val weeklyCount = plugin.bountyConfig.byRotation(BountyRotation.WEEKLY).size
            val vaultStatus = if (plugin.rewardService.hasEconomy()) "&aHooked" else "&7Not hooked / disabled"
            val mythicStatus = if (Bukkit.getPluginManager().isPluginEnabled("MythicMobs")) "&aHooked" else "&7Not installed"
            inv.setItem(
                cfg.statusSlot,
                makeItem(
                    Material.PAPER,
                    "&fOmniBounties Status",
                    listOf(
                        "&7Version: &fv${plugin.pluginMeta.version}",
                        "&7Daily Templates: &e$dailyCount &7(draw ${plugin.bountyConfig.dailyCount})",
                        "&7Weekly Templates: &d$weeklyCount &7(draw ${plugin.bountyConfig.weeklyCount})",
                        "&7Vault Economy: $vaultStatus",
                        "&7MythicMobs: $mythicStatus",
                        plugin.updateChecker.statusLine(),
                    ),
                ),
            )
        }

        if (cfg.backSlot in 0 until size) {
            inv.setItem(cfg.backSlot, makeItem(Material.ARROW, "&7Back to Contract Board", listOf("&7Return to /bounty.")))
        }

        player.openInventory(inv)
    }

    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val topHolder = event.view.topInventory.holder
        if (topHolder !is BoardHolder && topHolder !is AdminHolder) return
        event.isCancelled = true

        val player = event.whoClicked as? Player ?: return
        if (event.clickedInventory != event.view.topInventory) return
        val slot = event.rawSlot

        when (topHolder) {
            is BoardHolder -> handleBoardClick(player, topHolder, slot)
            is AdminHolder -> handleAdminClick(player, slot, event.isShiftClick, event.isRightClick)
        }
    }

    @EventHandler
    fun onDrag(event: InventoryDragEvent) {
        val topHolder = event.view.topInventory.holder
        if (topHolder is BoardHolder || topHolder is AdminHolder) {
            event.isCancelled = true
        }
    }

    private fun handleBoardClick(player: Player, holder: BoardHolder, slot: Int) {
        val cfg = plugin.bountyConfig.gui.board
        val templateId = holder.slotToTemplateId[slot]
        if (templateId != null) {
            if (plugin.bountyManager.claimSingle(player, templateId)) {
                player.playSound(player.location, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.25f)
                player.sendMessage(TextUtil.colorize("&aBounty reward claimed!"))
                open(player)
            } else {
                player.playSound(player.location, Sound.UI_BUTTON_CLICK, 0.5f, 0.9f)
            }
            return
        }

        when (slot) {
            cfg.claimAllSlot -> {
                val claimed = plugin.bountyManager.claimCompleted(player)
                if (claimed > 0) {
                    player.playSound(player.location, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f)
                    player.sendMessage(TextUtil.colorize("&aClaimed &e$claimed &abounty reward(s)."))
                    open(player)
                } else {
                    player.playSound(player.location, Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f)
                    player.sendMessage(TextUtil.colorize("&7No completed bounties ready to claim."))
                }
            }
            cfg.adminSlot -> if (player.hasPermission("omnibounties.admin")) {
                player.playSound(player.location, Sound.UI_BUTTON_CLICK, 0.7f, 1.1f)
                openAdmin(player)
            }
            cfg.closeSlot -> player.closeInventory()
        }
    }

    private fun handleAdminClick(player: Player, slot: Int, shift: Boolean, rightClick: Boolean) {
        if (!player.hasPermission("omnibounties.admin")) {
            player.closeInventory()
            return
        }
        val cfg = plugin.bountyConfig.gui.admin
        when (slot) {
            cfg.rotateDailySlot -> {
                player.playSound(player.location, Sound.UI_BUTTON_CLICK, 0.8f, 1.2f)
                if (shift) {
                    val count = plugin.bountyManager.forceRotateAll(BountyRotation.DAILY)
                    player.sendMessage(TextUtil.colorize("&aForce-rotated DAILY contracts for &e$count &aonline player(s)."))
                } else {
                    val assigned = plugin.bountyManager.forceRotate(player, BountyRotation.DAILY)
                    player.sendMessage(TextUtil.colorize("&aForce-rotated your DAILY pool (&e$assigned &acontracts)."))
                }
                openAdmin(player)
            }
            cfg.rotateWeeklySlot -> {
                player.playSound(player.location, Sound.UI_BUTTON_CLICK, 0.8f, 1.2f)
                if (shift) {
                    val count = plugin.bountyManager.forceRotateAll(BountyRotation.WEEKLY)
                    player.sendMessage(TextUtil.colorize("&aForce-rotated WEEKLY contracts for &e$count &aonline player(s)."))
                } else {
                    val assigned = plugin.bountyManager.forceRotate(player, BountyRotation.WEEKLY)
                    player.sendMessage(TextUtil.colorize("&aForce-rotated your WEEKLY pool (&e$assigned &acontracts)."))
                }
                openAdmin(player)
            }
            cfg.sampleProgressSlot -> {
                val updated = plugin.bountyManager.addSampleProgress(player, 5)
                player.playSound(player.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.25f)
                player.sendMessage(TextUtil.colorize("&bAdded +5 sample progress to &f$updated &bactive contract(s)."))
                openAdmin(player)
            }
            cfg.claimTestSlot -> {
                if (rightClick) {
                    val claimed = plugin.bountyManager.claimCompleted(player)
                    player.playSound(player.location, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f)
                    player.sendMessage(TextUtil.colorize("&aClaim-test granted &e$claimed &acompleted contract(s)."))
                } else {
                    val completed = plugin.bountyManager.completeNextForTest(player)
                    if (completed != null) {
                        player.playSound(player.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f)
                        player.sendMessage(TextUtil.colorize("&aMarked &f${completed.displayName} &acomplete. Right-click to test claim!"))
                    } else {
                        player.sendMessage(TextUtil.colorize("&7All your active contracts are already completed."))
                    }
                }
                openAdmin(player)
            }
            cfg.reloadSlot -> {
                plugin.reload()
                player.playSound(player.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f)
                player.sendMessage(TextUtil.colorize("&aOmniBounties configuration reloaded."))
                openAdmin(player)
            }
            cfg.backSlot -> {
                player.playSound(player.location, Sound.UI_BUTTON_CLICK, 0.7f, 1.0f)
                open(player)
            }
        }
    }

    private fun buildContractItem(template: BountyTemplate, progress: PlayerBountyProgress): ItemStack {
        val cfg = plugin.bountyConfig.gui.board
        val material = when {
            progress.claimed -> cfg.claimedMaterial
            progress.completed -> cfg.completedMaterial
            else -> cfg.objectiveIcons[template.objective] ?: Material.PAPER
        }
        val bar = TextUtil.progressBar(progress.progress, template.amount, cfg.progressBarWidth)
        val badge = if (template.rotation == BountyRotation.DAILY) "&e[DAILY]" else "&d[WEEKLY]"

        val lore = mutableListOf<String>()
        lore.add("$badge &7${template.objective.name} &8(${template.target})")
        template.lore.forEach { lore.add("&7$it") }
        lore.add("")
        lore.add("&7Progress: &f${progress.progress}&7/&f${template.amount}")
        lore.add(bar)
        lore.add("")
        lore.add("&7Rewards:")
        if (template.rewardMoney > 0.0 && plugin.bountyConfig.economyEnabled) {
            lore.add("  &6- $${"%.0f".format(template.rewardMoney)}")
        }
        if (template.rewardXp > 0) {
            lore.add("  &b- ${template.rewardXp} XP")
        }
        if (template.rewardCommands.isNotEmpty()) {
            lore.add("  &e- Bonus Server Reward")
        }
        lore.add("")
        lore.add(
            when {
                progress.claimed -> "&8Claimed"
                progress.completed -> "&aComplete! &eClick to claim reward."
                else -> "&7In progress"
            },
        )
        return makeItem(material, template.displayName, lore)
    }

    private fun fillBackground(inv: Inventory, material: Material) {
        val pane = makeItem(material, " ", emptyList())
        for (i in 0 until inv.size) {
            inv.setItem(i, pane)
        }
    }

    private fun makeItem(material: Material, name: String, lore: List<String>): ItemStack {
        val item = ItemStack(material)
        val meta = item.itemMeta
        meta.displayName(TextUtil.guiComponent(name))
        if (lore.isNotEmpty()) {
            meta.lore(lore.map { TextUtil.guiComponent(it) })
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
        item.itemMeta = meta
        return item
    }
}
