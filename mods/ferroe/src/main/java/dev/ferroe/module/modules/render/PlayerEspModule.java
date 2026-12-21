package dev.ferroe.module.modules.render;



import dev.ferroe.module.Category;

import dev.ferroe.module.Module;

import dev.ferroe.settings.BooleanSetting;

import dev.ferroe.settings.ColorSetting;

import dev.ferroe.util.Colors;



public class PlayerEspModule extends Module {

   public final ColorSetting color = (ColorSetting)this.addSetting(new ColorSetting("Color", "Highlight color", Colors.FERROE_ACCENT));

   public final BooleanSetting tracers = (BooleanSetting)this.addSetting(new BooleanSetting("Tracers", "Draw lines from the crosshair to each player", false));



   public PlayerEspModule() {

      super("Player ESP", "Highlights players through walls", Category.RENDER);

   }

}


