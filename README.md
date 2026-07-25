# OmniBounties

Rotating daily and weekly hunt, gather, fish, and craft contracts for Paper, Purpur, and Folia 1.21.0 - 26.1+ RPG servers.

## Features

- **Weighted daily and weekly pools:** Per-player randomized contract draws refreshed on configurable daily and weekly timers.
- **Six objective types:** `KILL_MOB`, `KILL_MYTHIC` (MythicMobs soft hook), `KILL_PLAYER`, `BREAK_BLOCK`, `FISH`, and `CRAFT`.
- **Config-driven Contract Board GUI (`/bounty`):** Separate daily and weekly rows, live countdown timers, ASCII progress bars, objective icons, and single-click or claim-all reward collection.
- **In-game Admin Control Panel (`/bounty admin`):** Force-rotate daily or weekly pools (self or all online players), inject sample progress, complete and test reward claims, view live hook status, and hot-reload configuration.
- **Reward pipeline:** Console commands (`%player%`) dispatched on the global region thread, optional Vault economy deposits, and vanilla XP.
- **Async YAML persistence:** Preloads player data asynchronously on join, saves atomically via temp-file rename on quit and periodic async autosave.
- **Native Folia safety:** Built directly on Paper 1.21+ threaded-region schedulers (`asyncScheduler`, `globalRegionScheduler`, `entity.scheduler`) with `folia-supported: true`.
- **Async update checker:** Checks Modrinth (with optional SpigotMC fallback) off the main thread and reports status in `/bounty version`.

## Commands & Permissions

| Command | Description | Permission |
|---|---|---|
| `/bounty` | Open the Daily & Weekly Contract Board GUI | `omnibounties.use` (default: true) |
| `/bounty claim` | Claim all completed contracts | `omnibounties.use` (default: true) |
| `/bounty version` | Display version, server/Folia status, hooks, and update check | `omnibounties.use` (default: true) |
| `/bounty admin` | Open the Admin Control Panel GUI | `omnibounties.admin` (default: op) |
| `/bounty reload` | Reload `config.yml` and prune removed templates | `omnibounties.admin` (default: op) |

## Requirements

- **Server:** Paper, Purpur, or Folia 1.21.0 - 26.1+ (compiled against Paper API `1.21.4-R0.1-SNAPSHOT`, `api-version: "1.21"`)
- **Java:** JDK 21+
- **Optional:** MythicMobs (for `KILL_MYTHIC`), Vault + economy plugin (for currency rewards)

## Build from Source

```bash
./gradlew clean test assemble --no-daemon -Dorg.gradle.jvmargs="-Xmx896m -XX:MaxMetaspaceSize=320m"
```

The shaded JAR (with Kotlin stdlib relocated to `com.salyvn.omnibounties.libs.kotlin`) is written to `build/libs/OmniBounties-1.0.0.jar`.

## License

MIT License. See [`LICENSE`](LICENSE).
