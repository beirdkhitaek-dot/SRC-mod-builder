# dropTags 2.0 (Fabric, Minecraft 1.21.11, CLIENT-side)

- Name tags above dropped items: rarity-colored name plus gray "xN" stack count. Only dropped items are affected.
- Mod Menu config screen (vanilla widgets, no config library): on/off, range, count, rarity color, name filter.
- Seed Analyzer button in that screen: singleplayer only. Prints your own world's seed (decimal + hex) and copies it.
  On servers it is disabled; it does not try to recover a server's seed.
- Config file: `config/droptags.properties`.

All code here is original. Nothing is copied from any other client.

## How the tags work
Each tick nearby ItemEntity objects get a LOCAL-only custom name; the vanilla renderer draws it. Nothing is sent to the server.

## Notes for whoever builds this
- Mojang mappings, Java 21 target, build runs on Java 25 / Gradle 9.8.0 / Loom 1.19.7.
- Set loader_version, fabric_api_version and modmenu_version in gradle.properties (fabricmc.net/develop, modrinth).
- Not compiled by the author. If a name fails on 1.21.11 mappings, fix the name and keep the behavior.
  Likeliest spots:
  - `ItemStack.getStyledHoverName()` (rarity-colored name; fall back to `getHoverName()` if missing)
  - `client.level.entitiesForRendering()`
  - Screen/widget API: `CycleButton.onOffBuilder(..).create(..)`, `AbstractSliderButton` ctor,
    `EditBox.setHint/setResponder`, `Button.builder(..).bounds(..).tooltip(..)`,
    `GuiGraphics.drawCenteredString`
  - `Minecraft.getSingleplayerServer()`, `server.overworld().getSeed()`, `mc.keyboardHandler.setClipboard`,
    `mc.gui.getChat().addMessage`
- Mod Menu is `modCompileOnly` plus an optional "modmenu" entrypoint; the mod runs fine without it.
- Install on the CLIENT (your own mods folder), not on Minehut. Needs Fabric API.
- Output: `build/libs/droptags-2.0.0.jar` (not the -sources jar).

## Fix applied (blank/blurred config screen)
`DropTagsConfigScreen.render()` was missing a `this.renderBackground(graphics, mouseX, mouseY, delta)`
call before `super.render(...)`. Without it, only the vanilla blur/dirt background draws and the
panel/buttons never paint on top — this is almost certainly what caused the "just blur, shows nothing"
report. Also set `isPauseScreen()` to false so the game doesn't pause oddly behind it.

## New: keybind to open the config directly
A key binding (`key.droptags.open_config`, category `dropTags`, unbound by default — set it in
Controls) now opens `DropTagsConfigScreen` directly via `Minecraft.setScreen`, bypassing Mod Menu
entirely. Useful both as a convenience and to isolate whether a blank screen is dropTags' own bug
or a Mod Menu/theme conflict (if the keybind path also renders blank, the bug is in our screen; if
it's fine via keybind but blank via Mod Menu, it's a Mod Menu/theme interaction).

Depends on `fabric-key-binding-api-v1` (part of Fabric API, already a dependency).
