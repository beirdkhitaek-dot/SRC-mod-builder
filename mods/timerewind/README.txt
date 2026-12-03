TIME REWIND (Forge 1.20.1)

Keys (rebindable in Controls > Time Rewind):
  F6  quicksave
  F9  quickload
  R   hold to rewind the last 30 seconds, release to resume from there

Build:
 1. Download the Forge 1.20.1 MDK from files.minecraftforge.net and unzip it.
 2. Replace the MDK's src/ folder with the src/ folder from this zip.
 3. Copy the lines from gradle.properties.snippet into the MDK's gradle.properties.
 4. Run: gradlew build   (jar appears in build/libs/)
 5. Put the jar in the mods folder of a Forge 1.20.1 profile.
 Install it on the server too if you play multiplayer.

Saved and rewound: position, dimension, rotation, health, hunger, inventory, potion effects, XP.
NOT saved or rewound: blocks, mobs, items on the ground, world time.
