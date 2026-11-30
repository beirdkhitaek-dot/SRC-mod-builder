package com.pvpranked.enchantments;

import com.pvpranked.ExplosionUtil;
import com.pvpranked.FaithfulMace;
import com.pvpranked.entity.WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.Enchantment.Rarity;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.Vec3;

public class WindBurstEnchantment extends MaceEnchantment {
   protected WindBurstEnchantment() {
      super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
   }

   public void onTargetDamagedCustomLocation(LivingEntity user, int level, float fallDist) {
      if (user.level() instanceof ServerLevel) {
         if (!((double)fallDist < 1.5)) {
            if (!(user instanceof LivingEntity) || !user.isFallFlying() && (!(user instanceof Player playerEntity) || !playerEntity.getAbilities().flying)) {
               boolean attributeToUser = false;
               DamageSource damageSource = null;

               float knockbackMultiplier = switch (level) {
                  case 1 -> 1.2F;
                  case 2 -> 1.75F;
                  case 3 -> 2.2F;
                  default -> 1.5F + (float)(level - 1) * 0.35F;
               };
               Vec3 pos = user.position();
               Vec3 offset = Vec3.ZERO;
               float radius = 3.5F;
               boolean createFire = false;
               ExplosionInteraction blockInteraction = ExplosionInteraction.NONE;
               ParticleOptions smallParticle = FaithfulMace.GUST_EMITTER_SMALL;
               ParticleOptions largeParticle = FaithfulMace.GUST_EMITTER_LARGE;
               Holder<SoundEvent> sound = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(FaithfulMace.ENTITY_WIND_CHARGE_WIND_BURST_SOUND_EVENT);
               Vec3 vec3d = pos.add(offset);
               ExplosionUtil.createExplosion(
                  (ServerLevel)user.level(),
                  attributeToUser ? user : null,
                  damageSource,
                  new WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior(knockbackMultiplier),
                  vec3d.x(),
                  vec3d.y(),
                  vec3d.z(),
                  radius,
                  createFire,
                  blockInteraction,
                  smallParticle,
                  largeParticle,
                  sound
               );
            }
         }
      }
   }

   public int getMinCost(int level) {
      return 1;
   }

   public int getMaxLevel() {
      return 3;
   }
}
