package com.salyvn.omnibounties.config

import com.salyvn.omnibounties.bounty.BountyObjective
import com.salyvn.omnibounties.bounty.BountyRotation
import com.salyvn.omnibounties.bounty.BountyTemplate
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.plugin.java.JavaPlugin
import java.util.logging.Logger

data class UpdateCheckerConfig(
    val enabled: Boolean = true,
    val modrinthSlug: String = "omnibounties",
    val spigotResourceId: String = "",
)

data class BoardGuiConfig(
    val title: String = "&8OmniBounties - Contract Board",
    val rows: Int = 5,
    val fillerMaterial: Material = Material.GRAY_STAINED_GLASS_PANE,
    val infoSlot: Int = 4,
    val dailyHeaderSlot: Int = 10,
    val dailySlots: List<Int> = listOf(11, 12, 13, 14, 15, 16),
    val weeklyHeaderSlot: Int = 28,
    val weeklySlots: List<Int> = listOf(29, 30, 31, 32, 33, 34),
    val claimAllSlot: Int = 40,
    val adminSlot: Int = 44,
    val closeSlot: Int = 36,
    val completedMaterial: Material = Material.LIME_DYE,
    val claimedMaterial: Material = Material.GRAY_DYE,
    val progressBarWidth: Int = 10,
    val objectiveIcons: Map<BountyObjective, Material> = defaultObjectiveIcons(),
) {
    companion object {
        fun defaultObjectiveIcons(): Map<BountyObjective, Material> = mapOf(
            BountyObjective.KILL_MOB to Material.IRON_SWORD,
            BountyObjective.KILL_MYTHIC to Material.NETHERITE_SWORD,
            BountyObjective.KILL_PLAYER to Material.DIAMOND_SWORD,
            BountyObjective.BREAK_BLOCK to Material.IRON_PICKAXE,
            BountyObjective.FISH to Material.FISHING_ROD,
            BountyObjective.CRAFT to Material.CRAFTING_TABLE,
        )
    }
}

data class AdminGuiConfig(
    val title: String = "&8OmniBounties - Admin Panel",
    val rows: Int = 4,
    val fillerMaterial: Material = Material.BLACK_STAINED_GLASS_PANE,
    val rotateDailySlot: Int = 11,
    val rotateWeeklySlot: Int = 12,
    val sampleProgressSlot: Int = 13,
    val claimTestSlot: Int = 14,
    val reloadSlot: Int = 15,
    val statusSlot: Int = 22,
    val backSlot: Int = 31,
)

data class BountyGuiConfig(
    val board: BoardGuiConfig = BoardGuiConfig(),
    val admin: AdminGuiConfig = AdminGuiConfig(),
)

data class ParsedBountySettings(
    val dailyCount: Int,
    val weeklyCount: Int,
    val dailyHours: Int,
    val weeklyDays: Int,
    val economyEnabled: Boolean,
    val updateChecker: UpdateCheckerConfig,
    val gui: BountyGuiConfig,
    val templates: List<BountyTemplate>,
)

/**
 * Loads bounty templates, rotation rules, GUI layouts, and update-checker settings from config.yml.
 * Hot-reloadable via [load].
 */
class BountyConfig(private val plugin: JavaPlugin) {

    val templates = mutableListOf<BountyTemplate>()

    var dailyCount: Int = 3
        private set
    var weeklyCount: Int = 2
        private set
    var dailyHours: Int = 24
        private set
    var weeklyDays: Int = 7
        private set
    var economyEnabled: Boolean = true
        private set
    var updateChecker: UpdateCheckerConfig = UpdateCheckerConfig()
        private set
    var gui: BountyGuiConfig = BountyGuiConfig()
        private set

    fun load() {
        plugin.reloadConfig()
        val parsed = parse(plugin.config, plugin.logger)
        dailyCount = parsed.dailyCount
        weeklyCount = parsed.weeklyCount
        dailyHours = parsed.dailyHours
        weeklyDays = parsed.weeklyDays
        economyEnabled = parsed.economyEnabled
        updateChecker = parsed.updateChecker
        gui = parsed.gui
        templates.clear()
        templates.addAll(parsed.templates)
        plugin.logger.info("Loaded ${templates.size} bounty templates.")
    }

    fun byRotation(rotation: BountyRotation): List<BountyTemplate> =
        templates.filter { it.rotation == rotation }

