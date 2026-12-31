package com.jfant.specter.pvp;

import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.KeybindSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.misc.input.Input;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * "Hold this button while a macro runs" setting pair: either the use button (right-click) or a key of your choice.
 * Ported from Specter's {@code pvp.HoldKey}, on Meteor's settings and input helpers.
 */
public final class HoldKey {
    public enum Mode {
        Use("Hold Use"),
        Key("Hold Key");

        private final String title;

        Mode(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return this.title;
        }
    }

    private final Setting<Mode> mode;
    private final Setting<Keybind> key;

    public HoldKey(SettingGroup group, String what) {
        this.mode = group.add(new EnumSetting.Builder<Mode>()
            .name("activation")
            .description("Hold Use: " + what + " while you hold your use button (right-click). Hold Key: while you hold the key below.")
            .defaultValue(Mode.Use)
            .build()
        );
        this.key = group.add(new KeybindSetting.Builder()
            .name("hold-key")
            .description("The key to hold, with activation on Hold Key.")
            .defaultValue(Keybind.none())
            .visible(() -> this.mode.get() == Mode.Key)
            .build()
        );
    }

    public boolean held() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) {
            return false;
        }
        return this.mode.get() != Mode.Key
            ? Input.isPressed(mc.options.keyUse)
            : this.key.get().isSet() && this.key.get().isPressed();
    }

    public boolean onUseButton() {
        return this.mode.get() == Mode.Use;
    }

    /** Stops the use button from firing while a macro owns it. */
    public void suppress() {
        if (this.onUseButton()) {
            KeyMapping use = Minecraft.getInstance().options.keyUse;
            use.setDown(false);
            while (use.consumeClick()) {
                // drain queued clicks
            }
        }
    }

    /** Gives the use button back to your physical state. */
    public void release() {
        Minecraft mc = Minecraft.getInstance();
        if (this.onUseButton()) {
            mc.options.keyUse.setDown(mc.screen == null && Input.isPressed(mc.options.keyUse));
        }
    }
}
