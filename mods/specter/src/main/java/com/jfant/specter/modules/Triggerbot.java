package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import com.jfant.specter.pvp.ActionClaim;
import com.jfant.specter.pvp.AttackTiming;
import com.jfant.specter.pvp.Hands;
import com.jfant.specter.pvp.Melee;
import com.jfant.specter.pvp.Pace;
import com.jfant.specter.pvp.Targets;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.input.Input;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Hits the player your crosshair is on when your swing is full, after a human reaction time. You do the aiming. Ported
 * from Specter's {@code modules.Triggerbot}.
 */
public class Triggerbot extends Module {
    public enum Crits {
        Off,
        Smart,
        Only
    }

    private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
    private final SettingGroup sgAdvanced = this.settings.createGroup("Advanced");

    private final Setting<Integer> reaction = this.sgGeneral.add(new IntSetting.Builder()
        .name("reaction")
        .description("Ticks before hitting a target that has just come under the crosshair (20 = one second). A little random extra is added to every hit so no two are timed alike.")
        .defaultValue(3)
        .range(0, 10)
        .sliderRange(0, 10)
        .build()
    );

    private final Setting<Crits> crits = this.sgGeneral.add(new EnumSetting.Builder<Crits>()
        .name("crits")
        .description("Off: hit as soon as ready. Smart: on the way up from a jump, wait to land the hit as a crit. Only: hit only with a crit.")
        .defaultValue(Crits.Smart)
        .build()
    );

    private final Setting<Integer> critWait = this.sgAdvanced.add(new IntSetting.Builder()
        .name("crit-wait")
        .description("With Smart crits, the longest a full swing is held for a crit before it goes anyway.")
        .defaultValue(8)
        .range(1, 20)
        .sliderRange(1, 20)
        .visible(() -> this.crits.get() == Crits.Smart)
        .build()
    );

    private final Setting<Boolean> holdAttack = this.sgGeneral.add(new BoolSetting.Builder()
        .name("hold-attack")
        .description("Only while you hold the attack button.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> weaponsOnly = this.sgGeneral.add(new BoolSetting.Builder()
        .name("weapons-only")
        .description("Only with a sword, axe, mace or trident in hand.")
        .defaultValue(true)
        .build()
    );

    private final AttackTiming timing = new AttackTiming();
    private long tick;
    private long seenAt;

    public Triggerbot() {
        super(SpecterAddon.SPECTER, "triggerbot", "Hits the player your crosshair is on when your swing is full, after a human reaction time. You do the aiming.");
    }

    @Override
    public void onActivate() {
        this.timing.lose();
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        this.tick++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !Hands.canAct()) {
            this.timing.lose();
            return;
        }
        Entity target = mc.hitResult instanceof EntityHitResult hit ? hit.getEntity() : null;
        if (target == null || !Targets.fightable(target)) {
            this.timing.lose();
            return;
        }
        if (target.getId() != this.timing.target()) {
            this.seenAt = this.tick;
        }
        this.timing.see(target.getId(), this.tick, Pace.ticks(this.reaction.get(), this.spread()));

        if (this.weaponsOnly.get() && !Melee.isWeapon(player.getMainHandItem())) return;
        if (this.holdAttack.get() && !Input.isPressed(mc.options.keyAttack)) return;
        if (ActionClaim.heldByOther(this) || ActionClaim.actedThisTick()) return;

        float cooldown = player.getAttackStrengthScale(0.5F);
        if (!this.timing.ready(this.tick, cooldown, Pace.ticks(0, Math.min(1, this.spread())))) return;

        boolean crit = Melee.wouldCrit(player, target);
        switch (this.crits.get()) {
            case Smart -> {
                if (!crit && Melee.critComing(player) && this.timing.chargedFor(this.tick) < this.critWait.get()) {
                    return;
                }
            }
            case Only -> {
                if (!crit) {
                    return;
                }
            }
            default -> {
            }
        }

        long charged = this.timing.chargedFor(this.tick);
        if (Hands.attack(target)) {
            this.timing.attacked();
            CombatSettings.say(this.title, "Hit " + target.getName().getString() + ": " + (this.tick - this.seenAt) + " ticks after it came under the crosshair, swing full for " + charged + ", " + (crit ? "crit" : "no crit") + ".");
        }
    }

    /** Random extra ticks on the reaction and on the pause after the swing fills: grows with the reaction time. */
    private int spread() {
        int r = this.reaction.get();
        return r == 0 ? 0 : Math.min(2, (r + 1) / 2);
    }
}
