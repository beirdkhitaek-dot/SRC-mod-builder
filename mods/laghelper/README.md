# Lag Helper (Fabric, Minecraft 1.21.11, server-side)

Warns players, then clears dropped items and XP orbs every N seconds (default 300s,
warnings at 30/10/5s). Config: `config/laghelper.properties`.
It never removes TNT, falling blocks, mobs or projectiles, so TNT cannons stay vanilla.

## Notes for whoever builds this (another Claude / CI)
- Target: Minecraft 1.21.11, Java 21, Mojang mappings (`loom.officialMojangMappings()`).
- I could not compile this. Before building, set the correct versions in `gradle.properties`
  from https://fabricmc.net/develop (loader, Fabric API, Loom). `fabric_api_version` is a placeholder.
- If the build fails on a class/method name, it is likely a 1.21.11 mapping rename. Likely spots:
  `server.getAllLevels()`, `level.getAllEntities()`, `getPlayerList().broadcastSystemMessage(...)`.
  Fix the names, do not change the behavior.
- The workflow has no Gradle wrapper; it uses `gradle` from setup-gradle. Generate a wrapper if preferred.
- Output jar: `build/libs/laghelper-1.0.0.jar` (not the `-sources` jar). Upload it to the `mods` folder
  on Minehut, alongside Fabric API.
