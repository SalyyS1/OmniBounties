# OmniBounties - Architecture, Provenance, and Verification

## Development Provenance

Originated on July 25-26, 2026 for our OmniSMP RPG server network (`OmniBounties` daily/weekly contract board) and now maintained open source under MIT.

## Module Architecture

Contract sampling and rotation engine (`bounty`), YAML schema loader (`config`), progress event tracking (`listener`), Vault/MMOItems reward execution (`reward`), and interactive board + admin GUI (`gui`).

## Concurrency, Folia Safety, and Persistence

Folia-supported (`folia-supported: true`), per-UUID locked atomic YAML writes preventing torn player-data saves under concurrent rotations.

## Project Icon Asset

The project icon (`assets/icon_3d.png`) is a deterministic 3D orthographic isometric render created in Blender 5.0.1 (`BLENDER_EEVEE`, `Closest` nearest-neighbor pixel filtering) using standard Minecraft 1.21.4 block and extruded 3D item geometry. Zero generative AI image models were used.

## Automated Testing and Live Verification

Verified with JUnit 5 tests (`BountyCoreTest`, `BountyDomainEdgeTest`), `./gradlew test shadowJar`, strict `omni-factory devtest audit-jar --strict`, and full 05:38 live Paper 1.21.4 walkthrough.

- Public Source Repository: https://github.com/SalyyS1/OmniBounties
- 3D Blender Icon Asset: https://github.com/SalyyS1/OmniBounties/blob/main/assets/icon_3d.png
- Live Paper 1.21.4 Gameplay Walkthrough: https://omnisamp.github.io/omni-media/videos/omnibounties_showcase.mp4?v=4
