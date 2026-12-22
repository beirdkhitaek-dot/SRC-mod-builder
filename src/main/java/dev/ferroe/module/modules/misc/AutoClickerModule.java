package dev.ferroe.module.modules.misc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ferroe.mixin.KeyMappingAccessor;
import dev.ferroe.mixin.MinecraftAccessor;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

public class AutoClickerModule extends Module {
   public final BooleanSetting inScreens = (BooleanSetting)this.addSetting(new BooleanSetting("While In Screens", "Whether to click while a screen is open.", true));
   public final BooleanSetting breakOverride = (BooleanSetting)this.addSetting(new BooleanSetting(
         "Break Override", "Stop auto left-clicks while breaking blocks — hold to mine normally", true));
   public final ModeSetting leftMode = (ModeSetting)this.addSetting(new ModeSetting("Left Click Mode", "The method of clicking for left clicks.", "Press", new String[]{"Disabled", "Hold", "Press"}));
   public final SliderSetting leftDelay = (SliderSetting)this.addSetting(new SliderSetting("Left Click Delay", "Delay between left clicks in ticks.", (double)2.0F, (double)0.0F, (double)60.0F, (double)1.0F));
   public final ModeSetting rightMode = (ModeSetting)this.addSetting(new ModeSetting("Right Click Mode", "The method of clicking for right clicks.", "Press", new String[]{"Disabled", "Hold", "Press"}));
   public final SliderSetting rightDelay = (SliderSetting)this.addSetting(new SliderSetting("Right Click Delay", "Delay between right clicks in ticks.", (double)2.0F, (double)0.0F, (double)60.0F, (double)1.0F));
   private int leftTimer;
   private int rightTimer;

   public AutoClickerModule() {
      super("Auto Clicker", "Auto-clicks only while you hold left or right mouse.", Category.MISC);
      this.leftDelay.visibleWhen(() -> this.leftMode.is("Press"));
      this.rightDelay.visibleWhen(() -> this.rightMode.is("Press"));
   }

   protected void onEnable() {
      this.leftTimer = 0;
      this.rightTimer = 0;
      this.release();
   }

   protected void onDisable() {
      this.release();
   }

   private void release() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         mc.options.keyAttack.setDown(false);
         mc.options.keyUse.setDown(false);
      }
   }

   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return;
      }
      if (!(Boolean)this.inScreens.get() && mc.screen != null) {
         this.release();
         return;
      }

      boolean leftHeld = physicalMouseDown(mc, GLFW.GLFW_MOUSE_BUTTON_LEFT);
      boolean rightHeld = physicalMouseDown(mc, GLFW.GLFW_MOUSE_BUTTON_RIGHT);

      if (this.leftMode.is("Disabled") || !leftHeld) {
         if (!leftHeld) {
            mc.options.keyAttack.setDown(false);
         }
         this.leftTimer = 0;
      } else if (this.breakOverride.get() && lookingAtBreakableBlock(mc)) {
         // Yield to vanilla mining — keep attack held, no click spam.
         mc.options.keyAttack.setDown(true);
         this.leftTimer = 0;
      } else if (this.leftMode.is("Hold")) {
         mc.options.keyAttack.setDown(true);
      } else if (this.leftMode.is("Press")) {
         ++this.leftTimer;
         if (this.leftTimer > this.leftDelay.getInt()) {
            this.leftClick(mc);
            this.leftTimer = 0;
         }
      }

      if (this.rightMode.is("Disabled") || !rightHeld) {
         if (!rightHeld) {
            mc.options.keyUse.setDown(false);
         }
         this.rightTimer = 0;
      } else if (this.rightMode.is("Hold")) {
         mc.options.keyUse.setDown(true);
      } else if (this.rightMode.is("Press")) {
         ++this.rightTimer;
         if (this.rightTimer > this.rightDelay.getInt()) {
            this.rightClick(mc);
            this.rightTimer = 0;
         }
      }
   }

   /** True when the crosshair is on a non-air block (mining target). */
   private static boolean lookingAtBreakableBlock(Minecraft mc) {
      HitResult hit = mc.hitResult;
      if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
         return false;
      }
      if (mc.level == null) {
         return false;
      }
      BlockState state = mc.level.getBlockState(blockHit.getBlockPos());
      return !state.isAir();
   }

   /** Physical button state — not KeyMapping (autoclicker may flip that). */
   private static boolean physicalMouseDown(Minecraft mc, int button) {
      long handle = mc.getWindow().handle();
      if (GLFW.glfwGetMouseButton(handle, button) == GLFW.GLFW_PRESS) {
         return true;
      }
      // Honor rebound attack/use keys that aren't the default mouse buttons.
      if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         return isBoundKeyPhysicallyDown(mc, mc.options.keyAttack);
      }
      if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
         return isBoundKeyPhysicallyDown(mc, mc.options.keyUse);
      }
      return false;
   }

   private static boolean isBoundKeyPhysicallyDown(Minecraft mc, net.minecraft.client.KeyMapping mapping) {
      InputConstants.Key key = ((KeyMappingAccessor)(Object)mapping).ferroeclient$getKey();
      if (key.getType() == InputConstants.Type.MOUSE) {
         return GLFW.glfwGetMouseButton(mc.getWindow().handle(), key.getValue()) == GLFW.GLFW_PRESS;
      }
      return InputConstants.isKeyDown(mc.getWindow(), key.getValue());
   }

   private void leftClick(Minecraft mc) {
      if (mc.missTime == 10000) {
         mc.missTime = 0;
      }

      mc.options.keyAttack.setDown(true);
      ((MinecraftAccessor)mc).FerroeClient$startAttack();
      mc.options.keyAttack.setDown(false);
   }

   private void rightClick(Minecraft mc) {
      ((MinecraftAccessor)mc).FerroeClient$startUseItem();
   }
}
