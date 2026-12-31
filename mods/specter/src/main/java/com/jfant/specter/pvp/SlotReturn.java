package com.jfant.specter.pvp;

import meteordevelopment.meteorclient.utils.player.InvUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;

/**
 * Remembers the hotbar slot you were on, swaps to another hotbar slot for an action, and swaps back afterwards. Ported
 * from Specter's {@code pvp.SlotReturn}, using Meteor's {@link InvUtils#swap} instead of Specter's own inventory helper.
 */
public final class SlotReturn {
    private int saved = -1;
    private int chosen = -1;

    /** Switches to {@code slot} (a hotbar index), remembering the slot you started on. */
    public void take(int slot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && Inventory.isHotbarSlot(slot)) {
            int current = mc.player.getInventory().getSelectedSlot();
            if (this.saved == -1) {
                this.saved = current;
            }
            if (current != slot) {
                InvUtils.swap(slot, false);
            }
            this.chosen = slot;
        }
    }

    /** True while the slot we swapped to is still selected. */
    public boolean holding() {
        Minecraft mc = Minecraft.getInstance();
        return this.chosen != -1 && mc.player != null && mc.player.getInventory().getSelectedSlot() == this.chosen;
    }

    /** Swaps back to the saved slot if {@code back} is set and you have not scrolled away yourself, then forgets. */
    public void restore(boolean back) {
        if (back && this.holding() && this.saved != this.chosen && Inventory.isHotbarSlot(this.saved)) {
            InvUtils.swap(this.saved, false);
        }
        this.forget();
    }

    public void forget() {
        this.saved = -1;
        this.chosen = -1;
    }

    public boolean active() {
        return this.chosen != -1;
    }

    public int saved() {
        return this.saved;
    }
}
