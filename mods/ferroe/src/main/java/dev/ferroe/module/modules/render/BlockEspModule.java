package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.render.BlockEspRenderer;
import dev.ferroe.settings.BlockListSetting;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.Colors;
import dev.ferroe.util.EspBlockColors;
import java.util.Objects;

public class BlockEspModule extends Module {
   public final BlockListSetting targets = (BlockListSetting)this.addSetting(new BlockListSetting("Target Block", "Pick which blocks to highlight"));
   public final ColorSetting lineColor = (ColorSetting)this.addSetting(new ColorSetting("Fallback Color", "Used only if a block has no smart color", Colors.FERROE_ACCENT));
   public final BooleanSetting tracers = (BooleanSetting)this.addSetting(new BooleanSetting("Tracers", "Draw lines from the crosshair to each block", false));
   public final ColorSetting tracerColor = (ColorSetting)this.addSetting(new ColorSetting("Default Tracer Tint", "Tracer line color / alpha", Colors.withAlpha(Colors.FERROE_ACCENT, 0.85F)));
   public final SliderSetting highlightAlpha = (SliderSetting)this.addSetting(new SliderSetting("Highlight Alpha", "Fill / border opacity", (double)180.0F, (double)0.0F, (double)255.0F, (double)5.0F));

   public BlockEspModule() {
      super("Block ESP", "Highlights chosen blocks through walls", Category.RENDER);
      this.targets.seedDefaults();
      ColorSetting var1 = this.tracerColor;
      BooleanSetting var10001 = this.tracers;
      Objects.requireNonNull(var10001);
      var1.visibleWhen(var10001::get);
   }

   @Override
   protected void onEnable() {
      BlockEspRenderer.kick(this);
   }

   public void onTick() {
      BlockEspRenderer.scan(this);
   }

   protected void onDisable() {
      BlockEspRenderer.clear();
   }

   /** Align saved storage-block colours with the shared ESP palette. */
   public void migrateLegacyColors() {
      for (BlockListSetting.Target target : this.targets.targets()) {
         if (target.block() == null) {
            continue;
         }
         int saved = target.color.get();
         int resolved = EspBlockColors.resolve(target.block(), saved);
         if (resolved != saved) {
            target.color.set(resolved);
         }
      }
   }

   /** Force every preset storage block to the current palette (palette version bump). */
   public void applyPaletteColors() {
      for (BlockListSetting.Target target : this.targets.targets()) {
         if (target.block() == null) {
            continue;
         }
         Integer canonical = EspBlockColors.forBlock(target.block());
         if (canonical != null) {
            target.color.set(canonical);
         }
      }
   }
}
