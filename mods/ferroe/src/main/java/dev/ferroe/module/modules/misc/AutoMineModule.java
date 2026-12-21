package dev.ferroe.module.modules.misc;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import net.minecraft.client.Minecraft;

/**
 * Holds the configured attack key so vanilla mining handles block progress,
 * tool speed, reach, and target changes normally.
 */
public class AutoMineModule extends Module {
    public AutoMineModule() {
        super("Auto Mine", "Automatically holds the attack key to mine", Category.MISC);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) {
            return;
        }
        boolean canMine = mc.player != null && mc.level != null && mc.screen == null;
        mc.options.keyAttack.setDown(canMine);
    }

    @Override
    protected void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null) {
            mc.options.keyAttack.setDown(false);
        }
        if (mc.gameMode != null) {
            mc.gameMode.stopDestroyBlock();
        }
    }
}
