package dev.ferroe.util;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ferroe.settings.KeybindSetting;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class KeybindUtil {
   private KeybindUtil() {
   }

   public static boolean isBindDown(int bind) {
      if (bind == KeybindSetting.NONE || bind == 0) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getWindow() == null) {
         return false;
      }
      long window = mc.getWindow().handle();
      if (bind >= 0 && bind <= 7) {
         return GLFW.glfwGetMouseButton(window, bind) == GLFW.GLFW_PRESS;
      }
      return InputConstants.isKeyDown(mc.getWindow(), bind);
   }

   public static boolean isHeld(KeybindSetting key) {
      return key != null && key.isBound() && isBindDown(key.get());
   }

   /**
    * When bound, the key must be held; when unbound the module runs freely.
    * For macros that are safe to leave running (they still need a valid
    * crosshair target), so they work out of the box with no bind set.
    */
   public static boolean activationHeldOrAlways(KeybindSetting activateKey) {
      if (activateKey != null && activateKey.isBound()) {
         return isBindDown(activateKey.get());
      }
      return true;
   }

   /** When bound, key must be held; otherwise optional RMB fallback or inactive. */
   public static boolean activationHeld(KeybindSetting activateKey, boolean useKeyFallback) {
      if (activateKey != null && activateKey.isBound()) {
         return isBindDown(activateKey.get());
      }
      if (useKeyFallback) {
         Minecraft mc = Minecraft.getInstance();
         return mc != null && mc.options != null && mc.options.keyUse.isDown();
      }
      return false;
   }
}
