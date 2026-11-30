package com.pvpranked;

import com.mojang.datafixers.util.Pair;
import com.pvpranked.packet.WindChargeExplosionS2CPacket;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Explosion.BlockInteraction;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class ExplosionUtil {
   public static Explosion createExplosion(
      ServerLevel instance,
      @Nullable Entity entity,
      @Nullable DamageSource damageSource,
      @Nullable ExplosionDamageCalculator behavior,
      double x,
      double y,
      double z,
      float power,
      boolean createFire,
      ExplosionInteraction explosionSourceType,
      ParticleOptions smallParticle,
      ParticleOptions largeParticle,
      Holder<SoundEvent> soundEvent
   ) {
      BlockInteraction destructionType = switch (explosionSourceType) {
         case NONE -> BlockInteraction.KEEP;
         case BLOCK -> instance.getDestroyType(GameRules.RULE_BLOCK_EXPLOSION_DROP_DECAY);
         case MOB -> instance.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
         ? instance.getDestroyType(GameRules.RULE_MOB_EXPLOSION_DROP_DECAY)
         : BlockInteraction.KEEP;
         case TNT -> instance.getDestroyType(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY);
         default -> throw new IncompatibleClassChangeError();
      };
      Explosion explosion = new Explosion(instance, entity, damageSource, behavior, x, y, z, power, createFire, destructionType);
      explosion.explode();
      affectWorld(explosion, instance, x, y, z, smallParticle, largeParticle, soundEvent);
      return explosion;
   }

   private static void affectWorld(
      Explosion instance,
      ServerLevel world,
      double x,
      double y,
      double z,
      ParticleOptions smallParticle,
      ParticleOptions largeParticle,
      Holder<SoundEvent> soundEvent
   ) {
      if (world.isClientSide) {
         world.playLocalSound(
            x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 4.0F, (1.0F + (world.random.nextFloat() - world.random.nextFloat()) * 0.2F) * 0.7F, false
         );
      }

      boolean bl = instance.interactsWithBlocks();
      Vec3 vec3d = new Vec3(x, y, z);
      ParticleOptions particleEffect = isSmall(instance) ? smallParticle : largeParticle;

      for (ServerPlayer serverPlayerEntity : world.players()) {
         if (serverPlayerEntity.distanceToSqr(vec3d) < 4096.0) {
            Optional<Vec3> optional = Optional.ofNullable((Vec3)instance.getHitPlayers().get(serverPlayerEntity));
            sendWindChargeS2CExplosionPacket(serverPlayerEntity, vec3d, optional, particleEffect, soundEvent);
         }
      }

      if (bl) {
         ObjectArrayList<Pair<ItemStack, BlockPos>> objectArrayList = new ObjectArrayList();
         boolean bl2 = instance.getIndirectSourceEntity() instanceof Player;
         Util.shuffle((ObjectArrayList)instance.getToBlow(), world.random);

         for (BlockPos blockPos : instance.getToBlow()) {
            BlockState blockState = world.getBlockState(blockPos);
            Block block = blockState.getBlock();
            if (!blockState.isAir()) {
               BlockPos blockPos2 = blockPos.immutable();
               world.getProfiler().push("explosion_blocks");
               if (block.dropFromExplosion(instance) && world instanceof ServerLevel) {
                  ServerLevel serverWorld = world;
                  BlockEntity blockEntityx = blockState.hasBlockEntity() ? world.getBlockEntity(blockPos) : null;
                  Builder builder = new Builder(serverWorld)
                     .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(blockPos))
                     .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                     .withOptionalParameter(LootContextParams.BLOCK_ENTITY, blockEntityx)
                     .withOptionalParameter(LootContextParams.THIS_ENTITY, instance.getDirectSourceEntity());
                  if (instance.blockInteraction == BlockInteraction.DESTROY_WITH_DECAY) {
                     builder.withParameter(LootContextParams.EXPLOSION_RADIUS, instance.radius);
                  }

                  blockState.spawnAfterBreak(serverWorld, blockPos, ItemStack.EMPTY, bl2);
                  blockState.getDrops(builder).forEach(stack -> Explosion.addBlockDrops(objectArrayList, stack, blockPos2));
               }

               world.setBlock(blockPos, Blocks.AIR.defaultBlockState(), 3);
               block.wasExploded(world, blockPos, instance);
               world.getProfiler().pop();
            }
         }

         ObjectListIterator var30 = objectArrayList.iterator();

         while (var30.hasNext()) {
            Pair<ItemStack, BlockPos> pair = (Pair<ItemStack, BlockPos>)var30.next();
            Block.popResource(world, (BlockPos)pair.getSecond(), (ItemStack)pair.getFirst());
         }
      }

      if (instance.fire) {
         for (BlockPos blockPos3 : instance.getToBlow()) {
            if (instance.random.nextInt(3) == 0
               && world.getBlockState(blockPos3).isAir()
               && world.getBlockState(blockPos3.below()).isSolidRender(world, blockPos3.below())) {
               world.setBlockAndUpdate(blockPos3, BaseFireBlock.getState(world, blockPos3));
            }
         }
      }
   }

   private static boolean isSmall(Explosion instance) {
      return instance.radius < 2.0F || !shouldDestroyBlocks(instance);
   }

   private static boolean shouldDestroyBlocks(Explosion instance) {
      return instance.blockInteraction != BlockInteraction.KEEP;
   }

   private static void sendWindChargeS2CExplosionPacket(
      ServerPlayer serverPlayerEntity, Vec3 vec3d, Optional<Vec3> optional, ParticleOptions particleEffect, Holder<SoundEvent> registryEntry
   ) {
      try {
         WindChargeExplosionS2CPacket packet = new WindChargeExplosionS2CPacket(vec3d, optional, particleEffect, registryEntry);
         FriendlyByteBuf buf = PacketByteBufs.create();
         packet.write(buf);
         ServerPlayNetworking.send(serverPlayerEntity, FaithfulMace.EXPLOSION_WIND_CHARGE_S2C_PACKET_ID, buf);
      } catch (Exception var7) {
         FaithfulMace.MOGGER
            .error(
               "Exception sending WindChargeExplosionS2CPacket with parameters {} {} {} {}", new Object[]{vec3d, optional, particleEffect, registryEntry, var7}
            );
      }
   }

   public static void writeVec3d(ByteBuf buf, Vec3 vec) {
      buf.writeDouble(vec.x());
      buf.writeDouble(vec.y());
      buf.writeDouble(vec.z());
   }

   public static Vec3 readVec3d(ByteBuf buf) {
      return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
   }

   public static <T extends ParticleOptions> T readParticleParameters(FriendlyByteBuf buf, ParticleType<T> type) {
      return (T)type.getDeserializer().fromNetwork(type, buf);
   }
}
