package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.client.CameraType;
import org.lwjgl.glfw.GLFW;

public class FreeLookModule extends Module {
   private static FreeLookModule instance;
   public final ModeSetting mode = (ModeSetting)this.addSetting(new ModeSetting("Mode", "Which entity the mouse rotates.", "Player", new String[]{"Player", "Camera"}));
   public final BooleanSetting throughWalls = (BooleanSetting)this.addSetting(new BooleanSetting("Through Walls", "See through walls \u2014 the third-person camera ignores wall collision.", false));
   public final BooleanSetting arrows = (BooleanSetting)this.addSetting(new BooleanSetting("Arrows Control Opposite", "Control the other entity's rotation with the arrow keys.", true));
   public final SliderSetting arrowSpeed = (SliderSetting)this.addSetting(new SliderSetting("Arrow Speed", "Rotation speed with the arrow keys.", 4.0, 0.0, 10.0, 1.0));
   private float cameraYaw;
   private float cameraPitch;
   private net.minecraft.client.CameraType prePers;

   public FreeLookModule() {
      super("Free Look", "Allows more rotation options in third person.", Category.RENDER);
      instance = this;
   }

   public static FreeLookModule get() {
      return instance;
   }

   protected void onEnable() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player == null || mc.options == null) {
         return;
      }
      this.cameraYaw = mc.player.getYRot();
      this.cameraPitch = mc.player.getXRot();
      this.prePers = mc.options.getCameraType();
      // Not optional: detaching the view is the whole module, and leaving it in
      // first person turns Free Look into plain F5.
      if (this.prePers != net.minecraft.client.CameraType.THIRD_PERSON_BACK) {
         try {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
         } catch (Throwable ignored) {
            // Perspective swap can race with pause/ClickGUI — keep FreeLook on without killing the client.
         }
      }
   }

   protected void onDisable() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (this.prePers == null || mc.options == null) {
         return;
      }
      try {
         if (mc.options.getCameraType() != this.prePers) {
            mc.options.setCameraType(this.prePers);
         }
      } catch (Throwable ignored) {
      }
   }

   public void onTick() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player != null) {
         if ((Boolean)this.arrows.get()) {
            long win = mc.getWindow().handle();
            boolean left = GLFW.glfwGetKey(win, 263) == 1;
            boolean right = GLFW.glfwGetKey(win, 262) == 1;
            boolean up = GLFW.glfwGetKey(win, 265) == 1;
            boolean down = GLFW.glfwGetKey(win, 264) == 1;
            int iterations = (int)((Double)this.arrowSpeed.get() * (double)2.0F);

            for(int i = 0; i < iterations; ++i) {
               if (this.mode.is("Player")) {
                  if (left) {
                     this.cameraYaw -= 0.5F;
                  }

                  if (right) {
                     this.cameraYaw += 0.5F;
                  }

                  if (up) {
                     this.cameraPitch -= 0.5F;
                  }

                  if (down) {
                     this.cameraPitch += 0.5F;
                  }
               } else {
                  float yaw = mc.player.getYRot();
                  float pitch = mc.player.getXRot();
                  if (left) {
                     yaw -= 0.5F;
                  }

                  if (right) {
                     yaw += 0.5F;
                  }

                  if (up) {
                     pitch -= 0.5F;
                  }

                  if (down) {
                     pitch += 0.5F;
                  }

                  mc.player.setYRot(yaw);
                  mc.player.setXRot(pitch);
               }
            }
         }

         mc.player.setXRot(net.minecraft.util.Mth.clamp(mc.player.getXRot(), -90.0F, 90.0F));
         this.cameraPitch = net.minecraft.util.Mth.clamp(this.cameraPitch, -90.0F, 90.0F);
      }
   }

   public boolean isActive() {
      return this.isEnabled() && net.minecraft.client.Minecraft.getInstance().player != null;
   }

   public boolean seeThroughWalls() {
      return this.isActive() && (Boolean)this.throughWalls.get();
   }

   public boolean cameraMode() {
      return this.isActive() && this.mode.is("Camera");
   }

   public boolean playerMode() {
      return this.isActive() && net.minecraft.client.Minecraft.getInstance().options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_BACK && this.mode.is("Player");
   }

   public void addCameraLook(double deltaX, double deltaY) {
      // MouseHandler already applies vanilla sensitivity; match Entity.turn (no extra scale).
      this.cameraYaw += (float)deltaX * 0.15F;
      this.cameraPitch = Mth.clamp(this.cameraPitch + (float)deltaY * 0.15F, -90.0F, 90.0F);
   }

   public float getCameraYaw() {
      return this.cameraYaw;
   }

   public float getCameraPitch() {
      return this.cameraPitch;
   }
}
