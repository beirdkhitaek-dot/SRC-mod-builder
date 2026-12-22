package dev.ferroe.render;

import dev.ferroe.module.modules.render.MobEspModule;
import dev.ferroe.module.modules.render.PlayerEspModule;
import dev.ferroe.util.Colors;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import org.joml.Vector3fc;

public final class EntityEspRenderer {
   private static final float TRACER_WIDTH = 1.2F;

   private EntityEspRenderer() {
   }

   public static void renderPlayers(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, PlayerEspModule module) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      net.minecraft.client.multiplayer.ClientLevel level = mc.level;
      if (level != null && mc.player != null) {
         int color = (Integer)module.color.get();
         boolean tracers = (Boolean)module.tracers.get();
         Vector3fc forward = tracers ? mc.gameRenderer.getMainCamera().forwardVector() : null;

         for(net.minecraft.client.player.AbstractClientPlayer player : level.players()) {
            if (player != mc.player && player.isAlive() && !player.isSpectator()) {
               box(bufferSource, poseStack, cam, player.getBoundingBox(), color);
               if (tracers) {
                  tracer(bufferSource, poseStack, cam, forward, player.getBoundingBox(), color);
               }
            }
         }

         EspBoxRenderer.flush(bufferSource);
      }
   }

   public static void renderMobs(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, MobEspModule module) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      net.minecraft.client.multiplayer.ClientLevel level = mc.level;
      if (level != null) {
         int hostileColor = (Integer)module.hostile.get();
         int passiveColor = (Integer)module.passive.get();
         boolean passiveToo = (Boolean)module.passiveToo.get();
         boolean tracers = (Boolean)module.tracers.get();
         Vector3fc forward = tracers ? mc.gameRenderer.getMainCamera().forwardVector() : null;

         for(net.minecraft.world.entity.Entity entity : level.entitiesForRendering()) {
            if (entity instanceof net.minecraft.world.entity.Mob && entity.isAlive()) {
               boolean hostile = entity instanceof net.minecraft.world.entity.monster.Enemy;
               if (hostile || passiveToo) {
                  int color = hostile ? hostileColor : passiveColor;
                  box(bufferSource, poseStack, cam, entity.getBoundingBox(), color);
                  if (tracers) {
                     tracer(bufferSource, poseStack, cam, forward, entity.getBoundingBox(), color);
                  }
               }
            }
         }

         EspBoxRenderer.flush(bufferSource);
      }
   }

   private static void box(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, net.minecraft.world.phys.AABB b, int color) {
      // Same solid style as Storage ESP so every highlight in the client reads
      // as one system. Colour is used as given, identical near and far.
      EspBoxRenderer.solidBounds(bufferSource, poseStack, cam,
            b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, color);
   }

   private static void tracer(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, Vector3fc forward, net.minecraft.world.phys.AABB b, int color) {
      EspBoxRenderer.tracer(bufferSource, poseStack, cam, forward, (b.minX + b.maxX) / (double)2.0F, (b.minY + b.maxY) / (double)2.0F, (b.minZ + b.maxZ) / (double)2.0F, Colors.withAlpha(color, 0.88F), 1.15F);
   }
}
