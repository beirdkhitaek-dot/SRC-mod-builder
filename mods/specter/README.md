# Specter (1.21.11 port)

A port of [Specter Client](https://github.com/SpecterIsGoated/Specter-Client) (upstream targets Minecraft 26.3)
down to Minecraft **1.21.11**, built against this monorepo's usual Fabric conventions (see `mods/laghelper` for
the template this follows: `minecraft_version=1.21.11`, `loader_version=0.20.1`,
`fabric_api_version=0.141.6+1.21.11`, `loom_version=1.19.7`, Mojang mappings, Java 21/25).

## The key decision: addon, not a from-scratch core

Upstream Specter reimplements Meteor Client's entire framework inside its own `com.jfant.specter.core` package
(~600 files: module system, settings, GUI, HUD, command handling, ModMenu integration) as a renamed fork-with-
deltas, then layers ~96 gameplay modules on top, then layers a custom GPU renderer ("renderpearl") and 26.3-only
systems (SDL3 input, `GuiGraphicsExtractor`/`extract*`, record-based `ChunkPos`/packets, reversed-Z depth) on top
of *that*.

Reverse-porting `core` by hand, file-by-file, back to 1.21.11-era `GuiGraphics`/old render pipeline/old packet
classes, with no compiler available to check intermediate steps, was judged too slow and too risky to produce
anything real in one pass. The task brief itself suggested the lower-risk alternative, which is what this port
does: depend on the **stock Meteor Client 1.21.11 build** for all of the framework (`Module`, `SettingGroup`,
`Category`, the GUI/HUD/commands/ModMenu integration) and add Specter's own gameplay modules as a normal Meteor
addon on top, the same way `meteordevelopment.meteorclient.systems.modules.Module` subclasses work in any other
Meteor addon.

Concretely, upstream's `com.jfant.specter.core.settings.*` / `core.systems.modules.Module` /
`core.events.*` become `meteordevelopment.meteorclient.settings.*` / `...systems.modules.Module` /
`...events.*`, Specter's `SpecterCore.mc` becomes `Minecraft.getInstance()`, and `SpecterCore.EVENT_BUS` becomes
`MeteorClient.EVENT_BUS`.

**Dependency**: `gradle.properties` pins `meteor_client_version=1.21.11-SNAPSHOT` and `build.gradle` adds both
`https://maven.meteordev.org/releases` and `.../snapshots`. This is the same coordinate `mods/activity-finder`
uses; its CI run resolves Meteor and gets through `compileJava` and `remapJar` against Meteor's classes, so
the coordinate is known to resolve. (The previous pass guessed `1.21.11-21`; that was replaced.)

## What's ported

### Combat (new in 1.1.0)

- **Combat** (`modules/CombatSettings.java`): the shared settings page. Targets (players, hostiles, invisible,
  armourless), target priority, hotbar switch-back, and a debug switch that makes every combat module say in chat
  why it did or did not act. Its static getters are how the other modules read these settings. The module
  itself does nothing when toggled.
- **Triggerbot** (`modules/Triggerbot.java`): hits the player under the crosshair after a reaction delay, with
  Off / Smart / Only crit modes. You still do the aiming.
- **Mace Swap** (`modules/MaceSwap.java`): swaps the hit to the best mace in the hotbar when falling far enough
  for a smash, then swaps back.
- **Shield Breaker** (`modules/ShieldBreaker.java`): swaps the hit to an axe when the target's shield faces you.
- **W-Tap** (`modules/WTap.java`): lets go of forward (or taps S) for a tick after each sprint hit.
- **Jump Reset** (`modules/JumpReset.java`): jumps on the tick after a knockback that hit you.

### ESP / render (new in 1.1.0)

- **Block Highlight** (`modules/BlockHighlight.java`): the block you look at, with a gliding box, fade in and
  out, pulse / rainbow tint, face-only mode and mining progress.
  - *Not ported:* upstream's "hide vanilla outline" option. It needs a mixin into the game's block-outline
    renderer, and this port does not have one yet, so the option is left out rather than shipped as a no-op.
