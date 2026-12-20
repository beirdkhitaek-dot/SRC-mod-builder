<p align="center"><img src="https://raw.githubusercontent.com/beirdkhitaek-dot/SRC-mod-builder/add-chukl-recorder/mods/farmfix/logo.png" width="128"></p>

## What's new in 1.0.0 - First release
Farm Fix removes the FPS drop you get near farms (TNT dupers, cobblestone/item farms, mob farms, XP farms). It works on the client only, so it also works on servers you do not own.

- **Starts by itself** when the world has many entities (default 120), and stops when things calm down. Or force it with a key/button.
- **Hides far items, TNT, falling blocks, XP orbs and projectiles**, and limits how many are drawn each frame. Things close to you are always drawn.
- **Skips far item physics** on your side, so thousands of items stop eating CPU.
- **Thins out particles** (TNT explosions make clouds of them).
- **Hides far chests, signs and other block entities.**
- Optional: hide far mobs too (mob farms).
- Strength: Light / Normal / Strong / Extreme.
- Settings screen in Mod Menu, the pause menu, or key F7.

## How to use
1. Put `FarmFix-1.0.0.jar` in your `mods` folder with Fabric API (Mod Menu optional).
2. Play. Near a farm the screen shows "Farm Fix ON".
3. Still lagging? Pause menu -> Farm Fix settings -> Strength: Strong or Extreme, and turn on "Hide far mobs too".
- **F8** farm mode on/off, **F7** settings, `/farmfix`.

Honest note: this fixes the part of the lag your device causes (drawing and simulating entities). It cannot fix lag that comes from the server. It is untested on real phones so far; tell me your FPS before/after.
