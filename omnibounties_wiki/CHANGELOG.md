# Changelog

All notable changes to OmniBounties are documented here.
Format follows [Keep a Changelog](https://keepachangelog.com/); versioning follows SemVer.

## [1.0.0] - 2026-12-08
### Added
- Weighted daily and weekly bounty rotation with configurable durations and 13 default English contracts (`KILL_MOB`, `KILL_MYTHIC`, `BREAK_BLOCK`, `CRAFT`, `FISH`).
- Config-driven Daily & Weekly Contract Board Chest GUI (`/bounty`) with countdown timers, ASCII progress bars, objective icons, and single-click or claim-all rewards.
- In-game Admin Control Panel GUI (`/bounty admin`) to force-rotate daily/weekly pools, add sample progress, test claims, and hot-reload configs.
- Async Modrinth and SpigotMC update checker surfaced in `/bounty version`.
- Native Paper/Purpur/Folia 1.21.0 - 26.1+ compatibility compiled against `paper-api:1.21.4-R0.1-SNAPSHOT` with relocated Kotlin stdlib.
- Thread-safe async YAML persistence with atomic rename saves on quit, periodic autosave, and shutdown.
