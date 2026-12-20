<p align="center"><img src="https://raw.githubusercontent.com/beirdkhitaek-dot/SRC-mod-builder/add-chukl-recorder/mods/chuklrecorder/logo.png" width="128"></p>

## What's new in 1.0.2 - Sound and MP4 for social apps
- **Game sound is recorded** (toggle: "Record game sound").
- **MP4 (H.264 + AAC)** that works in social apps and video editors. On Android it uses the phone's hardware encoder, so much less lag.
- If the phone encoder is not available it falls back to AVI + WAV, and tells you in chat.
- Finished MP4 files are also copied to `Movies/ChuklRecorder` so your gallery and apps can see them.
- "Smooth game first" throttles capture when the game is slow.
- End-of-recording message shows the game FPS and capture cost.
- New logo.

## How to use
- **F9** start/stop, **F10** settings, or the pause-menu buttons, or `/rec start|stop|settings`.
- Videos are saved in your instance's `recordings` folder.
- Settings are also in Mod Menu.

Note: video FPS can't be higher than the game's own FPS. Untested on every phone; please report what the chat message says after recording.
