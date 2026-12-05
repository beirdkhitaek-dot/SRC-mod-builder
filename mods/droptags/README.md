# dropTags (Fabric, Minecraft 1.21.11, CLIENT-side)

Shows the item name and stack count above dropped items. Only dropped items are affected.
Config: `config/droptags.properties` (enabled, maxDistance, showCount, minCount).

This is an original implementation. It gives dropped items a local-only custom name each tick;
the vanilla renderer draws it. Nothing is sent to the server.

## Notes for whoever builds this
- Mojang mappings, Java 21 target, build runs on Java 25 / Gradle 9.8.0 / Loom 1.19.7.
- Set loader_version and fabric_api_version in gradle.properties from https://fabricmc.net/develop.
- Not compiled by the author. If a name fails on 1.21.11 mappings, fix the name, keep the behavior.
  Likely spots: `client.level.entitiesForRendering()`, `stack.getHoverName()`, `item.distanceTo(...)`.
- Install on the CLIENT (your own game's mods folder), not on Minehut. It needs Fabric API.
- Output: `build/libs/droptags-1.0.0.jar` (not the -sources jar).
