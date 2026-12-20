<p align="center"><img src="https://raw.githubusercontent.com/beirdkhitaek-dot/SRC-mod-builder/add-chukl-recorder/mods/chuklrecorder/logo.png" width="128"></p>

## What's new in 1.0.3 - Smooth 60 fps video result
- **The video result can be 60, 90 or 120 fps** while the game is still recorded at your normal "Smoothness" fps (for example 24 or 30). The frames in between are blended from two recorded frames, so motion looks smoother without making the game lag more.
- New setting **Video result** (default 60 fps). Set it to "same as recording" to turn it off.
- Sound stays in sync (it is delayed by a tiny amount to match the smoothed picture).
- Needs the phone MP4 encoder. If it is not available the video stays at the recording fps and the chat tells you.
- Everything from 1.0.2 is still there: game sound, MP4 for social apps, copy to Movies, logo.

## How to use
- **F9** start/stop, **F10** settings, pause-menu buttons, or `/rec start|stop|settings`.
- Settings: "Smoothness" is how often the game is recorded. "Video result" is the fps of the finished video.
- Videos are in your instance's `recordings` folder (MP4s are also copied to `Movies/ChuklRecorder`).

Honest note: this is frame blending, not real motion prediction. Fast movement can look slightly soft or ghosted, and it can never invent detail the game did not draw. Untested on every phone; please tell me what the chat message says after recording.
