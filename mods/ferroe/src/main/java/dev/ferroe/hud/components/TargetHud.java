package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.module.modules.render.TargetHudModule;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Soft wash target card — accent only on avatar + health fill.
 * Only while the crosshair is on the target — disappears the moment you look away.
 */
public class TargetHud extends HudComponent {
   private static final float WIDTH = 210.0F;
   private static final float HEIGHT = 62.0F;

   private final TargetHudModule module;
   private final ThemeManager themes;

   public TargetHud(TargetHudModule module, ThemeManager themes) {
      super("target_hud", 0.72F, 0.42F, module::isEnabled);
      this.module = module;
      this.themes = themes;
   }

   public float measureWidth(NVGRenderer vg) {
      return WIDTH;
   }

   public float measureHeight(NVGRenderer vg) {
      return HEIGHT;
   }

   public void render(NVGRenderer vg, float x, float y, float w, float h) {
      LivingEntity target = resolveTarget();
      if (target == null || !target.isAlive()) {
         return;
      }

      Theme theme = themes.current();
      HudWash.panel(vg, x, y, w, h);

      float ax = x + 12.0F;
      float ay = y + 12.0F;
      float as = 38.0F;
      vg.rect(ax, ay, as, as, 3.0F, Colors.withAlpha(theme.accent(), 0.55F));
      String initial = initialOf(target);
      float iw = vg.textWidth(initial, 16.0F);
      vg.text(initial, ax + (as - iw) * 0.5F, ay + as * 0.5F, 16.0F, -1);

      String name = target.getName().getString();
      if (name.length() > 18) {
         name = name.substring(0, 17) + "…";
      }
      vg.text(name, x + 62.0F, y + 20.0F, 14.0F, theme.textPrimary());

      float hp = target.getHealth() + target.getAbsorptionAmount();
      float max = Math.max(1.0F, target.getMaxHealth());
      float frac = Math.clamp(hp / max, 0.0F, 1.0F);
      float barX = x + 62.0F;
      float barY = y + 34.0F;
      float barW = w - 74.0F;
      vg.rect(barX, barY, barW, 7.0F, 3.5F, Colors.withAlpha(-16777216, 0.45F));
      vg.rect(barX, barY, Math.max(4.0F, barW * frac), 7.0F, 3.5F, theme.accent());

      String meta = "";
      if (module.showHealthText.get()) {
         meta = String.format("%.0f / %.0f", hp, max);
      }
      if (module.showDistance.get()) {
         LocalPlayer self = Minecraft.getInstance().player;
         if (self != null) {
            String dist = String.format("%.1fm", self.distanceTo(target));
            meta = meta.isEmpty() ? dist : meta + "  ·  " + dist;
         }
      }
      if (!meta.isEmpty()) {
         vg.text(meta, barX, y + 52.0F, 11.0F, theme.textMuted());
      }
   }

   /** Crosshair only — no linger / soft lock. */
   private LivingEntity resolveTarget() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer self = mc.player;
      if (self == null || mc.level == null) {
         return null;
      }
      Entity hit = mc.crosshairPickEntity;
      if (!(hit instanceof LivingEntity living) || living == self || !living.isAlive()) {
         return null;
      }
      if (module.playersOnly.get() && !(living instanceof Player)) {
         return null;
      }
      if (self.distanceTo(living) > module.range.get()) {
         return null;
      }
      return living;
   }

   private static String initialOf(LivingEntity e) {
      String n = e.getName().getString();
      if (n == null || n.isEmpty()) {
         return "?";
      }
      return n.substring(0, 1).toUpperCase();
   }
}
