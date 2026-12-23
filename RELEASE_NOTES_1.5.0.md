# NeverSkid v1.5.0 — Chukl Visual (Gooba-Build-V3 ports)

## What's new
- Chukl Visual addon modules re-ported from the correct source (Gooba-Build-V3), replacing the earlier Meteor-addon-based versions:
  - Gooba Sus Chunk Finder — geode/candle/cluster detection with light-based cavity scanning
  - Sus Chunk Finder v2
  - Chunk Finder v1
  - Amethyst ESP — hidden bud / palette-leak detection with cluster highlighting and tracers
- All four modules use plain setting names, sensible defaults, and run inside NeverSkid's budgeted per-tick scanner (lighter and slower automatically on Android/low-end devices).
- Previous round (Android/Zalith fixes) still included: vanilla-rendering fallback when native NanoVG isn't available, auto-detected Low-end Mode, and working GUI/chat/menus on Zalith.

## How to use
- Open the GUI with your bind key, switch to the **Addons** tab, and open the **Chukl Visual** category to find the four new modules.
- Each module has a `sensitivity`/detection setting, a toggle for chat alerts, and color/tracer options — defaults are tuned to be usable without changing anything.
- On phone (Zalith/MobileGlues), **Low-end Mode** is on by default and keeps these modules light; you can turn it off in Client Settings if your device handles it fine.
- This is a private test build — please check: GUI key opens all three menu styles, chat opens without crashing, and each Chukl Visual module works and shows reasonable FPS.
