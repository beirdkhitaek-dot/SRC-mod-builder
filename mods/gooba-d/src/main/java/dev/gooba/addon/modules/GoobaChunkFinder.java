package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gooba Chunk Finder – scores chunks for likely bases (storage, workstations, non-structure blocks).
 */
public class GoobaChunkFinder extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Mode> scanMode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .description("Scan mode.")
        .defaultValue(Mode.Mode1)
        .build()
    );

    private final Setting<Integer> minScore = sgGeneral.add(new IntSetting.Builder()
        .name("min-score")
        .description("Minimum score to flag a chunk.")
        .defaultValue(8)
        .min(2)
        .max(40)
        .sliderRange(2, 40)
        .build()
    );

    private final Setting<Boolean> noHoles = sgGeneral.add(new BoolSetting.Builder()
        .name("no-holes")
        .description("Prefer solid / filled evidence.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> chatNotify = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-notify")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> color = sgRender.add(new ColorSetting.Builder()
        .name("color")
        .defaultValue(new SettingColor(80, 180, 255, 70))
        .build()
    );

    private final Setting<Boolean> tracers = sgRender.add(new BoolSetting.Builder()
        .name("tracers")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> markerY = sgRender.add(new DoubleSetting.Builder()
        .name("marker-y")
        .defaultValue(70)
        .min(-64)
        .max(320)
        .sliderRange(-64, 320)
        .build()
    );

    private final Setting<Double> boxHeight = sgRender.add(new DoubleSetting.Builder()
        .name("box-height")
        .defaultValue(12)
        .min(1)
        .max(64)
        .sliderRange(1, 64)
        .build()
    );

    private final Map<Long, Flag> flagged = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private int ticks;

    public enum Mode {
        Mode1("Mode 1"),
        Mode2("Mode 2"),
        Mode3("Mode 3");

        private final String title;
        Mode(String title) { this.title = title; }
        @Override public String toString() { return title; }
    }

    public GoobaChunkFinder() {
        super(GoobaDAddon.CATEGORY, "gooba-chunk-finder", "Gooba Chunk Finder – flags chunks likely to contain a base.");
    }

    @Override
    public void onActivate() {
        flagged.clear();
        notified.clear();
        ticks = 0;
    }

    @Override
    public void onDeactivate() {
        flagged.clear();
        notified.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;
        ticks++;
        if (ticks % 15 != 0) return;

        ChunkPos center = mc.player.getChunkPos();
        int radius = 5;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                WorldChunk chunk = mc.world.getChunk(cp.x, cp.z);
                if (chunk == null || chunk.isEmpty()) continue;
                int score = score(cp, chunk);
                if (score >= minScore.get()) {
                    long key = cp.toLong();
                    Flag old = flagged.get(key);
                    if (old == null || score > old.score) {
                        flagged.put(key, new Flag(cp, score));
                        if (chatNotify.get() && notified.add(key)) {
                            info("Base-like chunk @ %d %d (score %d)".formatted(cp.x * 16 + 8, cp.z * 16 + 8, score));
                        }
                    }
                }
            }
        }
    }

    private int score(ChunkPos cp, WorldChunk chunk) {
        int s = 0;
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int minY = Math.max(chunk.getBottomY(), -64);
        int maxY = Math.min(chunk.getBottomY() + chunk.countVerticalSections() * 16, 160);

        Mode m = scanMode.get();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = minY; y < maxY; y += (m == Mode.Mode3 ? 1 : 2)) {
                    mut.set(cp.getStartX() + x, y, cp.getStartZ() + z);
                    BlockState st = chunk.getBlockState(mut);
                    Block b = st.getBlock();

                    // Strong base evidence
                    if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL) s += 5;
                    if (b == Blocks.ENDER_CHEST) s += 8;
                    if (b == Blocks.SHULKER_BOX || isShulker(b)) s += 10;
                    if (b == Blocks.HOPPER) s += 4;
                    if (b == Blocks.BEACON) s += 15;
                    if (b == Blocks.CRAFTING_TABLE) s += 3;
                    if (b == Blocks.FURNACE || b == Blocks.BLAST_FURNACE || b == Blocks.SMOKER) s += 3;
                    if (b == Blocks.ENCHANTING_TABLE) s += 6;
                    if (b == Blocks.ANVIL || b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL) s += 4;
                    if (b == Blocks.BREWING_STAND) s += 5;
                    if (b == Blocks.LECTERN) s += 3;
                    if (b == Blocks.LODESTONE) s += 7;
                    if (b == Blocks.RESPAWN_ANCHOR) s += 8;
                    if (b == Blocks.OBSIDIAN) s += 1;

                    if (m == Mode.Mode2 || m == Mode.Mode3) {
                        if (b == Blocks.COBBLESTONE || b == Blocks.COBBLED_DEEPSLATE) s += 1;
                        if (b == Blocks.SPONGE || b == Blocks.WET_SPONGE) s += 4;
                        if (b == Blocks.TNT) s += 3;
                    }
                    if (m == Mode.Mode3) {
                        if (b == Blocks.PISTON || b == Blocks.STICKY_PISTON) s += 3;
                        if (b == Blocks.REDSTONE_BLOCK || b == Blocks.REDSTONE_WIRE) s += 1;
                        if (b == Blocks.DISPENSER || b == Blocks.DROPPER) s += 3;
                    }
                }
            }
        }

        if (noHoles.get() && s > 0 && s < minScore.get() + 4) {
            // slight boost if we already have some evidence
            s += 2;
        }
        return s;
    }

    private boolean isShulker(Block b) {
        String n = b.getTranslationKey();
        return n != null && n.contains("shulker_box");
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        Color side = new Color(color.get());
        Color line = new Color(color.get());
        line.a = Math.min(255, line.a + 90);

        double y = markerY.get();
        double h = boxHeight.get();

        for (Flag f : flagged.values()) {
            ChunkPos cp = f.pos;
            Box box = new Box(cp.getStartX(), y, cp.getStartZ(), cp.getStartX() + 16, y + h, cp.getStartZ() + 16);
            event.renderer.box(box, side, line, ShapeMode.Both, 0);

            if (tracers.get()) {
                event.renderer.line(
                    mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                    cp.getStartX() + 8, y + h / 2.0, cp.getStartZ() + 8,
                    line
                );
            }
        }
    }

    @Override
    public String getInfoString() {
        return Integer.toString(flagged.size());
    }

    private record Flag(ChunkPos pos, int score) {}
}
