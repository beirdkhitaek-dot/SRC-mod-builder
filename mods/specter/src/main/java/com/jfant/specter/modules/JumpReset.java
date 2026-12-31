package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import com.jfant.specter.pvp.Pace;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.input.Input;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;

/**
 * Jumps on the tick after a hit knocks you back, the way players jump-reset by hand, to take less knockback. Ported from
 * Specter's {@code modules.JumpReset}.
 */
public class JumpReset extends Module {
    private static final double MIN_PUSH = 0.1;

    private final SettingGroup sgGeneral = this.settings.getDefaultGroup();

    private final Setting<Double> chance = this.sgGeneral.add(new DoubleSetting.Builder()
        .name("chance")
        .description("Percent of knockbacks that get a jump reset.")
        .defaultValue(100.0)
        .range(0.0, 100.0)
        .sliderRange(0.0, 100.0)
        .build()
    );

    private boolean pending;
    private boolean pressed;

    public JumpReset() {
        super(SpecterAddon.SPECTER, "jump-reset", "Jumps on the tick after a hit knocks you back, the way players jump-reset by hand, to take less knockback.");
    }

    @Override
    public void onDeactivate() {
        if (this.pressed) {
            this.restore();
        }
        this.pending = this.pressed = false;
    }

    @EventHandler
    private void onPacket(PacketEvent.Receive event) {
        if (!(event.packet instanceof ClientboundSetEntityMotionPacket packet)) {
            return;
        }
        Vec3 velocity = packet.getMovement();
        if (velocity.y <= 0.0 || Math.hypot(velocity.x, velocity.z) < MIN_PUSH) {
            return;
        }
        int id = packet.getId();
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            // only a hit counts: a wind charge, a pearl or a rod pull leaves no hurt flash
            if (mc.player != null && mc.player.getId() == id && mc.player.hurtTime > 0) {
                this.pending = true;
            }
        });
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (this.pressed) {
            this.pressed = false;
            this.restore();
        }
        if (!this.pending) {
            return;
        }
        this.pending = false;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) {
            return;
        }
        boolean sprintingForward = player.onGround()
            && player.isSprinting()
            && Input.isPressed(mc.options.keyUp)
            && !player.isInWater()
            && !player.isInLava()
            && !player.onClimbable()
            && !player.isPassenger()
            && !player.isFallFlying();
        if (!sprintingForward) {
            CombatSettings.say(this.title, "Knockback, no jump: not sprinting forward on the ground.");
            return;
        }
        if (!Pace.chance(this.chance.get())) {
            CombatSettings.say(this.title, "Knockback, no jump: chance.");
            return;
        }
        mc.options.keyJump.setDown(true);
        this.pressed = true;
        CombatSettings.say(this.title, "Knockback: jumped.");
    }

    private void restore() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.keyJump.setDown(mc.screen == null && Input.isPressed(mc.options.keyJump));
    }
}
