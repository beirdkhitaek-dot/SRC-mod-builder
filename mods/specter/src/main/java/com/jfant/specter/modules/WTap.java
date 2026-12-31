package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import com.jfant.specter.pvp.Pace;
import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.input.Input;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * After each sprint hit, lets go of W (or taps S) for a tick so your next hit is a sprint hit again. Ported from Specter's
 * {@code modules.WTap}.
 */
public class WTap extends Module {
    public enum Mode {
        WTap("W Tap"),
        STap("S Tap");

        private final String title;

        Mode(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return this.title;
        }
    }

    private final SettingGroup sgGeneral = this.settings.getDefaultGroup();

    private final Setting<Mode> mode = this.sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .description("W Tap: let go of forward. S Tap: let go of forward and press back.")
        .defaultValue(Mode.WTap)
        .build()
    );

    private final Setting<Integer> hold = this.sgGeneral.add(new IntSetting.Builder()
        .name("hold")
        .description("Ticks the tap lasts, starting on the tick of the hit.")
        .defaultValue(1)
        .range(1, 3)
        .sliderRange(1, 3)
        .build()
    );

    private final Setting<Double> chance = this.sgGeneral.add(new DoubleSetting.Builder()
        .name("chance")
        .description("Percent of sprint hits that get a tap. Below 100 so not every single hit does.")
        .defaultValue(100.0)
        .range(0.0, 100.0)
        .sliderRange(0.0, 100.0)
        .build()
    );

    private int remaining;
    private boolean wasSprinting;

    public WTap() {
        super(SpecterAddon.SPECTER, "w-tap", "After each sprint hit, lets go of W (or taps S) for a tick so your next hit is a sprint hit again.");
    }

    @Override
    public void onDeactivate() {
        if (this.remaining > 0) {
            this.restore();
        }
        this.remaining = 0;
    }

    @EventHandler
    private void onAttack(AttackEntityEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(event.entity instanceof LivingEntity)) {
            return;
        }
        boolean fullSprintHit = mc.player.isSprinting()
            && !(mc.player.getAttackStrengthScale(0.5F) <= 0.9F)
            && Input.isPressed(mc.options.keyUp);
        if (!fullSprintHit) {
            CombatSettings.say(this.title, "No tap: not a full sprint hit with forward held.");
            return;
        }
        if (!Pace.chance(this.chance.get())) {
            CombatSettings.say(this.title, "No tap: chance.");
            return;
        }
        this.wasSprinting = true;
        this.remaining = this.hold.get();
        this.release();
        CombatSettings.say(this.title, "Tap for " + this.remaining + " tick" + (this.remaining == 1 ? "" : "s") + ".");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (this.remaining <= 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        this.remaining--;
        if (this.remaining != 0 && mc.screen == null) {
            this.release();
            return;
        }
        this.remaining = 0;
        this.restore();
        // players who start a sprint by tapping W twice would lose it with the tap: give it back
        LocalPlayer me = mc.player;
        if (this.wasSprinting && me != null && mc.screen == null && Input.isPressed(mc.options.keyUp) && !me.isUsingItem()) {
            me.setSprinting(true);
        }
        this.wasSprinting = false;
    }

    private void release() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.keyUp.setDown(false);
        if (this.mode.get() == Mode.STap) {
            mc.options.keyDown.setDown(true);
        }
    }

    private void restore() {
        Minecraft mc = Minecraft.getInstance();
        boolean free = mc.screen == null;
        mc.options.keyUp.setDown(free && Input.isPressed(mc.options.keyUp));
        mc.options.keyDown.setDown(free && Input.isPressed(mc.options.keyDown));
    }
}
