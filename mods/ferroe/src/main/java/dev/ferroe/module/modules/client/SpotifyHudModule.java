package dev.ferroe.module.modules.client;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;

public class SpotifyHudModule extends Module {
   public final BooleanSetting controls = addSetting(new BooleanSetting("Controls", "Show prev / play / next buttons", true));

   public SpotifyHudModule() {
      super("Spotify HUD", "Now playing — open chat to move, resize, and use controls", Category.CLIENT);
   }
}
