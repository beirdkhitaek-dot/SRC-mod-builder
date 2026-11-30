package com.pvpranked.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import com.pvpranked.FaithfulMace;
import com.pvpranked.MaceUtil;
import com.pvpranked.enchantments.MaceEnchantmentHelperPort;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class MaceItem extends Item {
   private static final int ATTACK_DAMAGE_MODIFIER_VALUE = 5;
   private static final float ATTACK_SPEED_MODIFIER_VALUE = -3.4F;
   public static final float MINING_SPEED_MULTIPLIER = 1.5F;
   private static final float HEAVY_SMASH_SOUND_FALL_DISTANCE_THRESHOLD = 5.0F;
   public static final float KNOCKBACK_RANGE = 3.5F;
   private static final float KNOCKBACK_POWER = 0.7F;
   private final float attackDamage = 5.0F;
   private final Multimap<Attribute, AttributeModifier> attributeModifiers;

   public MaceItem(Properties settings) {
      super(settings);
      Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
      builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", (double)this.attackDamage, Operation.ADDITION));
      builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", -3.4F, Operation.ADDITION));
      this.attributeModifiers = builder.build();
   }

   public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
      return slot == EquipmentSlot.MAINHAND ? this.attributeModifiers : super.getDefaultAttributeModifiers(slot);
   }

   public boolean canAttackBlock(BlockState state, Level world, BlockPos pos, Player miner) {
      return !miner.isCreative();
   }

   public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
      float fallDist = attacker.fallDistance;
      boolean bl6 = false;
      if (target.level() instanceof ServerLevel) {
         bl6 = this.internalPostHit(stack, target, attacker);
      }

      if (!attacker.level().isClientSide && !stack.isEmpty() && target instanceof LivingEntity && bl6) {
         this.internalPostDamageEntity(stack, target, attacker);
      }

      MaceEnchantmentHelperPort.forEachEnchantAfterPostHitMaceForWindBurst(stack, attacker, fallDist);
      return true;
   }

   private boolean internalPostHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
      if (shouldDealAdditionalDamage(attacker)) {
         ServerLevel serverWorld = (ServerLevel)attacker.level();
         attacker.setDeltaMovement(attacker.getDeltaMovement().with(Axis.Y, 0.01F));
         if (attacker instanceof ServerPlayer serverPlayerEntity) {
            serverPlayerEntity.setCurrentExplosionImpactPos(this.getCurrentExplosionImpactPos(serverPlayerEntity));
            serverPlayerEntity.setIgnoreFallDamageFromCurrentExplosion(true);
            serverPlayerEntity.connection.send(new ClientboundSetEntityMotionPacket(serverPlayerEntity));
         }

         if (target.onGround()) {
            if (attacker instanceof ServerPlayer serverPlayerEntity) {
               serverPlayerEntity.setSpawnExtraParticlesOnFall(true);
            }

            SoundEvent soundEvent = attacker.fallDistance > 5.0F
               ? FaithfulMace.ITEM_MACE_SMASH_GROUND_HEAVY_SOUND_EVENT
               : FaithfulMace.ITEM_MACE_SMASH_GROUND_SOUND_EVENT;
            serverWorld.playSound((Player)null, attacker.getX(), attacker.getY(), attacker.getZ(), soundEvent, attacker.getSoundSource(), 1.0F, 1.0F);
         } else {
            serverWorld.playSound(
               (Player)null,
               attacker.getX(),
               attacker.getY(),
               attacker.getZ(),
               FaithfulMace.ITEM_MACE_SMASH_AIR_SOUND_EVENT,
               attacker.getSoundSource(),
               1.0F,
               1.0F
            );
         }

         knockbackNearbyEntities(serverWorld, attacker, target);
      }

      return true;
   }

   private Vec3 getCurrentExplosionImpactPos(ServerPlayer player) {
      return player.ignoreFallDamageFromCurrentExplosion()
            && player.currentExplosionImpactPos() != null
            && player.currentExplosionImpactPos().y <= player.position().y
         ? player.currentExplosionImpactPos()
         : player.position();
   }

   private void internalPostDamageEntity(ItemStack stack, LivingEntity target, LivingEntity attacker) {
      MaceUtil.itemStackDamage(stack, 1, attacker, EquipmentSlot.MAINHAND);
      if (shouldDealAdditionalDamage(attacker)) {
         attacker.resetFallDistance();
      }
   }

   public float getBonusAttackDamage(Entity target, float baseAttackDamage, DamageSource damageSource) {
      if (damageSource.getDirectEntity() instanceof LivingEntity livingEntity) {
         if (!shouldDealAdditionalDamage(livingEntity)) {
            return 0.0F;
         } else {
            float f = 3.0F;
            float g = 8.0F;
            float h = livingEntity.fallDistance;
            float i;
            if (h <= 3.0F) {
               i = 4.0F * h;
            } else if (h <= 8.0F) {
               i = 12.0F + 2.0F * (h - 3.0F);
            } else {
               i = 22.0F + h - 8.0F;
            }

            return livingEntity.level() instanceof ServerLevel serverWorld
               ? i + MaceEnchantmentHelperPort.getSmashDamagePerFallenBlock(serverWorld, livingEntity.getMainHandItem(), target, damageSource, 0.0F) * h
               : i;
         }
      } else {
         return 0.0F;
      }
   }

   private static void knockbackNearbyEntities(Level world, Entity attacker, Entity attacked) {
      world.levelEvent(2013, attacked.getOnPos(), 750);
      world.getEntitiesOfClass(LivingEntity.class, attacked.getBoundingBox().inflate(3.5), getKnockbackPredicate(attacker, attacked)).forEach(entity -> {
         Vec3 vec3d = entity.position().subtract(attacked.position());
         double d = getKnockback(attacker, entity, vec3d);
         Vec3 vec3d2 = vec3d.normalize().scale(d);
         if (d > 0.0) {
            entity.push(vec3d2.x, 0.7F, vec3d2.z);
            if (entity instanceof ServerPlayer serverPlayerEntity) {
               serverPlayerEntity.connection.send(new ClientboundSetEntityMotionPacket(serverPlayerEntity));
            }
         }
      });
   }

   private static Predicate<LivingEntity> getKnockbackPredicate(Entity attacker, Entity attacked) {
      return entity -> {
         boolean var10000;
         boolean bl;
         boolean bl2;
         boolean bl3;
         label62: {
            bl = !entity.isSpectator();
            bl2 = entity != attacker && entity != attacked;
            bl3 = !attacker.isAlliedTo(entity);
            if (entity instanceof TamableAnimal tameableEntity && tameableEntity.isTame() && attacker.getUUID().equals(tameableEntity.getOwnerUUID())) {
               var10000 = true;
               break label62;
            }

            var10000 = false;
         }

         boolean bl4;
         label55: {
            bl4 = !var10000;
            if (entity instanceof ArmorStand armorStandEntity && armorStandEntity.isMarker()) {
               var10000 = false;
               break label55;
            }

            var10000 = true;
         }

         boolean bl6 = attacked.distanceToSqr(entity) <= Math.pow(3.5, 2.0);
         return bl && bl2 && bl3 && bl4 && var10000 && bl6;
      };
   }

   private static double getKnockback(Entity attacker, LivingEntity attacked, Vec3 distance) {
      return (3.5 - distance.length())
         * 0.7F
         * (double)(attacker.fallDistance > 5.0F ? 2 : 1)
         * (1.0 - attacked.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
   }

   public static boolean shouldDealAdditionalDamage(LivingEntity attacker) {
      return attacker.fallDistance > 1.5F && !attacker.isFallFlying();
   }

   @Nullable
   public DamageSource getDamageSource(LivingEntity user) {
      return shouldDealAdditionalDamage(user) ? user.damageSources().source(FaithfulMace.MACE_SMASH, user) : null;
   }
}
