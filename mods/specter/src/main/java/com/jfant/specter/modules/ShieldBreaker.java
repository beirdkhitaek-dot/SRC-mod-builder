package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import com.jfant.specter.pvp.ActionClaim;
import com.jfant.specter.pvp.Hands;
import com.jfant.specter.pvp.Melee;
import com.jfant.specter.pvp.SlotReturn;
import com.jfant.specter.pvp.Targets;
import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;

/**
 * Hitting a player whose shield faces you swaps the hit to an axe from your hotbar, which disables the shield, then swaps
 * back. Ported from Specter's {@code modules.ShieldBreaker}.
 */
public class ShieldBreaker extends Module {
    private final SlotReturn slots = new SlotReturn();
    private boolean returnNext;

    public ShieldBreaker() {
        super(SpecterAddon.SPECTER, "shield-breaker", "Hitting a player whose shield faces you swaps the hit to an axe from your hotbar, which disables the shield, then swaps back.");
    }

    @Override
    public void onDeactivate() {
        this.slots.restore(CombatSettings.switchBack());
        ActionClaim.release(this);
        this.returnNext = false;
    }

    /** True when the Shield Breaker would swap for this target right now. */
    public static boolean wants(LivingEntity target) {
        ShieldBreaker module = Modules.get().get(ShieldBreaker.class);
        LocalPlayer me = Minecraft.getInstance().player;
        return module != null
            && module.isActive()
            && me != null
            && Targets.enemy(target)
            && Melee.shieldFacing(target, me)
            && Hands.hotbarSlot(stack -> stack.is(ItemTags.AXES)) != -1;
    }

    @EventHandler
    private void onAttack(AttackEntityEvent event) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && event.entity instanceof LivingEntity target && wants(target)) {
            if (!me.getMainHandItem().is(ItemTags.AXES) && ActionClaim.acquire(this)) {
                int axe = Hands.bestHotbar(stack -> stack.is(ItemTags.AXES) && !stack.nextDamageWillBreak() ? Hands.attackDamage(stack) : -1.0);
                if (axe == -1) {
                    axe = Hands.hotbarSlot(stack -> stack.is(ItemTags.AXES));
                }
                this.slots.take(axe);
                this.returnNext = true;
                CombatSettings.say(this.title, "Shield up on " + target.getName().getString() + ": hit with the axe in slot " + (axe + 1) + ".");
            }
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
