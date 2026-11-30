package com.pvpranked;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Teleports and creative mode reset the "no fall damage" protection. */
@Mod.EventBusSubscriber(modid = FaithfulMace.MODID)
public class CommonEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pearl(EntityTeleportEvent.EnderPearl event) {
        ((PlayerEntityMaceInterface) event.getPlayer()).faithfulmace$clear();
    }

    @SubscribeEvent
    public static void chorus(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof Player player && event.getItem().is(Items.CHORUS_FRUIT)) {
            ((PlayerEntityMaceInterface) player).faithfulmace$clear();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void gameMode(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.getNewGameMode() == GameType.CREATIVE) {
            ((PlayerEntityMaceInterface) event.getEntity()).faithfulmace$clear();
        }
    }
}
