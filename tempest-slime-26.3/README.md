# Tempest Slime: unofficial fan mod for Minecraft Java 26.3 (Fabric)

**Build status: not yet compiled or tested in game.**

## Build
- Easiest: upload this folder to a new GitHub repository (include the hidden `.github` folder).
  Open the Actions tab, run "build", and download the jar from the run's "mod" artifact.
- Or install JDK 25 and run `./gradlew build` (Windows: `gradlew.bat build`). The jar is in `build/libs/`.

## Install
Install Fabric Loader for 26.3, then put the built jar and Fabric API in your `mods` folder.

## Play
`/rimuru awaken`, then hold a slime ball. Sneak + right-click changes skill, right-click uses it.
Other commands: `/rimuru slime`, `wings`, `stomach`, `release`.

| Skill | Effect |
|---|---|
| Predator | Devour a small or weakened mob; some grant traits |
| Great Sage | Show a target's stats and highlight enemies |
| Water Blade | Ranged slash |
| Black Flame | Burning area attack |
| Black Lightning | Lightning strike (real lightning: can start fires) |
| Sticky Steel Thread | Slow and pull a target |
| Shadow Motion | Teleport to where you look |
| Beelzebuth | Devour nearby weak enemies and items |
| Megiddo | Strike every visible enemy |

Passives: regeneration, resistance, no fall damage, no hunger, water breathing,
fire immunity, night vision, poison and wither removal.

The Stomach shares your Ender Chest inventory. Devoured mobs drop no loot.
Any player can use `/rimuru`, so only install on servers where that is acceptable.
