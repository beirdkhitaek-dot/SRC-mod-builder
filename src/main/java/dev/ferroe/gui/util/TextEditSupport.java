package dev.ferroe.gui.util;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Shared Ctrl+A / C / V / X and select-all editing for ClickGUI text fields.
 */
public final class TextEditSupport {
   private TextEditSupport() {
   }

   public static boolean ctrlDown() {
      long win = Minecraft.getInstance().getWindow().handle();
      return GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SUPER) == GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SUPER) == GLFW.GLFW_PRESS;
   }

   public static String clipboard() {
      try {
         String s = Minecraft.getInstance().keyboardHandler.getClipboard();
         return s != null ? s : "";
      } catch (Throwable t) {
         return "";
      }
   }

   public static void setClipboard(String text) {
      try {
         Minecraft.getInstance().keyboardHandler.setClipboard(text != null ? text : "");
      } catch (Throwable ignored) {
      }
   }

   /**
    * Handle Ctrl+A/C/V/X, Backspace, Delete against a mutable buffer.
    * @return true if the key was handled as an edit shortcut
    */
   public static boolean handleKey(StringBuilder buffer, int maxLength, boolean[] selectAll, int keyCode) {
      boolean sel = selectAll[0];
      boolean ctrl = ctrlDown();

      if (ctrl && keyCode == GLFW.GLFW_KEY_A) {
         selectAll[0] = buffer.length() > 0;
         return true;
      }
      if (ctrl && keyCode == GLFW.GLFW_KEY_C) {
         if (buffer.length() > 0) {
            setClipboard(buffer.toString());
         }
         return true;
      }
      if (ctrl && keyCode == GLFW.GLFW_KEY_X) {
         if (buffer.length() > 0) {
            setClipboard(buffer.toString());
            buffer.setLength(0);
            selectAll[0] = false;
         }
         return true;
      }
      if (ctrl && keyCode == GLFW.GLFW_KEY_V) {
         String clip = clipboard();
         if (!clip.isEmpty()) {
            if (sel) {
               buffer.setLength(0);
            }
            for (int i = 0; i < clip.length() && buffer.length() < maxLength; ++i) {
               char c = clip.charAt(i);
               if (c >= ' ' && !Character.isISOControl(c)) {
                  buffer.append(c);
               }
            }
            selectAll[0] = false;
         }
         return true;
      }
      if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
         if (sel) {
            buffer.setLength(0);
            selectAll[0] = false;
         } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && buffer.length() > 0) {
            buffer.deleteCharAt(buffer.length() - 1);
         } else if (keyCode == GLFW.GLFW_KEY_DELETE && buffer.length() > 0) {
            buffer.deleteCharAt(0);
         }
         return true;
      }
      return false;
   }

   /** Same shortcuts for a StringSetting-backed field. Returns updated selectAll. */
   public static boolean handleKey(java.util.function.Supplier<String> get,
                                   java.util.function.Consumer<String> set,
                                   int maxLength, boolean[] selectAll, int keyCode) {
      StringBuilder buf = new StringBuilder(get.get() != null ? get.get() : "");
      boolean handled = handleKey(buf, maxLength, selectAll, keyCode);
      if (handled) {
         set.accept(buf.toString());
      }
      return handled;
   }

   public static boolean handleChar(StringBuilder buffer, int maxLength, boolean[] selectAll, int codepoint) {
      if (!Character.isValidCodePoint(codepoint) || Character.isISOControl(codepoint)) {
         return true;
      }
      if (selectAll[0]) {
         buffer.setLength(0);
         selectAll[0] = false;
      }
      if (buffer.length() >= maxLength) {
         return true;
      }
      buffer.appendCodePoint(codepoint);
      return true;
   }

   public static boolean handleChar(java.util.function.Supplier<String> get,
                                    java.util.function.Consumer<String> set,
                                    int maxLength, boolean[] selectAll, int codepoint) {
      StringBuilder buf = new StringBuilder(get.get() != null ? get.get() : "");
      handleChar(buf, maxLength, selectAll, codepoint);
      set.accept(buf.length() > maxLength ? buf.substring(0, maxLength) : buf.toString());
      return true;
   }
}
