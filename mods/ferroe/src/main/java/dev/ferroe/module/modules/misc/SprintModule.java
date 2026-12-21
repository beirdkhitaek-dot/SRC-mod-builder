package dev.ferroe.module.modules.misc;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.module.modules.misc.FreecamModule;
import net.minecraft.client.Minecraft;

public class SprintModule extends Module {
    /** Vanilla sprint food gate — not exposed as a setting. */
    private static final int MIN_HUNGER = 6;

    public SprintModule() {
        super("Sprint", "Force sprint when moving forward", Category.MISC);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        FreecamModule freecam = FreecamModule.get();
        if (freecam != null && freecam.isActive()) {
            return;
        }
        if (mc.player.getFoodData().getFoodLevel() <= MIN_HUNGER) {
            return;
        }
        if (mc.options.keyUp.isDown() && !mc.player.isShiftKeyDown() && !mc.player.isUsingItem()) {
            mc.options.keySprint.setDown(true);
            mc.player.setSprinting(true);
        }
    }

    @Override
    protected void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null) {
            mc.options.keySprint.setDown(false);
        }
    }
}
