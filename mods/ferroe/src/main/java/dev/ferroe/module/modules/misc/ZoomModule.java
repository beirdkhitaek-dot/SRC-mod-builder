package dev.ferroe.module.modules.misc;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.util.ModuleKeybindGuard;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Optical zoom. Scroll nudges the zoom amount in discrete steps (no momentum / drift).
 * While active, mouse look uses 90% of the player's sensitivity.
 */
public class ZoomModule extends Module {
   /** Fast settle for enter/exit — not Essentials-style long coasting. */
   private static final double SETTLE_RATE = 28.0;
   private static final double SCROLL_STEP = 0.55;
   /** Look sens multiplier while zooming (90% of normal). */
   public static final double LOOK_SENS_MUL = 0.90;

   public final ModeSetting activation = (ModeSetting)this.addSetting(
      new ModeSetting("Activation", "Toggle key or hold-to-zoom", "Hold", new String[]{"Toggle", "Hold"}));
   public final SliderSetting factor = (SliderSetting)this.addSetting(
      new SliderSetting("Factor", "Zoom strength scale (higher = closer)", 5.0, 1.0, 24.0, 1.0));
   public final BooleanSetting smooth = (BooleanSetting)this.addSetting(
      new BooleanSetting("Smooth", "Short ease when entering / leaving zoom", true));
   public final BooleanSetting scrollAdjust = (BooleanSetting)this.addSetting(
      new BooleanSetting("Scroll Adjust", "Scroll wheel changes zoom while active (fully stepped, no drift)", true));

   /** Desired zoom factor right now (1 = off). */
   private double target = 1.0;
   /** Displayed FOV divisor — settles quickly toward target. */
   private double current = 1.0;
   /**
    * Session scroll offset applied on top of Factor while this zoom session is active.
    * Resets when zoom ends so config Factor stays the baseline.
    */
   private double scrollOffset = 0.0;
   private boolean wasZooming;
   private long lastNanos;

   public ZoomModule() {
      super("Zoom", "Hold or toggle zoom — scroll to adjust, full control", Category.MISC);
   }

   public boolean isHoldMode() {
      return this.activation.is("Hold");
   }

   /** True while the optic should be engaged (FOV + sens). */
   public boolean isActivelyZooming() {
      if (!ModuleKeybindGuard.inGame(Minecraft.getInstance())) {
         return false;
      }
      return isEnabled();
   }

   /** Hold mode: mirror key state to module enabled (enable while held, disable on release). */
   public void syncHoldEnableState() {
      if (!isHoldMode()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      // Only sync to physical key state during gameplay — never undo ClickGUI toggles on menus.
      if (!ModuleKeybindGuard.inGame(mc)) {
         return;
      }
      boolean held = isKeybindHeld();
      if (held != isEnabled()) {
         setEnabled(held);
      }
   }

   public boolean isKeybindHeld() {
      int key = this.getKeybind().get();
      if (key < 0) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getWindow() == null) {
         return false;
      }
      long handle = mc.getWindow().handle();
      if (key >= 0 && key <= 7) {
         return GLFW.glfwGetMouseButton(handle, key) == GLFW.GLFW_PRESS;
      }
      return GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
   }

   /**
    * Discrete scroll step — updates target immediately and snaps display so there is
    * no continued zoom after the wheel stops (unlike Essentials inertia zoom).
    */
   public void onScrollFactor(double yOffset) {
      if (yOffset == 0.0 || !this.isActivelyZooming() || !(Boolean)this.scrollAdjust.get()) {
         return;
      }
      double dir = yOffset > 0.0 ? 1.0 : -1.0;
      // Prefer smaller steps when OS sends large wheel deltas.
      double steps = Math.min(3.0, Math.abs(yOffset));
      this.scrollOffset += dir * SCROLL_STEP * steps;
      double base = this.factor.get();
      double min = this.factor.getMin();
      double max = this.factor.getMax();
      // Keep session total inside Factor range.
      this.scrollOffset = Math.clamp(this.scrollOffset, min - base, max - base);
      this.syncTargetFromState();
      // Full control: land on the new zoom now — no coasting after scroll.
      this.current = this.target;
   }

   private double activeZoomAmount() {
      return Math.clamp(this.factor.get() + this.scrollOffset, this.factor.getMin(), this.factor.getMax());
   }

   private void syncTargetFromState() {
      boolean zooming = this.isActivelyZooming();
      if (zooming && !this.wasZooming) {
         // Fresh session — start from configured Factor.
         this.scrollOffset = 0.0;
      }
      if (!zooming && this.wasZooming) {
         this.scrollOffset = 0.0;
      }
      this.wasZooming = zooming;
      this.target = zooming ? this.activeZoomAmount() : 1.0;
   }

   public double currentFactor() {
      if (isHoldMode()) {
         syncHoldEnableState();
      }
      this.syncTargetFromState();
      long now = System.nanoTime();
      double dt = this.lastNanos == 0L ? 0.0 : (now - this.lastNanos) / 1.0E9;
      this.lastNanos = now;

      if (!(Boolean)this.smooth.get()) {
         this.current = this.target;
         return this.current;
      }

      // Short exponential settle — finishes almost immediately when target stops changing.
      double t = 1.0 - Math.exp(-SETTLE_RATE * Math.max(0.0, dt));
      this.current += (this.target - this.current) * t;
      if (Math.abs(this.current - this.target) < 0.002) {
         this.current = this.target;
      }
      return this.current;
   }

   /** @return sensitivity scale while zooming (1.0 when idle). */
   public double lookSensitivityScale() {
      return this.isActivelyZooming() ? LOOK_SENS_MUL : 1.0;
   }

   @Override
   protected void onDisable() {
      this.scrollOffset = 0.0;
      this.wasZooming = false;
      this.target = 1.0;
      this.current = 1.0;
   }
}
