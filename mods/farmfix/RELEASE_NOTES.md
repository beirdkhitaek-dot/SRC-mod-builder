<p align="center"><img src="https://raw.githubusercontent.com/beirdkhitaek-dot/SRC-mod-builder/add-chukl-recorder/mods/farmfix/logo.png" width="128"></p>

## What's new in 1.2.0 - Forced fix for block-heavy farms
Huge farms made of thousands of pistons, observers and other blocks lag because of the blocks themselves (drawing them, and rebuilding their chunk meshes every time a piston moves), not only because of entities. This update goes after that:
- **Slow far chunk updates.** Far from you, a chunk's mesh may now rebuild at most about once per second (Normal) instead of every tick. Close chunks still update instantly. Everything catches up when farm mode turns off.
- **Auto lower view distance.** If FPS drops under 20 near a farm, Farm Fix lowers your render distance by 2 (down to 6), and puts your own value back when you walk away. Your value is also restored the next time you start the game if it was closed while lowered.
- Status text now shows FPS and when the view distance was lowered.

## Still included
Far entities hidden, far item physics skipped, particles thinned, far block entities capped, far sounds limited, auto farm mode.

## How to use
1. Put `FarmFix-1.2.0.jar` in your `mods` folder with Fabric API (Mod Menu optional).
2. Near a farm the screen shows "Farm Fix ON". For the biggest farms set **Strength: Strong or Extreme**.
3. **F8** farm mode on/off, **F7** settings, `/farmfix`. Pause menu -> Farm Fix settings also works on phone.

Tip: ESP modules that draw a box on every piston or water block (like Piston Esp) cost a lot of FPS on farms with thousands of them. Turn those off for a test.
Honest note: untested on real phones; I cannot promise 60 FPS on a huge farm, but these are the two biggest levers a client mod has. Tell me your FPS before and after.
