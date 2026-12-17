# TurboCraft 2.0 (Fabric, Minecraft 1.21.11, client-side only)

FPS booster aimed at weak devices (written for Unisoc T606 / Mali-G57 via Zalith + MobileGlues).
Build: Java 21 target, Loom 1.19.7, Fabric API 0.141.7+1.21.11, Mojang mappings. Mod Menu 16.0.0 is optional.

## Changelog
### 2.0.1
- Added the TurboCraft logo (gear + bolt) as the mod icon in Mod Menu.

### 2.0.0
- **Frame-time tuner** replaces the FPS-based adaptive render distance. One shared level (0-8) lowers render distance, particle cap and entity distance together. It degrades quickly when the smoothed frame time (60% mean + 40% 90th percentile) is over the target by 12%, recovers only after 3 calm windows, blocks recovery for 3 windows after a drop and doubles that wait (up to 8x) if it flip-flops. Ignored: first 5 s after joining/changing dimension, open screens, pauses.
- **Profiler overlay** (`/turbocraft profiler`): FPS, frame-time graph, heap, tuner level, per-frame culled counts, top entity types (CPU ms/frame) and particle types (estimated ms/tick; the group time is shared out by particle count, so it is an estimate).
- **Block entity culling**: chests, signs, banners, beds - hard distance, plus a per-frame budget between near and far.
- **Entity LOD**: far entities lose name tags and shadows and get frozen walk animation inputs.
- **Chunk throttle**: when frames are slow, limits chunk rebuilds and mesh uploads per frame.
- **Profiles**: overworld / nether / end / combat overrides (edit via export/import or turbocraft.json).
- **Heap monitor**: warning message before low memory, optional automatic garbage collection.
- **Touch config screen**: scroll by dragging, big rows, clipboard and file import/export.
- **Plugin API v2**: cull rules, presets, settings (entrypoint `turbocraft`, interface `TurboCraftPlugin`).
- **Auto-compat**: Sodium -> chunk throttle off; Entity Culling -> entity + block entity culling off; ModernFix -> automatic GC off. Iris and Lithium are detected only. These are policy choices, not verified against those mods' internals; the "auto-compat" toggle disables them.
- Config file stays compatible: all v1 fields kept, new ones added. `adaptiveRenderDistance` now means "tuner on".
- Fixed: v1 did not compile on 1.21.11 (removed `GraphicsStatus`, `graphicsMode()`, old `ParticleStatus`); presets now use `GraphicsPreset`.

## Commands
`/turbocraft` (config), `preset potato|balanced|quality`, `toggle`, `status`, `reload`, `profiler [on|off]`, `profile <name|auto>`, `heap [free]`, `compat`, `export [file]`, `import [file]`, `apply <pluginPreset>`, `tuner reset`.

## Design rules
- All mixins `defaultRequire: 0` and `required: false`; each feature has its own mixin class, so one failing target disables only that feature.
- Direct Options access only in `vanilla/OptionsAccess`; other vanilla lookups in `vanilla/*`.
- No `@Shadow`/`@Accessor`; plain `@Redirect` (no MixinExtras dependency).

## Mixin targets and risk on update
| Mixin | Target | Feature | Risk |
|---|---|---|---|
| MinecraftMixin | `Minecraft.runTick(boolean)` HEAD | frame timing (tuner, profiler) | Low-medium: private method, name stable for years. If it fails, tuner has no data and stays idle. |
| EntityRendererMixin | `EntityRenderer.shouldRender(T,Frustum,double,double,double)` HEAD | entity culling | Medium: signature changed in past renderer refactors. |
| EntityLodMixin | `EntityRenderer.finalizeRenderState(T,S)` HEAD | entity LOD | High: new render-state API (1.21.2+), still moving; subclasses overriding it without calling super are not covered. |
| BlockEntityCullMixin | `BlockEntityRenderDispatcher.prepare(Camera)`, `.tryExtractRenderState(E,float,CrumblingOverlay)` | block entity culling | High: render-state extraction is recent and changes often. |
| ParticleEngineMixin | `ParticleEngine.tick()`, `.add(Particle)` | particle cap | Medium: particles were regrouped in 1.21.5+. |
| ParticleGroupProfilerMixin | `ParticleGroup.tickParticles()` | profiler (particles) | Medium: new class, profiler only. |
| EntityProfilerMixin | `EntityRenderDispatcher.submit(S,CameraRenderState,double,double,double,PoseStack,SubmitNodeCollector)` | profiler (entities) | High signature churn; profiler only. |
| SectionRebuildMixin | `SectionRenderDispatcher$RenderSection.rebuildSectionAsync(RenderRegionCache)`, `.setNotDirty()` | chunk throttle | High: must stay paired; if only one applies a section could stay stale or dirty (see note). |
| SectionUploadMixin | `SectionRenderDispatcher.uploadAllPendingUploads()` `Queue.poll` redirect (ordinal 0) | chunk throttle | High: depends on the bytecode shape of the loop. Sodium replaces all of this (auto-off). |

Note: the two SectionRebuildMixin injections are separate; if only `rebuildSectionAsync` applied and `setNotDirty` did not, throttled sections would be marked clean without rebuilding. Both target methods were confirmed in the 1.21.11 bytecode, so on this version they apply or fail together.

## Verification status
Verified against the real 1.21.11 mapped jar in CI: every class/method listed above (javap and bytecode dumps), and the whole mod compiles. **Not verified**: mixin application and behaviour at runtime (no Minecraft client could be launched in CI). Test on device; failures show as Mixin warnings in latest.log and only disable the affected feature.
