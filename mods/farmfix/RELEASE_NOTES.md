<p align="center"><img src="https://raw.githubusercontent.com/beirdkhitaek-dot/SRC-mod-builder/add-chukl-recorder/mods/farmfix/logo.png" width="128"></p>

## What's new in 1.1.0 - Redstone farm support
Redstone farms (pistons, observers, hoppers, droppers, dispensers, spawner farms) lag in different ways from TNT farms, so this update adds:
- **Far sound limiter.** Pistons, hoppers and droppers fire thousands of sounds. Far ones are dropped and busy ticks are limited. Sounds within 10 blocks are always heard. (Setting: "Limit far sounds")
- **Moving pistons and other block entities are limited per frame**, not only by distance.
- **Far minecarts, boats, item frames and every other non-living entity are now hidden too**, and their far physics skipped.
- "Hide far mobs too" now also skips far mob movement on your side (mob/spawner farms).
- New strength numbers for all of the above (Light / Normal / Strong / Extreme).

## Still included from 1.0.0
Auto farm mode, hiding far items/TNT/XP, skipping far item physics, thinning particles, hiding far chests/signs.

## How to use
1. Put `FarmFix-1.1.0.jar` in your `mods` folder with Fabric API (Mod Menu optional).
2. Play. Near a farm the screen shows "Farm Fix ON".
3. Still lagging? Pause menu -> Farm Fix settings -> Strength: Strong or Extreme, and turn on "Hide far mobs too".
- **F8** farm mode on/off, **F7** settings, `/farmfix`.

Honest note: block updates from redstone make the game rebuild nearby chunks, and this version does not change that yet. It is untested on real phones; tell me your FPS before/after near the farm.
