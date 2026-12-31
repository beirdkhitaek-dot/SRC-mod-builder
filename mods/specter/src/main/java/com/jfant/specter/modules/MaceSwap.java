package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import com.jfant.specter.pvp.ActionClaim;
import com.jfant.specter.pvp.Hands;
import com.jfant.specter.pvp.Melee;
import com.jfant.specter.pvp.SlotReturn;
import com.jfant.specter.pvp.Targets;
import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/**
 * Hitting something while falling far enough for a mace smash swaps the hit to the mace in your hotbar, then swaps back.
 * Ported from Specter's {@code modules.MaceSwap}.
 */
public class MaceSwap extends Module {
    private final SettingGroup sgGeneral = this.settings.getDefaultGroup();

    private final Setting<Double> minFall = this.sgGeneral.add(new DoubleSetting.Builder()
        .name("min-fall")
        .description("Blocks fallen before a hit is swapped to the mace (a smash needs more than 1.5).")
        .defaultValue(3.0)
        .range(1.6, 30.0)
        .sliderRange(1.6, 30.0)
        .build()
    );

    private final Setting<Boolean> mobs = this.sgGeneral.add(new BoolSetting.Builder()
        .name("mobs")
        .description("Swap for hits on mobs too, not only players.")
        .defaultValue(false)
        .build()
    );

    private final SlotReturn slots = new SlotReturn();
    private boolean returnNext;

    public MaceSwap() {
        super(SpecterAddon.SPECTER, "mace-swap", "Hitting something while falling far enough for a mace smash swaps the hit to the mace in your hotbar, then swaps back.");
    }

    @Override
    public void onDeactivate() {
        this.slots.restore(CombatSettings.switchBack());
        ActionClaim.release(this);
        this.returnNext = false;
    }

    @EventHandler
    private void onAttack(AttackEntityEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(event.entity instanceof LivingEntity target)) {
            return;
        }
        if (!(this.mobs.get() || Targets.enemy(target))) {
            return;
        }
        if (player.fallDistance < this.minFall.get() || player.isFallFlying() || player.onGround()) {
            return;
        }
        if (player.getMainHandItem().is(Items.MACE) || ShieldBreaker.wants(target)) {
            return;
        }
        double fall = player.fallDistance;
        int mace = Hands.bestHotbar(stack -> Melee.maceScore(stack, target, fall));
        if (mace != -1 && ActionClaim.acquire(this)) {
            this.slots.take(mace);
            this.returnNext = true;
            CombatSettings.say(this.title, "Fell " + String.format("%.1f", fall) + " blocks: hit " + target.getName().getString() + " with the mace in slot " + (mace + 1) + ".");
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (this.returnNext) {
            this.returnNext = false;
            this.slots.restore(CombatSettings.switchBack());
            ActionClaim.release(this);
        }
    }
}
