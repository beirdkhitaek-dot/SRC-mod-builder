## What's new in 1.0.1
- Much smoother game while recording: the screen is now copied straight from the GPU instead of pixel by pixel, and all the heavy work happens on a separate thread.
- New **Smooth game first** option (ON by default): if recording would slow the game down, the recorder lowers its own frame rate instead of making the game lag.
- Colors fixed: red and blue were swapped (blue sky looked orange). If your video still looks wrong, turn on **Swap red/blue** in the settings.

## How to use
1. Put the jar in your `mods` folder (needs Fabric API; Mod Menu is optional).
2. In game press **Esc**, then tap **Record** (top-left). Tap **Stop recording** when done. Or use the chat command `/rec` (F9 with a keyboard).
3. Your video is in `<instance folder>/recordings/` (an `.avi` file that plays in VLC and MX Player).
4. Settings: **Esc -> Recorder settings** (or Mod Menu -> Chukl Recorder).
   - Still lagging? Set **Video size: Half** or lower **Smoothness** (fps).
   - Want it sharper? **Video size: Full** and **Video quality: Best** (bigger files).
