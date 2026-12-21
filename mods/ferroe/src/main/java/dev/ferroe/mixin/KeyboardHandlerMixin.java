package dev.ferroe.mixin;

import dev.ferroe.FerroeClient;
import dev.ferroe.util.ModuleKeybindGuard;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardHandler.class})
public class KeyboardHandlerMixin {
   @Inject(
      method = {"keyPress(JILnet/minecraft/client/input/KeyEvent;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void ferroeclient$dispatchModuleKeybinds(long window, int action, KeyEvent keyEvent, CallbackInfo ci) {
      Minecraft minecraft = Minecraft.getInstance();
      if (FerroeClient.modules() != null && action == 1) {
         if (ModuleKeybindGuard.inGame(minecraft)) {
            if (FerroeClient.modules().onKeyPressed(keyEvent.key())) {
               ci.cancel();
            }

         } else if (minecraft.screen != null
               && FerroeClient.modules().clickGui != null
               && FerroeClient.modules().clickGui.getKeybind().matches(keyEvent.key())
               && ModuleKeybindGuard.canOpenClickGui(minecraft.screen)) {
            FerroeClient.modules().clickGui.setEnabled(true);
            ci.cancel();
         }
      }
   }
}
