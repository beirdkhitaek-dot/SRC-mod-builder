package com.pvpranked.enchantments;

import com.pvpranked.ExplosionUtil;
import com.pvpranked.FaithfulMace;
import com.pvpranked.entity.WindExplosionCalculator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public class MaceEnchantmentHelperPort {
    private static int level(ItemStack stack, net.minecraft.world.item.enchantment.Enchantment enchantment) {
        return EnchantmentHelper.getTagEnchantmentLevel(enchantment, stack);
    }

    public static float damagePerBlock(ItemStack stack) {
        return 0.5F * level(stack, FaithfulMace.DENSITY.get());
    }

    public static void windBurst(ItemStack stack, LivingEntity user, float fallDistance) {
        if (!(user instanceof Player player) || stack.isEmpty() || !(user.level() instanceof ServerLevel server)) return;
        int level = level(stack, FaithfulMace.WIND_BURST.get());
        if (level <= 0 || fallDistance < 1.5F || player.isFallFlying() || player.getAbilities().flying) return;
        float knockback = switch (level) {
            case 1 -> 1.2F;
            case 2 -> 1.75F;
            case 3 -> 2.2F;
            default -> 1.5F + (level - 1) * 0.35F;
        };
        ExplosionUtil.windExplosion(server, null, new WindExplosionCalculator(knockback), user.position(), 3.5F);
    }

    public static float damageAfterArmor(LivingEntity wearer, float damage, DamageSource source, float armor, float toughness) {
        float f = 2.0F + toughness / 4.0F;
        float effectiveness = Mth.clamp(armor - damage / f, armor * 0.2F, 20.0F) / 25.0F;
        if (source.getEntity() instanceof LivingEntity attacker && wearer.level() instanceof ServerLevel) {
            effectiveness = Mth.clamp(effectiveness - 0.15F * level(attacker.getMainHandItem(), FaithfulMace.BREACH.get()), 0.0F, 1.0F);
        }
        return damage * (1.0F - effectiveness);
    }
}