- **Hole ESP** (`modules/HoleEsp.java`): boxes long vertical 1x1 and 3x1 shafts. Chunks are scanned on a
  background thread, using Meteor's `ChunkDataEvent` / `BlockUpdateEvent` / `GameLeftEvent`.

### Shared support

- `pvp/Pace`, `pvp/AimMath`, `pvp/AimArbiter`, `pvp/AttackTiming`, `pvp/ActionClaim`, `pvp/SlotReturn`,
  `pvp/Melee`, `pvp/HoldKey`, `pvp/Targets`, `pvp/CombatState`, `pvp/Hands`, `pvp/Safety`.
  - `Safety` copies the two self-damage constants from upstream's `BlastMath` (`BlastMath` itself is not ported).
  - `Hands` is rewritten for 1.21.11's interaction API (see "Unverified calls" below).
- `render/EspStyle`: the shared fill / outline / distance-fade settings for box ESPs.

### Earlier (1.0.0)

- **Reach** (`modules/Reach.java`) - extra entity/block interaction range. Applied by a small mixin
  (`mixin/PlayerReachMixin.java`) onto `Player.entityInteractionRange()` / `Player.blockInteractionRange()`.
- **Auto Reconnect** (`modules/AutoReconnect.java`) - rejoins the last server after a disconnect. Nothing calls
  `remember()` yet, because the `ConnectScreen` mixin is still a TODO. Until that mixin exists, it only works
  after a manual `reconnect()` call.

## What's dropped or stubbed, and why

- **The rest of `com.jfant.specter.core`** (settings framework, GUI, HUD, command system, ModMenu integration):
  not reimplemented. Meteor Client 1.21.11's own equivalents are used directly. Customers get vanilla Meteor's UI,
  not a Specter-branded one.
- **HUD "cards" and everything drawn with them**: `render/CardText` (717 lines), `render/CardSpot`,
  `pvp/PvpCard`, `render/Corner`, and the modules that draw cards: **Totem Counter**, **Opponent Stats**,
  **Combat Strip**, **Anticheat Alerts**. These depend on `gui.theme.Pal`, `render.PurpleCard` and `HudCards`,
  none of which were in this batch, and on `NativeImage`/`DynamicTexture` for player heads. Porting them means
  porting that whole HUD stack first. Meteor's own HUD elements are the natural replacement and are the likely
  next step.
- **NoRender** (`modules/NoRender.java`): dropped for this batch. Its module is self-contained, but each effect
  (fire, underwater, in-block, vignette, portal, pumpkin/snow overlays) needs a mixin into the game's overlay
  methods. This port would have to guess those method names with no compiler to check, and a wrong
  `@Inject` target can stop the game from launching. Meteor 1.21.11 already ships a NoRender module with the same
  overlays, so the upstream one is not needed. If you want it anyway, say so and it becomes a mixin task.
- **Blast, BlastMath, Placing, MouseTurns** (`pvp/*`): not ported, as scoped. Only needed by crystal / anchor and
  aim assist, which are not in this batch.
- **Crystal PvP, Anchor PvP, Aimbot, Aim Assist, and all other modules not listed above**: not ported.
- **DonutGram** (`build.gradle.kts`'s `generateGramKey` task, the external signing-key file, the whole
  `com.jfant.specter.phone.apps.gram` package): dropped entirely per the task brief - it's signed telemetry/
  anti-piracy infrastructure tied to a key the user doesn't have here, not gameplay.
- **renderpearl / GpuKit and everything gated on it** (`Atmosphere`, `ColorGrading`, `Bioluminescence`,
  `Fireflies`-style marine/sky-shadow effects, the "sky lyrics" module, `DimensionSky`/`Skyboxes` where they
  depend on the GPU bind-group pipeline): dropped per the task brief - no 1.21.11 analog, these are 26.3's new
  GPU renderer only.
- **SDL3-only input handling**: not encountered in the ported modules; `HoldKey` and the input checks use
  Meteor's `Input.isPressed(KeyMapping)`.
- **Specter's module categories** (`PVP`, `ESP`, `VISUALS`): all ported modules sit in the single `Specter`
  category, the same as Reach and Auto Reconnect did in 1.0.0.

