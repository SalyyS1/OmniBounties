package com.salyvn.omnibounties

import com.salyvn.omnibounties.bounty.BountyManager
import com.salyvn.omnibounties.command.BountyCommand
import com.salyvn.omnibounties.config.BountyConfig
import com.salyvn.omnibounties.gui.BountyGui
import com.salyvn.omnibounties.listener.BountyProgressListener
import com.salyvn.omnibounties.reward.RewardService
import com.salyvn.omnibounties.store.PlayerBountyStore
import com.salyvn.omnibounties.util.TextUtil
import com.salyvn.omnibounties.util.UpdateChecker
import org.bukkit.plugin.java.JavaPlugin

class OmniBountiesPlugin : JavaPlugin() {

    lateinit var bountyConfig: BountyConfig
        private set
    lateinit var store: PlayerBountyStore
        private set
    lateinit var rewardService: RewardService
        private set
    lateinit var bountyManager: BountyManager
        private set
    lateinit var bountyGui: BountyGui
        private set
    lateinit var updateChecker: UpdateChecker
        private set

    override fun onEnable() {
        instance = this

        saveDefaultConfig()
        bountyConfig = BountyConfig(this)
        bountyConfig.load()

        store = PlayerBountyStore(this)
        rewardService = RewardService(this)
        bountyManager = BountyManager(this, bountyConfig, store, rewardService)
        bountyGui = BountyGui(this)
        updateChecker = UpdateChecker(pluginMeta.version, logger)

        bountyManager.start()
        updateChecker.checkAsync(bountyConfig.updateChecker)

        server.pluginManager.registerEvents(BountyProgressListener(bountyManager), this)
        server.pluginManager.registerEvents(bountyGui, this)
        BountyCommand(this).register()

        logger.info("OmniBounties ${pluginMeta.version} enabled. Loaded ${bountyConfig.templates.size} bounty templates.")
    }

    override fun onDisable() {
        if (::bountyManager.isInitialized) bountyManager.shutdown()
        if (::store.isInitialized) store.saveAll()
        logger.info("OmniBounties disabled.")
    }

    fun reload() {
        bountyConfig.load()
        bountyManager.reload()
        logger.info(TextUtil.strip("OmniBounties reloaded."))
    }

    companion object {
        @JvmStatic
        lateinit var instance: OmniBountiesPlugin
            private set
    }
}
