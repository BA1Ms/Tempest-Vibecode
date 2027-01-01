# Tempest Slime: unofficial fan mod for Minecraft Java 26.3 (Fabric)

## Build
- GitHub: extract the corrected V9 archive. Upload the project files directly to the repository root, including the hidden `.github` folder. The repository should contain `build.gradle`, `gradlew`, `src/`, `scripts/`, and `.github/workflows/build.yml` at the root.
- If updating an existing repository, replace its old `.github/workflows/build.yml` with the provided file. Inspect any additional workflows for the old "The new mod files have not been uploaded" validation. Remove or disable that outdated check if it is still running. The new workflow checks V9 icons and assets instead of searching for a change in SlimeCoreItem.java.
- Commit all files to the branch you intend to build. Open Actions, select "build", choose that branch under "Run workflow", and download the mod JAR from the successful run's "mod" artifact.
- Or install JDK 25 and run `./gradlew build` (Windows: `gradlew.bat build`). The jar is in `build/libs/`.

## V9 build checks

The workflow checks all 25 icon definitions, all 18 spell model/texture chains, then builds using JDK 25 and verifies the resources and key classes in the resulting JAR. For a local package check, run `python3 scripts/verify_v9.py` from the project root. The original Slime Core item behavior is unchanged. The mod metadata version is 1.0.1 to make the corrected package identifiable.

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

## Visual update
Press K, then click a branch or scroll to switch tabs. Read downward for prerequisites and rightward for successive upgrades. Hover over an icon to see its cost and requirements. Click a gold icon to learn it. Filled icons are learned. Press Esc or click X to close.

The skill tree and HUD use custom pixel symbols. The active powers use custom item display models with some vanilla particles and the original real lightning strike. The separate slime transformation is unchanged. Install the same build on the server and clients.

All generated art is included. To edit the artwork, change the paths in `art/design.cjs` and run `node art/design.cjs` from the project root with the sharp package installed. This regenerates Sigils.java, the spell textures and both sets of model definitions. Node is optional for a normal Gradle build.

For an in-game check, use a creative test world, drink a core and use the points command above. Verify each branch, the V selection and the R cast. Check flight in third person, cast at both blocks and mobs and confirm displays disappear after casting. Test Black Lightning away from flammable builds.
