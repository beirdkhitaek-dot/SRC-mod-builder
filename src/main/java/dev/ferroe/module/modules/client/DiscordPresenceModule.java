package dev.ferroe.module.modules.client;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public class DiscordPresenceModule extends Module {
   private static final String DETAILS = "Playing Ferroe Client";

   private final DiscordPresence presence = new DiscordPresence();
   private long sessionStartEpochSec;

   public DiscordPresenceModule() {
      super("Discord Presence", "Rich presence via Discord desktop IPC", Category.CLIENT);
   }

   @Override
   protected void onEnable() {
      sessionStartEpochSec = System.currentTimeMillis() / 1000L;
      presence.start(DiscordPresence.DEFAULT_CLIENT_ID, this::buildActivity);
   }

   @Override
   protected void onDisable() {
      presence.stop();
   }

   @Override
   public void onTick() {
      if (isEnabled()) {
         presence.refresh(buildActivity());
      }
   }

   private DiscordPresence.ActivityPayload buildActivity() {
      return DiscordPresence.ActivityPayload.playing(DETAILS, presenceState(), sessionStartEpochSec);
   }

   private static String presenceState() {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.level == null || mc.player == null) {
         return "In Menu";
      }
      if (mc.isSingleplayer()) {
         return "Singleplayer";
      }
      ServerData server = mc.getCurrentServer();
      if (server != null && server.ip != null && !server.ip.isBlank()) {
         return server.ip;
      }
      return "Multiplayer";
   }
}
