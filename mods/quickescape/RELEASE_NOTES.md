<p align="center"><img src="https://raw.githubusercontent.com/beirdkhitaek-dot/SRC-mod-builder/add-chukl-recorder/mods/quickescape/logo.png" width="128"></p>

## What's new in 1.0.0 - First release
Quick Escape gets you out of a spot that freezes your game (like the farm area on DonutSMP).
- **Sends `/rtp east` right after you join** and retries every 4 seconds until you have moved 100+ blocks away, then stops. Up to 12 tries. It stops by itself so you do not get muted for chat spam.
- **Lowers your view distance while escaping** (to 2) so the game is not drawing the whole farm, then puts your own value back. It is also restored the next time you start the game if it was closed in the middle.
- Only runs on servers whose address contains "donut" (change or clear it in the settings).
- The command is editable: type any command (no slash).

## How to use
1. Put `QuickEscape-1.0.0.jar` in your `mods` folder with Fabric API (Mod Menu optional).
2. Join the server. It starts on its own and prints "[Quick Escape] Sent /rtp east (try 1)" in chat.
3. Manual: **F6**, the pause-menu button "Escape", or `/escape`. Settings: **F5**, pause-menu "Escape settings", or Mod Menu.

Honest notes: if the server blocks commands for a few seconds after joining, or /rtp has a cooldown, it keeps retrying until it works. If your game is already frozen before the world loads, nothing can run yet; lower `renderDistance` in `options.txt` once, then this takes over. Untested on a real phone.
