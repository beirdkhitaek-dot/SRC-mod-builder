package com.jfant.specter.pvp;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** Melee weapon and crit helpers. Ported from Specter's {@code pvp.Melee}. */
public final class Melee {
    private Melee() {
    }

    public static boolean isWeapon(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.MACE) || stack.is(Items.TRIDENT);
    }

    /** Level of an enchantment on a stack (0 = none). */
    public static int level(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
            if (entry.getKey().is(enchantment)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    /**
     * How good a mace is for this smash: Density adds damage per block fallen, Breach cuts the target's armour, Wind Burst
     * launches you again. A worn mace loses to a fresh one only when it would break on the hit.
     */
    public static double maceScore(ItemStack stack, LivingEntity target, double fall) {
        if (!stack.is(Items.MACE) || stack.nextDamageWillBreak()) {
            return -1.0;
        }
        double density = level(stack, Enchantments.DENSITY) * 0.5 * fall;
        double breach = level(stack, Enchantments.BREACH) * 0.15 * target.getArmorValue() * 2.0;
        double wind = level(stack, Enchantments.WIND_BURST) * 1.5;
        double sharp = level(stack, Enchantments.SHARPNESS) * 0.5;
        return density + breach + wind + sharp + 0.01 * (stack.getMaxDamage() - stack.getDamageValue()) / Math.max(1, stack.getMaxDamage());
    }

    /** True when the next hit from {@code player} would be a critical hit on {@code target}. */
    public static boolean wouldCrit(LocalPlayer player, Entity target) {
        return player.fallDistance > 0.0
            && !player.onGround()
            && !player.onClimbable()
            && !player.isInWater()
            && !player.isPassenger()
            && target instanceof LivingEntity
            && !player.isSprinting();
    }

    /** True while you are on your way down into a crit (rising and airborne means no crit yet). */
    public static boolean critComing(LocalPlayer player) {
        return !player.onGround() && player.getDeltaMovement().y > 0.0 && !player.onClimbable() && !player.isInWater() && !player.isPassenger();
    }

    /** True when {@code target} is blocking with a shield that faces {@code attacker}. */
    public static boolean shieldFacing(LivingEntity target, Player attacker) {
        if (!target.isBlocking()) {
            return false;
        }
        Vec3 facing = target.getViewVector(1.0F);
        Vec3 toAttacker = attacker.position().subtract(target.position());
        return new Vec3(facing.x, 0.0, facing.z).dot(new Vec3(toAttacker.x, 0.0, toAttacker.z)) > 0.0;
    }
}
