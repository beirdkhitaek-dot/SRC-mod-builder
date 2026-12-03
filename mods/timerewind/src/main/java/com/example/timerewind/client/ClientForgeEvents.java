package com.example.timerewind.client;

import com.example.timerewind.ActionPacket;
import com.example.timerewind.ModNetwork;
import com.example.timerewind.TimeRewindMod;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TimeRewindMod.MODID, value = Dist.CLIENT)
public class ClientForgeEvents {
    private static boolean wasRewinding = false;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            wasRewinding = false;
            return;
        }

        while (ClientModEvents.QUICKSAVE.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ActionPacket(ActionPacket.Action.QUICKSAVE));
        }
        while (ClientModEvents.QUICKLOAD.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ActionPacket(ActionPacket.Action.QUICKLOAD));
        }

        boolean rewinding = ClientModEvents.REWIND.isDown();
        if (rewinding != wasRewinding) {
            wasRewinding = rewinding;
            ModNetwork.CHANNEL.sendToServer(new ActionPacket(
                    rewinding ? ActionPacket.Action.REWIND_START : ActionPacket.Action.REWIND_STOP));
        }
    }
}
