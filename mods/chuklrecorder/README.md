<p align="center"><img src="logo.png" width="160"></p>

# Chukl Recorder
Fabric 1.21.11 client mod: in-game screen recorder (pure-Java MJPEG/AVI encoder, works on Android/Zalith).
Output: `<instance>/recordings/Recording_<date>.avi` (converted to `.mp4` automatically if `ffmpeg` exists).
Config: `config/chuklrecorder.json`, or the in-game screen (Mod Menu / pause menu / F10). Command: `/rec`.
Version is set in `gradle.properties` (`mod_version`, `update_name`).
