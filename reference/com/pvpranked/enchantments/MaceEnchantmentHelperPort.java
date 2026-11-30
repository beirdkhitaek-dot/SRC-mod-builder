package com.pvpranked.enchantments;

import com.pvpranked.EnchantmentSmashDamageInterface;
import com.pvpranked.FaithfulMace;
import com.pvpranked.MaceUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.apache.commons.lang3.mutable.MutableFloat;

public class MaceEnchantmentHelperPort {
   public static void forEachEnchantAfterPostHitMaceForWindBurst(ItemStack stack, LivingEntity userAndAttacker, float fallDist) {
      if (userAndAttacker instanceof Player && !stack.isEmpty()) {
         ListTag nbtList = stack.getEnchantmentTags();

         for (int i = 0; i < nbtList.size(); i++) {
            CompoundTag nbtCompound = nbtList.getCompound(i);
            BuiltInRegistries.ENCHANTMENT
               .getOptional(EnchantmentHelper.getEnchantmentId(nbtCompound))
               .ifPresent(
                  enchantment -> {
                     if (enchantment instanceof WindBurstEnchantment) {
                        ((WindBurstEnchantment)enchantment)
                           .onTargetDamagedCustomLocation(userAndAttacker, EnchantmentHelper.getEnchantmentLevel(nbtCompound), fallDist);
                     }
                  }
               );
         }
      }
   }

   public static float damageUtilDotGetDamageLeft(LivingEntity armorWearer, float damageAmount, DamageSource damageSource, float armor, float armorToughness) {
      float f = 2.0F + armorToughness / 4.0F;
      float g = Mth.clamp(armor - damageAmount / f, armor * 0.2F, 20.0F);
      float h = g / 25.0F;
      Entity attacker = damageSource.getEntity();
      ItemStack itemStack = attacker instanceof LivingEntity ? ((LivingEntity)attacker).getMainHandItem() : null;
      if (FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER
            .info(
               "Injecting mace damage alteration. Item that might be a mace: {}, attack victim: {}, attacker: {}",
               new Object[]{itemStack, armorWearer, damageSource.getEntity()}
            );
      }

      float i;
      if (itemStack != null && armorWearer.level() instanceof ServerLevel serverWorld) {
         i = Mth.clamp(getArmorEffectiveness(serverWorld, itemStack, armorWearer, damageSource, h), 0.0F, 1.0F);
      } else {
         i = h;
      }

      float j = 1.0F - i;
      return damageAmount * j;
   }

   public static float getArmorEffectiveness(ServerLevel world, ItemStack stack, Entity user, DamageSource damageSource, float baseArmorEffectiveness) {
      try {
         if (FaithfulMace.superfluousLogging()) {
            FaithfulMace.MOGGER.info("Calculating armor effectiveness when attacking item was {}", stack);
         }

         MutableFloat mutableFloat = new MutableFloat(baseArmorEffectiveness);
         forEachEnchantment(
            stack,
            (enchantment, level) -> {
               if (enchantment instanceof EnchantmentSmashDamageInterface) {
                  enchantment.modifyArmorEffectiveness(world, level, stack, user, damageSource, mutableFloat);
               } else if (enchantment != null) {
                  throw new IllegalStateException(
                     MaceUtil.format(
                        "Encountered enchantment {} on item {} that doesn't extend EnchantmentSmashDamageInterface while calculating mace armor effectiveness diff, despite the injected interface into superclass {} (Enchantment.class)!",
                        enchantment,
                        stack,
                        Enchantment.class
                     )
                  );
               }
            }
         );
         if (FaithfulMace.superfluousLogging()) {
            FaithfulMace.MOGGER.info(mutableFloat.floatValue() + " effectiveness diff");
         }

         return mutableFloat.floatValue();
      } catch (Exception var6) {
         FaithfulMace.MOGGER
            .error(
               "Exception caught while FaithfulMace was calculating armor effectiveness with stack {} user {} baseValue {} enchantments {}: ",
               new Object[]{stack, user, baseArmorEffectiveness, stack.getEnchantmentTags(), var6}
            );
         throw var6;
      }
   }

   public static float getSmashDamagePerFallenBlock(
      ServerLevel world, ItemStack stack, Entity target, DamageSource damageSource, float baseSmashDamagePerFallenBlock
   ) {
      try {
         MutableFloat mutableFloat = new MutableFloat(baseSmashDamagePerFallenBlock);
         forEachEnchantment(
            (enchantment, level) -> {
               if (enchantment instanceof EnchantmentSmashDamageInterface) {
                  enchantment.modifySmashDamagePerFallenBlock(world, level, stack, target, damageSource, mutableFloat);
               } else if (enchantment != null) {
                  throw new IllegalStateException(
                     MaceUtil.format(
                        "Encountered enchantment {} on item {} that doesn't extend EnchantmentSmashDamageInterface while calculating mace smash damage per block, despite the injected interface into superclass {} (Enchantment.class)!",
                        enchantment,
                        stack,
                        Enchantment.class
                     )
                  );
               }
            },
            stack
         );
         return mutableFloat.floatValue();
      } catch (Exception var6) {
         FaithfulMace.MOGGER
            .error(
               "Exception caught while FaithfulMace was calculating extra base damage with stack {} target {} baseValue {} enchantments {}: ",
               new Object[]{stack, target, baseSmashDamagePerFallenBlock, stack.getEnchantmentTags(), var6}
            );
         throw var6;
      }
   }

   private static void forEachEnchantment(ItemStack stack, MaceEnchantmentHelperPort.Consumer consumer) {
      forEachEnchantment(consumer, stack);
   }

   private static void forEachEnchantment(MaceEnchantmentHelperPort.Consumer consumer, ItemStack stack) {
      if (!stack.isEmpty()) {
         ListTag nbtList = stack.getEnchantmentTags();

         for (int i = 0; i < nbtList.size(); i++) {
            CompoundTag nbtCompound = nbtList.getCompound(i);
            BuiltInRegistries.ENCHANTMENT
               .getOptional(EnchantmentHelper.getEnchantmentId(nbtCompound))
               .ifPresent(enchantment -> consumer.accept(enchantment, EnchantmentHelper.getEnchantmentLevel(nbtCompound)));
         }
      }
   }

   @FunctionalInterface
   private interface Consumer {
      void accept(Enchantment var1, int var2);
   }
}
