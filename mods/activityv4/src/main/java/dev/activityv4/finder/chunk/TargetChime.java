package dev.activityv4.finder.chunk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

final class TargetChime {
    TargetChime() {
    }

    private static PositionedSoundInstance tone(float pitch, float volume) {
        Identifier soundId = Identifier.of("minecraft", "block.note_block.chime");
        return PositionedSoundInstance.ui(SoundEvent.of(soundId), pitch, volume);
    }

    static void play() {
        SoundManager soundManager = MinecraftClient.getInstance().getSoundManager();
        soundManager.play(TargetChime.tone(0.8909f, 0.42f));
        soundManager.play(TargetChime.tone(1.3348f, 0.32f), 3);
    }
}