    companion object {
        fun parse(cfg: ConfigurationSection, logger: Logger): ParsedBountySettings {
            val dailyCount = cfg.getInt("rotation.daily-count", 3).coerceIn(0, 20)
            val weeklyCount = cfg.getInt("rotation.weekly-count", 2).coerceIn(0, 20)
            val dailyHours = cfg.getInt("rotation.daily-hours", 24).coerceIn(1, 168)
            val weeklyDays = cfg.getInt("rotation.weekly-days", 7).coerceIn(1, 30)
            val economyEnabled = cfg.getBoolean("economy.enabled", true)

            val uc = cfg.getConfigurationSection("update-checker")
            val updateChecker = UpdateCheckerConfig(
                enabled = uc?.getBoolean("enabled", true) ?: true,
                modrinthSlug = uc?.getString("modrinth-slug") ?: "omnibounties",
                spigotResourceId = uc?.getString("spigot-resource-id") ?: "",
            )

            val bSec = cfg.getConfigurationSection("gui.board")
            val iconMap = BoardGuiConfig.defaultObjectiveIcons().toMutableMap()
            bSec?.getConfigurationSection("objective-icons")?.getKeys(false)?.forEach { key ->
                val obj = runCatching { BountyObjective.valueOf(key.uppercase()) }.getOrNull() ?: return@forEach
                val mat = bSec.getString("objective-icons.$key")?.let { Material.matchMaterial(it.uppercase()) }
                if (mat != null) iconMap[obj] = mat
            }
            val board = BoardGuiConfig(
                title = bSec?.getString("title") ?: "&8OmniBounties - Contract Board",
                rows = (bSec?.getInt("rows", 5) ?: 5).coerceIn(3, 6),
                fillerMaterial = parseMaterial(bSec?.getString("filler-material"), Material.GRAY_STAINED_GLASS_PANE),
                infoSlot = bSec?.getInt("info-slot", 4) ?: 4,
                dailyHeaderSlot = bSec?.getInt("daily-header-slot", 10) ?: 10,
                dailySlots = bSec?.getIntegerList("daily-slots")?.takeIf { it.isNotEmpty() }
                    ?: listOf(11, 12, 13, 14, 15, 16),
                weeklyHeaderSlot = bSec?.getInt("weekly-header-slot", 28) ?: 28,
                weeklySlots = bSec?.getIntegerList("weekly-slots")?.takeIf { it.isNotEmpty() }
                    ?: listOf(29, 30, 31, 32, 33, 34),
                claimAllSlot = bSec?.getInt("claim-all-slot", 40) ?: 40,
                adminSlot = bSec?.getInt("admin-slot", 44) ?: 44,
                closeSlot = bSec?.getInt("close-slot", 36) ?: 36,
                completedMaterial = parseMaterial(bSec?.getString("completed-material"), Material.LIME_DYE),
                claimedMaterial = parseMaterial(bSec?.getString("claimed-material"), Material.GRAY_DYE),
                progressBarWidth = (bSec?.getInt("progress-bar-width", 10) ?: 10).coerceIn(4, 24),
                objectiveIcons = iconMap,
            )

            val aSec = cfg.getConfigurationSection("gui.admin")
            val admin = AdminGuiConfig(
                title = aSec?.getString("title") ?: "&8OmniBounties - Admin Panel",
                rows = (aSec?.getInt("rows", 4) ?: 4).coerceIn(3, 6),
                fillerMaterial = parseMaterial(aSec?.getString("filler-material"), Material.BLACK_STAINED_GLASS_PANE),
                rotateDailySlot = aSec?.getInt("rotate-daily-slot", 11) ?: 11,
                rotateWeeklySlot = aSec?.getInt("rotate-weekly-slot", 12) ?: 12,
                sampleProgressSlot = aSec?.getInt("sample-progress-slot", 13) ?: 13,
                claimTestSlot = aSec?.getInt("claim-test-slot", 14) ?: 14,
                reloadSlot = aSec?.getInt("reload-slot", 15) ?: 15,
                statusSlot = aSec?.getInt("status-slot", 22) ?: 22,
                backSlot = aSec?.getInt("back-slot", 31) ?: 31,
            )

            val templates = mutableListOf<BountyTemplate>()
            val section = cfg.getConfigurationSection("bounties")
            if (section != null) {
                for (id in section.getKeys(false)) {
                    val base = "bounties.$id"
                    val objectiveName = cfg.getString("$base.objective", "KILL_MOB")!!.uppercase()
                    val objective = runCatching { BountyObjective.valueOf(objectiveName) }.getOrNull()
                    if (objective == null) {
                        logger.warning("Bounty '$id' has invalid objective '$objectiveName', skipping.")
                        continue
                    }
                    val rotationName = cfg.getString("$base.rotation", "DAILY")!!.uppercase()
                    val rotation = runCatching { BountyRotation.valueOf(rotationName) }.getOrDefault(BountyRotation.DAILY)

                    templates.add(
                        BountyTemplate(
                            id = id,
                            displayName = cfg.getString("$base.name", id)!!,
                            objective = objective,
                            target = cfg.getString("$base.target", "*")!!,
                            amount = cfg.getInt("$base.amount", 1).coerceAtLeast(1),
                            rotation = rotation,
                            weight = cfg.getInt("$base.weight", 1).coerceAtLeast(1),
                            lore = cfg.getStringList("$base.lore"),
                            rewardCommands = cfg.getStringList("$base.rewards.commands"),
                            rewardMoney = cfg.getDouble("$base.rewards.money", 0.0),
                            rewardXp = cfg.getInt("$base.rewards.xp", 0),
                        ),
                    )
                }
            }

            return ParsedBountySettings(
                dailyCount = dailyCount,
                weeklyCount = weeklyCount,
                dailyHours = dailyHours,
                weeklyDays = weeklyDays,
                economyEnabled = economyEnabled,
                updateChecker = updateChecker,
                gui = BountyGuiConfig(board = board, admin = admin),
                templates = templates,
            )
        }

        private fun parseMaterial(name: String?, fallback: Material): Material =
            name?.let { Material.matchMaterial(it.uppercase()) } ?: fallback
    }
}
