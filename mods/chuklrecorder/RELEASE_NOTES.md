## What's new
- First release: in-game screen recorder for Minecraft 1.21.11 (Fabric).
- Records the whole game picture (world, HUD, menus) smoothly, without lag spikes.
- Works on Android (Zalith). No extra app and no ffmpeg needed.
- Videos are saved in the `recordings` folder inside your instance folder.
- Settings screen in Mod Menu, in the pause menu, or with F10.

## How to use
1. Put the jar in your `mods` folder (needs Fabric API; Mod Menu is optional).
2. In game, press **Esc** and tap **Record** (top-left). Tap **Stop recording** when you are done.
   Or use the chat command `/rec`, or press **F9** if you have a keyboard.
3. Find your video in `<instance folder>/recordings/` (an `.avi` file that plays in VLC, MX Player and most players).
4. Settings: **Esc -> Recorder settings** (or Mod Menu -> Chukl Recorder).
   - Lag? Set **Video size: Half** or lower the **Smoothness** (fps).
   - Want sharper video? Set **Video size: Full** and **Video quality: Best**.
