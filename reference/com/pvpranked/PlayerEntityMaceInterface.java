package com.pvpranked;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public interface PlayerEntityMaceInterface {
   default boolean hasLandedInFluid() {
      throw getUnimplementedInterfaceError();
   }

   default void clearCurrentExplosion() {
      throw getUnimplementedInterfaceError();
   }

   default void tryClearCurrentExplosion() {
      throw getUnimplementedInterfaceError();
   }

   default Vec3 currentExplosionImpactPos() {
      throw getUnimplementedInterfaceError();
   }

   default void setCurrentExplosionImpactPos(Vec3 newVal) {
      throw getUnimplementedInterfaceError();
   }

   default Entity explodedBy() {
      throw getUnimplementedInterfaceError();
   }

   default void setExplodedBy(Entity newVal) {
      throw getUnimplementedInterfaceError();
   }

   default boolean ignoreFallDamageFromCurrentExplosion() {
      throw getUnimplementedInterfaceError();
   }

   default void setIgnoreFallDamageFromCurrentExplosion(boolean newVal) {
      throw getUnimplementedInterfaceError();
   }

   default int currentExplosionResetGraceTime() {
      throw getUnimplementedInterfaceError();
   }

   default void setCurrentExplosionResetGraceTime(int newVal) {
      throw getUnimplementedInterfaceError();
   }

   default void setSpawnExtraParticlesOnFall(boolean newVal) {
      throw getUnimplementedInterfaceError();
   }

   default boolean spawnExtraParticlesOnFall() {
      throw getUnimplementedInterfaceError();
   }

   static RuntimeException getUnimplementedInterfaceError() {
      return new UnsupportedOperationException("Default method for PlayerEntityMaceInterface from the mod FaithfulMace should never run");
   }
}
