# Tempest Slime: unofficial fan mod for Minecraft Java 26.3 (Fabric)

## Build
- Easiest: upload this folder to a new GitHub repository (include the hidden `.github` folder).
  Open the Actions tab, run "build", and download the jar from the run's "mod" artifact.
- Or install JDK 25 and run `./gradlew build` (Windows: `gradlew.bat build`). The jar is in `build/libs/`.

## Install
Install Fabric Loader for 26.3, then put the built jar and Fabric API in your `mods` folder.

## Play
Find the Slime Core in the creative tab "That Time I Got Reincarnated as a Slime Items",
or craft it: a diamond with a slime ball above, below, left and right.
Drink it to become Rimuru. R uses a skill, V changes skill, K opens the skill tree (rebind in Controls).
Skills cost magicules, which refill over time. Devour mobs to earn skill points.
Cheat: `/rimuru points 500` adds skill points.
Commands: `/rimuru slime`, `wings`, `stomach`, `release`.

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
