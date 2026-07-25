package com.salyvn.omnibounties

import com.salyvn.omnibounties.bounty.BountyObjective
import com.salyvn.omnibounties.bounty.BountyRotation
import com.salyvn.omnibounties.bounty.BountySampler
import com.salyvn.omnibounties.bounty.BountyTemplate
import com.salyvn.omnibounties.config.BountyConfig
import com.salyvn.omnibounties.util.TextUtil
import com.salyvn.omnibounties.util.UpdateChecker
import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.logging.Logger

class BountyCoreTest {

    @Test
    fun `shipped default config parses daily and weekly pools across all core objectives`() {
        val stream = javaClass.classLoader.getResourceAsStream("config.yml")
        assertNotNull(stream, "Default config.yml must exist on test classpath")
        val yml = YamlConfiguration()
        yml.loadFromString(stream!!.bufferedReader().readText())

        val parsed = BountyConfig.parse(yml, Logger.getAnonymousLogger())
        assertEquals(3, parsed.dailyCount)
        assertEquals(2, parsed.weeklyCount)
        assertTrue(parsed.templates.size >= 10)

        val daily = parsed.templates.filter { it.rotation == BountyRotation.DAILY }
        val weekly = parsed.templates.filter { it.rotation == BountyRotation.WEEKLY }
        assertTrue(daily.size >= 5, "Expected rich daily contract pool")
        assertTrue(weekly.size >= 5, "Expected rich weekly contract pool")

        val objectives = parsed.templates.map { it.objective }.toSet()
        assertTrue(BountyObjective.KILL_MOB in objectives)
        assertTrue(BountyObjective.KILL_MYTHIC in objectives)
        assertTrue(BountyObjective.BREAK_BLOCK in objectives)
        assertTrue(BountyObjective.CRAFT in objectives)
        assertTrue(BountyObjective.FISH in objectives)
        assertEquals(5, parsed.gui.board.rows)
        assertEquals(4, parsed.gui.admin.rows)
    }

    @Test
    fun `template target matching handles exact, case-insensitive, and wildcard keys`() {
        val exact = BountyTemplate(
            id = "t1", displayName = "Zombie", objective = BountyObjective.KILL_MOB,
            target = "ZOMBIE", amount = 10, rotation = BountyRotation.DAILY, weight = 10,
            lore = emptyList(), rewardCommands = emptyList(), rewardMoney = 100.0, rewardXp = 10,
        )
        val wild = exact.copy(id = "t2", target = "*")

        assertTrue(exact.matches("ZOMBIE"))
        assertTrue(exact.matches("zombie"))
        assertFalse(exact.matches("SKELETON"))
        assertTrue(wild.matches("ANYTHING"))
    }

    @Test
    fun `weighted sampler draws distinct entries up to pool size`() {
        val pool = (1..6).map { i ->
            BountyTemplate(
                id = "b$i", displayName = "Bounty $i", objective = BountyObjective.KILL_MOB,
                target = "ZOMBIE", amount = 5, rotation = BountyRotation.DAILY, weight = i * 2,
                lore = emptyList(), rewardCommands = emptyList(), rewardMoney = 0.0, rewardXp = 0,
            )
        }
        val sampled = BountySampler.weightedSample(pool, 3)
        assertEquals(3, sampled.size)
        assertEquals(3, sampled.map { it.id }.toSet().size)

        val capped = BountySampler.weightedSample(pool, 10)
        assertEquals(6, capped.size)
    }

    @Test
    fun `ascii progress bar and duration formatter produce clean output`() {
        val bar50 = TextUtil.progressBar(5, 10, 10)
        assertTrue(bar50.contains("#####"))
        assertTrue(bar50.contains("-----"))
        assertTrue(bar50.contains("50%"))

        assertEquals("Ready to rotate", TextUtil.formatDuration(0L))
        assertEquals("2h 30m", TextUtil.formatDuration((2 * 60 + 30) * 60_000L))
        assertEquals("1d 3h 5m", TextUtil.formatDuration(((24 + 3) * 60 + 5) * 60_000L))
    }

    @Test
    fun `semver comparison detects updates accurately`() {
        assertTrue(UpdateChecker.isNewer("1.1.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("0.9.9", "1.0.0"))
    }
}