## Compile-verified, not runtime-verified

CI run `52874703246` (Gradle `build` on Temurin 25, Meteor `1.21.11-SNAPSHOT`) **compiles**, and the release
`specter-v1.21.11-1.1.0-build3` was published with `specter-1.21.11-1.1.0.jar`. The compile check confirmed every
Meteor and Mojang name listed below, except for the two that CI rejected and that were then fixed: `ChunkDataEvent.chunk`
(now `chunk()`), and `@ModifyReturnValue` in `PlayerReachMixin` (now a vanilla `@Inject`).

Nothing has been run in a game yet. Still to check at runtime: the mixin loads (`specter.mixins.json`), the
combat modules' timing against a real server, and the Hole ESP scan.

Names that compile but were chosen from memory (check first if behaviour looks wrong):

- Meteor: `MeteorClient.EVENT_BUS`, `events.entity.player.AttackEntityEvent` (field `entity`),
  `events.packets.PacketEvent.Receive` (`packet`), `events.world.TickEvent.Pre/Post`,
  `events.render.Render3DEvent` (`renderer.box(...)` with 10 args), `events.world.ChunkDataEvent` (field `chunk`),
  `events.world.BlockUpdateEvent` (field `pos`), `events.game.GameLeftEvent`, `utils.player.InvUtils.swap(int, boolean)`,
  `utils.player.ChatUtils.infoPrefix(String, String, Object...)`, `systems.friends.Friends.isFriend(Player)`,
  `utils.misc.input.Input.isPressed(KeyMapping)`, `utils.misc.Keybind.none()/isSet()/isPressed()`,
  `Module.title`, `Settings.createGroup(String)`, `Setting.visible(Supplier)`, `Setting.onChanged(Consumer)`.
- Mojang 1.21.11: `ClientboundSetEntityMotionPacket.getId()` / `getMovement()`,
  `ClientboundEntityEventPacket.getEventId()` / `getEntity(Level)`, `InteractionResult.consumesAction()`,
  `ItemStack.forEachModifier(EquipmentSlot, BiConsumer)`, `Holder.value()`, `AttributeModifier.Operation.ADD_VALUE`,
  `MultiPlayerGameMode.getDestroyStage()` / `isDestroying()`, `Player.blockInteractionRange()`,
  `ChunkPos.asLong(int,int)` / `ChunkPos.getX(long)` / `ChunkPos.getZ(long)`, `ChunkSource.getChunk(int,int,ChunkStatus,boolean)`,
  `LevelChunkSection.maybeHas(Predicate)` / `hasOnlyAir()`, `LevelHeightAccessor.getSectionsCount()`,
  `Options.getEffectiveRenderDistance()`.

## Build status

**Builds in CI, not locally.** This sandbox's network policy blocks Gradle's repositories, so the build cannot run
here. The GitHub Actions workflow `.github/workflows/build-specter.yml` is the real check: it builds on every push
under `mods/specter/**`, and it publishes a release on success. That workflow reads the version from
`gradle.properties`, so the jar name, release tag and title follow `mod_version`. The latest run compiled
(see "Compile-verified" above).

## How to build

```
cd mods/specter
gradle build --no-daemon --stacktrace
```
(or let the `build-specter.yml` GitHub Actions workflow do it on push to `mods/specter/**`).

## How this differs from upstream Specter

- Targets Minecraft 1.21.11 / Fabric Loader 0.20.1 / Fabric API 0.141.6+1.21.11 / Loom 1.19.7 / Java 21,
  instead of 26.3 / SDL3 / Loom 1.19.4 / Java 25.
- Is a Meteor Client addon (requires Meteor Client 1.21.11 installed separately) rather than a standalone client
  with its own GUI/HUD/branding.
- Ships 10 of upstream's ~96 gameplay modules (Reach, Auto Reconnect, Combat, Triggerbot, Mace Swap, Shield
  Breaker, W-Tap, Jump Reset, Block Highlight, Hole ESP); no HUD cards, no crystal/anchor/aim modules, no
  movement modules, no visual/sky modules, no DonutGram telemetry.
