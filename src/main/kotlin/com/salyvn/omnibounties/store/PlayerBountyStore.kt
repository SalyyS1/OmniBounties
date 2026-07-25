package com.salyvn.omnibounties.store

import com.salyvn.omnibounties.bounty.PlayerBountyProgress
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Per-player rotation assignment and progress for one player. */
data class PlayerBountyData(
    @Volatile var dailyExpiry: Long,
    @Volatile var weeklyExpiry: Long,
    val active: MutableList<PlayerBountyProgress>,
)

/**
 * Per-player bounty state persisted to flat YAML files under
 * plugins/OmniBounties/playerdata/<uuid>.yml.
 * Preloaded asynchronously on join and saved asynchronously on quit/autosave.
 */
class PlayerBountyStore(private val plugin: JavaPlugin) {

    private val cache = ConcurrentHashMap<UUID, PlayerBountyData>()
    private val dirty = ConcurrentHashMap.newKeySet<UUID>()
    private val dir = File(plugin.dataFolder, "playerdata").apply { mkdirs() }
    private val saveLock = Any()

    fun get(uuid: UUID): PlayerBountyData = cache.computeIfAbsent(uuid) { load(it) }

    fun preload(uuid: UUID) {
        cache.computeIfAbsent(uuid) { load(it) }
    }

    fun markDirty(uuid: UUID) {
        dirty.add(uuid)
    }

    private fun fileFor(uuid: UUID) = File(dir, "$uuid.yml")

    private fun load(uuid: UUID): PlayerBountyData {
        val file = fileFor(uuid)
        if (!file.exists()) return PlayerBountyData(0L, 0L, CopyOnWriteArrayList())
        val yml = YamlConfiguration.loadConfiguration(file)
        val active = CopyOnWriteArrayList<PlayerBountyProgress>()
        val section = yml.getConfigurationSection("active")
        if (section != null) {
            for (key in section.getKeys(false)) {
                active.add(
                    PlayerBountyProgress(
                        templateId = yml.getString("active.$key.template", key)!!,
                        progress = yml.getInt("active.$key.progress", 0),
                        completed = yml.getBoolean("active.$key.completed", false),
                        claimed = yml.getBoolean("active.$key.claimed", false),
                    ),
                )
            }
        }
        return PlayerBountyData(
            dailyExpiry = yml.getLong("daily-expiry", 0L),
            weeklyExpiry = yml.getLong("weekly-expiry", 0L),
            active = active,
        )
    }

    private fun atomicSave(yml: YamlConfiguration, file: File) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        yml.save(tmp)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun save(uuid: UUID) {
        val state = cache[uuid] ?: return
        val yml = YamlConfiguration()
        yml.set("daily-expiry", state.dailyExpiry)
        yml.set("weekly-expiry", state.weeklyExpiry)
        val snapshot = state.active.toList()
        for (p in snapshot) {
            val base = "active.${p.templateId}"
            yml.set("$base.template", p.templateId)
            yml.set("$base.progress", p.progress)
            yml.set("$base.completed", p.completed)
            yml.set("$base.claimed", p.claimed)
        }
        synchronized(saveLock) { runCatching { atomicSave(yml, fileFor(uuid)) } }
            .onFailure { plugin.logger.warning("Failed to save bounty data for $uuid: ${it.message}") }
    }

    fun saveAll() {
        val toSave = if (dirty.isEmpty()) cache.keys.toList() else dirty.toList()
        for (uuid in toSave) save(uuid)
        dirty.clear()
    }

    fun unload(uuid: UUID) {
        save(uuid)
        dirty.remove(uuid)
        cache.remove(uuid)
    }

    /** Drop progress entries whose template no longer exists after a reload. */
    fun pruneMissing(validIds: Set<String>) {
        for (data in cache.values) {
            data.active.removeAll { it.templateId !in validIds }
        }
    }
}
