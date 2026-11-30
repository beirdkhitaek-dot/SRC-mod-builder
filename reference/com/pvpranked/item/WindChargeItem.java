package com.pvpranked.item;

import com.pvpranked.FaithfulMace;
import com.pvpranked.entity.WindChargeEntity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;

public class WindChargeItem extends Item {
   public static float POWER = 1.5F;

   public WindChargeItem(Properties settings) {
      super(settings);
   }

   public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
      ItemStack itemStack = user.getItemInHand(hand);
      user.getCooldowns().addCooldown(this, 10);
      if (!world.isClientSide) {
         WindChargeEntity windChargeEntity = WindChargeEntity.create(user, world, user.position().x(), user.getEyePosition().y(), user.position().z());
         windChargeEntity.shootFromRotation(user, user.getXRot(), user.getYRot(), 0.0F, POWER, 1.0F);
         world.addFreshEntity(windChargeEntity);
      }

      world.playSound(
         null,
         user.getX(),
         user.getY(),
         user.getZ(),
         FaithfulMace.ENTITY_WIND_CHARGE_THROW_SOUND_EVENT,
         SoundSource.NEUTRAL,
         0.5F,
         0.4F / (world.getRandom().nextFloat() * 0.4F + 0.8F)
      );
      user.awardStat(Stats.ITEM_USED.get(this));
      if (!user.getAbilities().instabuild) {
         itemStack.shrink(1);
      }

      return InteractionResultHolder.sidedSuccess(itemStack, world.isClientSide());
   }
}
