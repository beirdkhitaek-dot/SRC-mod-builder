package dev.ferroe.util;

import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.gui.IconPickerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;

/**
 * Blocks module keybinds while menus are open or a text field has focus.
 */
public final class ModuleKeybindGuard {
   private ModuleKeybindGuard() {
   }

   /** True when gameplay module keybinds may toggle, hold, or fire custom actions. */
   public static boolean inGame(Minecraft mc) {
      if (mc == null || mc.player == null || mc.level == null || mc.screen != null) {
         return false;
      }
      return true;
   }

   /**
    * Click GUI may open from title/pause screens when the player is not typing
    * in chat, inventory, or a focused text box.
    */
   public static boolean canOpenClickGui(Screen screen) {
      if (screen instanceof ClickGuiScreen
            || screen instanceof IconPickerScreen
            || screen instanceof ChatScreen
            || screen instanceof AbstractContainerScreen
            || screen instanceof AbstractSignEditScreen
            || screen instanceof BookEditScreen) {
         return false;
      }
      GuiEventListener focused = screen.getFocused();
      if (focused instanceof EditBox edit && edit.isFocused()) {
         return false;
      }
      return true;
   }
}
