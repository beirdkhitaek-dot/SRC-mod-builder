package com.pvpranked;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.message.ParameterizedMessage;

public class MaceUtil {
   public static void itemStackDamage(ItemStack itemStack, int amount, LivingEntity entity, EquipmentSlot slot) {
      if (entity.level() instanceof ServerLevel serverWorld) {
         if (!(entity instanceof ServerPlayer serverPlayerEntity)) {
            ServerPlayer var10003 = null;
            return;
         }

         itemStack.hurtAndBreak(amount, serverPlayerEntity, item -> entity.broadcastBreakEvent(slot));
      }
   }

   public static String format(String format, Object... args) {
      return new ParameterizedMessage(format, args).getFormattedMessage();
   }
}
