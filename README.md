# SRC-mod-builder

## Mobile support (Petey Client + Petey+ on PojavLauncher / Zalith)

![logo](logo.png)

Makes Petey Client and the Petey+ addon (Minecraft 1.21.11, Fabric) start and be usable on Android launchers. The client's menu is drawn with Dear ImGui, whose bundled natives only exist for Windows, macOS and Linux x86_64, so on a phone the menu could not load. On a phone the mod now uses a touch menu built only from Minecraft's own buttons.

**Install on PojavLauncher / ZalithLauncher**
1. Make a Fabric 1.21.11 version and install Fabric API.
2. Download the two artifacts from the latest "Petey" run in the Actions tab: `petey-client-mobile` and `petey-paid-mobile`.
3. Put `petey-client-1.0.3-mobile.1.jar` and `petey-paid-1.0.3-mobile.1.jar` in that version's `mods` folder (the original client jar also works, the patched one just skips ImGui cleanly).
4. Pick the MobileGlues renderer if you can.
5. In the game, open the menu with the **Petey Client** button on the pause screen, or type `/petey` in chat. Tap a category, tap a module name for its settings, tap ON/OFF to switch it. Use Up / Down to scroll.

**How it decides it is on a phone:** Pojav / Zalith environment variables or system properties, Android paths, or 64-bit ARM Linux without a desktop. Force it with `-Dpetey.mobile=true` (or `false`). Pass `-Dpetey.plainmenu=false` to try ImGui anyway.

**Known limits**
- Not tested on a real phone yet.
- The ImGui HUD (HUD panels, toasts, ESP labels drawn with ImGui) is off on phones; modules still run.
- Text settings, colour settings and lists (presets, item/block lists, per-block ESP colours) can now be viewed *and* edited in the touch menu: text boxes use the phone's own keyboard, colours have a preset grid plus R/G/B/A +/- controls, and lists get an add/remove screen. Per-block ESP colours can be set individually too; which blocks/entities are highlighted and their tracer line are also full touch controls.
- Key bindings can be set in the touch menu with a physical/Bluetooth keyboard or PojavLauncher's own key-mapped on-screen controls (tap the setting, then press the key); there's no touch-only way to "press" an arbitrary key, so a module whose only trigger is a keybind still needs one of those.
- Windows-only extras (Spotify media reader, stream tools, Discord pipe) do nothing on Android. The TunnelFly dashboard may not open a browser.
- The best-effort ImGui aarch64 natives job (`imgui-natives-linux-aarch64` artifact, only if it builds) is not bundled in the jars and is untested. Try it with `-Dimgui.library.path=<folder>`.
- The Petey client is All Rights Reserved. Keep this repo private and do not publish the jars, decompiled sources or artifacts.

## Lite PvP modpack

**Minecraft 1.21.11 (Fabric)**, version 2.0.0. 31 mods, no cheat or hacked-client mods. Everything in Lite below (except ModernFix, which has no version for it), plus:

| Mod | What it does |
| --- | --- |
| AxolotlClient | Customizable HUD (keystrokes, CPS, armor, potion timers, crosshair) |
| CookeyMod | PvP-client style visual tweaks |
| Better Ping Display | Ping as a number in the player list |
| 3D Skin Layers | 3D outer layer on player skins |
| Not Enough Animations | First-person animations shown in third person |
| Visuality | Extra particles |
| Chat Heads | Player face next to chat messages |
| ShulkerBox Tooltip | Preview what is inside a shulker box |
| Mouse Tweaks | Faster inventory dragging |
| Controlling | Search the key bindings screen |

Download `Lite-PvP-2.0.0-1.21.11.mrpack` from [Releases](https://github.com/beirdkhitaek-dot/SRC-mod-builder/releases) and import it the same way as Lite. The project is in `lite-pvp/`, built by `.github/workflows/build-pvp.yml`. Check your server's rules before using HUD or animation mods.

## Lite modpack

A light performance and quality-of-life modpack for **Minecraft 1.21.8 (Fabric)**, version 1.0.0. No shaders, no cheat or hacked-client mods.

### Mods

| Mod | What it does |
| --- | --- |
| Fabric API | Base library most Fabric mods need |
| Sodium | Faster rendering |
| Lithium | Faster game logic |
| FerriteCore | Lower memory use |
| ImmediatelyFast | Faster HUD and text drawing |
| Entity Culling | Skips entities you cannot see |
| More Culling (beta) | Skips more hidden block faces |
| ScalableLux | Faster lighting |
| Krypton | Faster networking |
| Dynamic FPS | Lowers FPS when the game is in the background |
| FastQuit | Returns to the menu while the world saves |
| Sodium Extra | More video options |
| Reese's Sodium Options | Tidier video settings screen |
| Mod Menu | Mod list and settings |
| Cloth Config | Settings screen library |
| AppleSkin | Shows food and saturation values |
| Zoomify | Zoom key |

Added automatically as dependencies: Fabric Language Kotlin, YetAnotherConfigLib, Text Placeholder API.

**Not included:** ModernFix has no Fabric version for 1.21.8 on Modrinth.

### Download

Open [Releases](https://github.com/beirdkhitaek-dot/SRC-mod-builder/releases) while signed in to GitHub (this repo is private), pick the newest **Lite** release and download `Lite-1.0.0.mrpack`.

### Import into ZalithLauncher 2

1. Open ZalithLauncher 2 and sign in to your account.
2. Go to the download screen and open the **Modpacks** tab.
3. Tap **Import Modpack** and pick `Lite-1.0.0.mrpack` from your Downloads folder.
4. Keep the phone online while it downloads Minecraft, Fabric and the mods.
5. Select the new version and launch it.

### How the build works

- `lite/` is the [packwiz](https://packwiz.infra.link/) project: `pack.toml`, `index.toml` and one `.pw.toml` per mod.
- `.github/workflows/build.yml` runs on pushes that change `lite/`, `icon.png` or the workflow, and from **Actions > Build Lite modpack > Run workflow**. It exports the `.mrpack`, checks it, uploads it as an artifact and publishes a release.
- `icon.png` in the repo root is the pack icon.
- To change the mod list, edit `lite/mods.txt`, delete `lite/pack.toml` and push. All mods are then fetched again at their newest 1.21.8 versions.
- To change the version number, edit `version` in `lite/pack.toml` (and in `lite/setup.sh`, so a rebuild keeps it).
