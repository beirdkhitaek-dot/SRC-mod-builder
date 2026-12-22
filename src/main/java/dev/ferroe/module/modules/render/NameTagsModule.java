package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;

public class NameTagsModule extends Module {
   public final BooleanSetting players = (BooleanSetting)this.addSetting(new BooleanSetting("Players", "Tag players with their IGN", true));
   public final BooleanSetting self = (BooleanSetting)this.addSetting(new BooleanSetting("Self", "Also tag your own player (best in 3rd person)", false));
   public final BooleanSetting items = (BooleanSetting)this.addSetting(new BooleanSetting("Items", "Tag dropped items on the ground", true));
   public final BooleanSetting hidePlayerTags = (BooleanSetting)this.addSetting(new BooleanSetting("Hide Player Tags", "Remove the vanilla nametag of other players \u2014 only the module's shows", true));
   public final BooleanSetting hideOwnTag = (BooleanSetting)this.addSetting(new BooleanSetting("Hide Own Tag", "Remove your own original nametag \u2014 only the module's Self tag shows", true));
   public final BooleanSetting hideOtherTags = (BooleanSetting)this.addSetting(new BooleanSetting("Hide Other Tags", "Also remove vanilla nametags of mobs, armor stands & frames", false));
   public final BooleanSetting armor = (BooleanSetting)this.addSetting(new BooleanSetting("Armor", "Show a player's equipped armor above their tag", true));
   public final BooleanSetting heldItem = (BooleanSetting)this.addSetting(new BooleanSetting("Held Item", "Show what a player is holding above their tag", true));
   public final BooleanSetting health = (BooleanSetting)this.addSetting(new BooleanSetting("Health", "Health bar under player tags", true));
   public final BooleanSetting distance = (BooleanSetting)this.addSetting(new BooleanSetting("Distance", "Append the distance in blocks", true));
   public final BooleanSetting itemAmount = (BooleanSetting)this.addSetting(new BooleanSetting("Item Amount", "Show the stack size on item tags", true));
   /** Whole-number size: 1 = normal, 2 = double, 3 = triple. */
   public final SliderSetting scale = (SliderSetting)this.addSetting(new SliderSetting("Scale", "Tag size (1 = normal)", 1.0, 1.0, 3.0, 1.0));
   public final SliderSetting opacity = (SliderSetting)this.addSetting(new SliderSetting("Opacity", "Tag transparency", 100.0, 10.0, 100.0, 5.0, "%"));
   public final SliderSetting range = (SliderSetting)this.addSetting(new SliderSetting("Range", "Only tag within this distance", 64.0, 8.0, 256.0, 4.0, "m"));

   public NameTagsModule() {
      super("Name Tags", "HUD-styled nametags for players & items", Category.RENDER);
   }

   public float renderScale() {
      return this.scale.getFloat();
   }
}
