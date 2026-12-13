# SRC-mod-builder

## SoupVisuals (Android / Pojav build)

SoupVisuals 1.21.11 (3.2.0) patched to start on PojavLauncher and ZalithLauncher. The original mod only has a Windows Discord library, which crashed it on phones. Now, if that library cannot load, Discord Rich Presence is turned off and the rest works. On PC nothing changes.

- `soupvisuals/SoupVisuals-1.21.11-3.2.0.jar` is the original jar, `soupvisuals/patcher/` is the patch, `.github/workflows/build-soupvisuals.yml` builds it and publishes a release with `SoupVisuals-1.21.11-3.2.0-android.N.jar`.
- To make a new build, change the number in `soupvisuals/VERSION` (`android.1` to `android.2`) and push.
- Use it on a Fabric 1.21.11 version with Fabric API, ideally with the MobileGlues renderer.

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
