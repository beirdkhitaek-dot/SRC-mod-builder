package com.example.timerewind;

import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-side brain: quicksave slot, rewind history and the per-tick logic. Keyed by UUID so it survives death. */
@Mod.EventBusSubscriber(modid = TimeRewindMod.MODID)
public class SnapshotManager {
    private static final int RECORD_EVERY_TICKS = 10;   // a snapshot every 0.5 s
    private static final int MAX_HISTORY = 60;          // 60 snapshots = last 30 s
    private static final int REWIND_STEP_TICKS = 2;     // while rewinding, step back every 0.1 s (5x speed)
    private static final String SAVE_KEY = "timerewind_quicksave";

    private static final Map<UUID, Snapshot> QUICKSAVES = new HashMap<>();
    private static final Map<UUID, Deque<Snapshot>> HISTORY = new HashMap<>();
    private static final Map<UUID, Snapshot> LAST_REWOUND = new HashMap<>();
    private static final Set<UUID> REWINDING = new HashSet<>();

    public static void quicksave(ServerPlayer p) {
        if (!p.isAlive()) return;
        QUICKSAVES.put(p.getUUID(), Snapshot.capture(p));
        p.displayClientMessage(Component.literal("Quicksaved"), true);
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.5f);
    }

    public static void quickload(ServerPlayer p) {
        if (!p.isAlive()) return;
        Snapshot s = QUICKSAVES.get(p.getUUID());
        if (s == null) {
            p.displayClientMessage(Component.literal("No quicksave yet. Press the quicksave key first."), true);
            return;
        }
        REWINDING.remove(p.getUUID());
        LAST_REWOUND.remove(p.getUUID());
        HISTORY.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>()).clear();
        s.apply(p);
        p.displayClientMessage(Component.literal("Quickloaded"), true);
        p.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5f, 1.2f);
    }

    public static void setRewinding(ServerPlayer p, boolean on) {
        UUID id = p.getUUID();
        if (on) {
            REWINDING.add(id);
        } else {
            REWINDING.remove(id);
            Snapshot last = LAST_REWOUND.remove(id);
            if (last != null && p.isAlive()) {
                last.apply(p); // restore inventory, effects and xp for the moment we stopped on
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;

        UUID id = p.getUUID();
        Deque<Snapshot> history = HISTORY.computeIfAbsent(id, k -> new ArrayDeque<>());

        if (REWINDING.contains(id)) {
            if (p.tickCount % REWIND_STEP_TICKS == 0) {
                Snapshot s = history.pollLast();
                if (s == null) {
                    p.displayClientMessage(Component.literal("Nothing left to rewind"), true);
                    return;
                }
                s.applyLight(p);
                LAST_REWOUND.put(id, s);
            }
        } else if (p.tickCount % RECORD_EVERY_TICKS == 0) {
            history.addLast(Snapshot.capture(p));
            while (history.size() > MAX_HISTORY) history.removeFirst();
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            REWINDING.remove(p.getUUID());
            LAST_REWOUND.remove(p.getUUID());
            if (QUICKSAVES.containsKey(p.getUUID())) {
                p.displayClientMessage(Component.literal("You died. Respawn, then press the quickload key."), false);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            UUID id = p.getUUID();
            Snapshot s = QUICKSAVES.remove(id);
            if (s != null) p.getPersistentData().put(SAVE_KEY, s.save());
            HISTORY.remove(id);
            LAST_REWOUND.remove(id);
            REWINDING.remove(id);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().contains(SAVE_KEY, Tag.TAG_COMPOUND)) {
            QUICKSAVES.put(p.getUUID(), Snapshot.load(p.getPersistentData().getCompound(SAVE_KEY)));
        }
    }
}
