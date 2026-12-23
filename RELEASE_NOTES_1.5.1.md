# NeverSkid v1.5.1 — Freecam/FreeLook check + GUI/HUD scale fix

## What's new
- Verified Freecam and Free Look are Android-safe (no desktop-only APIs); both already work from the Ferroe base.
- Fixed GUI/HUD auto-scaling: on the native NanoVG renderer, the UI scale was based only on window height, which could make the menu and HUD far too big or far too small on unusual resolutions/aspect ratios (tall phone screens, very small or very large windows). It's now based on both width and height against a 1080p reference, clamped to a sane range, and still updates live when the resolution or window size changes.
- Carried over from v1.5.0: Chukl Visual modules re-ported from Gooba-Build-V3, Android/Zalith fallback rendering, Low-end Mode.

## How to use
- Freecam and Free Look are in the Render/Misc categories of the Client tab — no setup needed beyond their existing settings.
- The GUI and HUD should now size sensibly on your phone and stay sensible if you change resolution or window size; no new setting to configure.
- Private test build — please check: GUI/HUD size looks right on your phone's resolution, Freecam and Free Look both work without camera glitches, and nothing regressed from v1.5.0.
