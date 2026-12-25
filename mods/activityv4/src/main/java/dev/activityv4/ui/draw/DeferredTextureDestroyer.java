package dev.activityv4.ui.draw;

import dev.activityv4.feature.ExtensionBootstrap;
import java.util.ArrayDeque;
import net.minecraft.util.Identifier;

final class DeferredTextureDestroyer {
    private static final long DESTROY_DELAY_NANOS = 1000000000L;
    private static final ArrayDeque<RetiredTexture> PENDING_TEXTURES = new ArrayDeque();

    private DeferredTextureDestroyer() {
    }

    static void retire(Identifier textureId) {
        PENDING_TEXTURES.add(new RetiredTexture(textureId, System.nanoTime()));
    }

    static void destroyExpired() {
        long now = System.nanoTime();
        while (!PENDING_TEXTURES.isEmpty() && now - PENDING_TEXTURES.peek().retiredAtNanos() > 1000000000L) {
            ExtensionBootstrap.CLIENT.getTextureManager().destroyTexture(PENDING_TEXTURES.poll().textureId());
        }
    }

    private record RetiredTexture(Identifier textureId, long retiredAtNanos) {
    }
}
