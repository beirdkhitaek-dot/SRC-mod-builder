# TurboCraft (Fabric, Minecraft 1.21.11)

Client-side FPS mod: entity culling, particle budget, adaptive render distance,
one-click video presets, in-game config screen, Mod Menu support and a small API for other mods.

## Build

Requires **JDK 21**.

```bash
./gradlew build        # Windows: gradlew.bat build
```

The jar is in `build/libs/turbocraft-1.0.0.jar` (use the one WITHOUT `-sources`).
Copy it to your launcher's `mods` folder together with **Fabric API** (and optionally **Mod Menu**).

Dev client: `./gradlew runClient`

If Gradle can't find a dependency, open `gradle.properties` and update the versions from
https://fabricmc.net/develop (and Mod Menu's from its Modrinth page).

## Using it in-game

* Mod Menu -> TurboCraft -> Configure, or the command `/turbocraft`
* `/turbocraft preset potato|balanced|quality` applies vanilla video settings
* `/turbocraft toggle | status | reload`
* Config file: `config/turbocraft.json` (also holds the entity whitelist, e.g. `"minecraft:ender_dragon"`)

### Features

| Feature | What it does |
|---|---|
| Entity culling | Skips rendering entities beyond a distance (separate shorter distance for dropped items). Whitelist + players are exempt. |
| Particle limiter | Caps new particles accepted per tick, stops lag spikes from explosions / big fights. |
| Adaptive render distance | Steps render distance down/up by 1 chunk to hold a target FPS, restores your value on exit. |
| Presets | Potato / Balanced / Quality video-option bundles. |
| GC on disconnect | Frees memory after leaving a world (good on 8 GB phones). |

## API for other mods

```json
"entrypoints": { "turbocraft": ["com.example.MyPlugin"] }
```
```java
public class MyPlugin implements TurboCraftPlugin {
    public void register(TurboCraftApi api) {
        api.addEntityCullBypass(e -> e.getType() == MyEntities.BOSS);
    }
}
```

## Notes for Zalith / mobile

Pair it with Sodium + Lithium + FerriteCore + ModernFix, MobileGlues renderer,
and ~2.5-3 GB RAM. Use the **Potato** preset plus the particle limiter first.
