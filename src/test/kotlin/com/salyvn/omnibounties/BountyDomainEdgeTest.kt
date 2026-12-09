package com.salyvn.omnibounties

import com.salyvn.omnibounties.bounty.BountyRotation
import com.salyvn.omnibounties.bounty.BountySampler
import com.salyvn.omnibounties.config.BountyConfig
import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.logging.Logger

class BountyDomainEdgeTest {

    @Test
    fun samplerNeverReturnsDuplicatesAndRespectsRequestedCount() {
        val stream = javaClass.classLoader.getResourceAsStream("config.yml")!!
        val yml = YamlConfiguration()
        yml.loadFromString(stream.bufferedReader().readText())
        val parsed = BountyConfig.parse(yml, Logger.getAnonymousLogger())

        val dailyPool = parsed.templates.filter { it.rotation == BountyRotation.DAILY }
        val picked = BountySampler.weightedSample(dailyPool, parsed.dailyCount)
        assertEquals(parsed.dailyCount, picked.size)
        assertEquals(picked.map { it.id }.toSet().size, picked.size)
    }

    @Test
    fun samplerHandlesEmptyAndOversizedRequestsGracefully() {
        val stream = javaClass.classLoader.getResourceAsStream("config.yml")!!
        val yml = YamlConfiguration()
        yml.loadFromString(stream.bufferedReader().readText())
        val parsed = BountyConfig.parse(yml, Logger.getAnonymousLogger())

        assertTrue(BountySampler.weightedSample(emptyList(), 3).isEmpty())
        val weeklyPool = parsed.templates.filter { it.rotation == BountyRotation.WEEKLY }
        val allPicked = BountySampler.weightedSample(weeklyPool, weeklyPool.size + 10)
        assertEquals(weeklyPool.size, allPicked.size)
    }
}
