package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import com.jfant.specter.render.EspStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.BlockUpdateEvent;
import meteordevelopment.meteorclient.events.world.ChunkDataEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Shows long vertical 1x1 and 3x1 shafts, to see if someone already found a base. Ported from Specter's
 * {@code modules.HoleEsp}: chunks are scanned on a background thread as they load and when blocks change, and the boxes
 * are drawn with Meteor's 3D renderer.
 */
public class HoleEsp extends Module {
    private enum Shape {
        ONE(1, 1),
        THREE_X(3, 1),
        THREE_Z(1, 3);

        final int sizeX;
        final int sizeZ;

        Shape(int sizeX, int sizeZ) {
            this.sizeX = sizeX;
            this.sizeZ = sizeZ;
        }
    }

    private record Shaft(int x, int minY, int z, int maxY, Shape shape) {
    }

    private final SettingGroup sgGeneral = this.settings.createGroup("Detection");
    private final SettingGroup sgRender = this.settings.createGroup("Render");

    private final Setting<Integer> minDepth = this.sgGeneral.add(new IntSetting.Builder()
        .name("min-depth")
        .description("How tall an open column must be to count as a shaft.")
        .defaultValue(4)
        .range(1, 20)
        .sliderRange(1, 20)
        .onChanged(v -> this.rescanAll())
        .build()
    );

    private final Setting<Boolean> oneByOne = this.sgGeneral.add(new BoolSetting.Builder()
        .name("1x1-holes")
        .description("Show 1x1 shafts.")
        .defaultValue(true)
        .onChanged(v -> this.rescanAll())
        .build()
    );

    private final Setting<Boolean> threeByOne = this.sgGeneral.add(new BoolSetting.Builder()
        .name("3x1-holes")
        .description("Show 3x1 shafts.")
        .defaultValue(true)
        .onChanged(v -> this.rescanAll())
        .build()
    );

    private final Setting<ShapeMode> shapeMode = this.sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode")
        .description("How shafts are drawn.")
        .defaultValue(ShapeMode.Both)
        .build()
    );

    private final Setting<SettingColor> sideColor = this.sgRender.add(new ColorSetting.Builder()
        .name("side-color")
        .description("Fill of the shafts.")
        .defaultValue(new SettingColor(255, 255, 255, 45))
        .build()
    );

    private final Setting<SettingColor> lineColor = this.sgRender.add(new ColorSetting.Builder()
        .name("line-color")
        .description("Outline of the shafts.")
        .defaultValue(new SettingColor(255, 255, 255, 220))
        .build()
    );

    private final EspStyle espStyle = new EspStyle(this.sgRender);

    private final Map<Long, List<Shaft>> holes = new ConcurrentHashMap<>();
    private final Set<Long> dirty = ConcurrentHashMap.newKeySet();
    private ExecutorService worker;
    private int ticks;

    public HoleEsp() {
        super(SpecterAddon.SPECTER, "hole-esp", "Shows long vertical 1x1 and 3x1 shafts, to see if someone already found a base.");
    }

    @Override
    public void onActivate() {
        this.holes.clear();
        this.dirty.clear();
        this.worker = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "specter-hole-esp");
            thread.setDaemon(true);
            return thread;
        });
        this.rescanAll();
    }

    @Override
    public void onDeactivate() {
        if (this.worker != null) {
            this.worker.shutdownNow();
            this.worker = null;
        }
        this.holes.clear();
        this.dirty.clear();
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        this.holes.clear();
        this.dirty.clear();
    }

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        LevelChunk chunk = event.chunk();
        this.submit(chunk.getPos().x, chunk.getPos().z);
    }

    @EventHandler
    private void onBlockUpdate(BlockUpdateEvent event) {
        this.dirty.add(ChunkPos.asLong(event.pos.getX() >> 4, event.pos.getZ() >> 4));
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        this.ticks++;
        if (this.ticks % 20 == 0 && !this.dirty.isEmpty()) {
            for (Long key : List.copyOf(this.dirty)) {
                this.dirty.remove(key);
                this.submit(ChunkPos.getX(key), ChunkPos.getZ(key));
            }
        }
        if (this.ticks % 100 == 0) {
            ChunkPos here = mc.player.chunkPosition();
            int keep = mc.options.getEffectiveRenderDistance() + 2;
            this.holes.keySet().removeIf(key -> {
                int cx = ChunkPos.getX(key);
                int cz = ChunkPos.getZ(key);
                return (Math.abs(cx - here.x) > keep || Math.abs(cz - here.z) > keep) && !mc.level.getChunkSource().hasChunk(cx, cz);
            });
        }
    }

    private void rescanAll() {
        Minecraft mc = Minecraft.getInstance();
        if (!this.isActive() || mc.level == null || mc.player == null) return;
        this.holes.clear();
        ChunkPos here = mc.player.chunkPosition();
        int radius = mc.options.getEffectiveRenderDistance() + 1;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (mc.level.getChunkSource().hasChunk(here.x + dx, here.z + dz)) {
                    this.submit(here.x + dx, here.z + dz);
                }
            }
        }
    }

    private void submit(int chunkX, int chunkZ) {
        ExecutorService w = this.worker;
        if (w == null) return;
        int depth = this.minDepth.get();
        boolean one = this.oneByOne.get();
        boolean three = this.threeByOne.get();
        try {
            w.submit(() -> this.scan(chunkX, chunkZ, depth, one, three));
        } catch (RejectedExecutionException ignored) {
            // the worker was shut down while this chunk was queued
        }
    }

    private void scan(int chunkX, int chunkZ, int depth, boolean one, boolean three) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null || !world.getChunkSource().hasChunk(chunkX, chunkZ)) return;
        List<Shaft> found = new ArrayList<>();
        if (one || three) {
            int bottom = world.getMinY();
            int top = world.getMaxY();
            MutableBlockPos m = new MutableBlockPos();
            boolean[] active = activeSections(world, chunkX, chunkZ);
            for (int x = chunkX << 4; x < (chunkX << 4) + 16; x++) {
                for (int z = chunkZ << 4; z < (chunkZ << 4) + 16; z++) {
                    if (one) {
                        column(world, found, m, active, x, z, bottom, top, depth, Shape.ONE);
                    }
                    if (three) {
                        column(world, found, m, active, x, z, bottom, top, depth, Shape.THREE_X);
                        column(world, found, m, active, x, z, bottom, top, depth, Shape.THREE_Z);
                    }
                }
            }
        }
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (found.isEmpty()) {
            this.holes.remove(key);
        } else {
            this.holes.put(key, found);
        }
    }

    /**
     * Which 16-high sections of the chunk can contain a matching cell. A match needs an open cell with closed neighbours,
     * so a section that is only air or has nothing walk-through at all can never match: those are skipped without reading
     * a single block.
     */
    private static boolean[] activeSections(ClientLevel world, int chunkX, int chunkZ) {
        int count = world.getSectionsCount();
        boolean[] active = new boolean[count];
        ChunkAccess chunk = world.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        if (chunk == null) return active;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < count && i < sections.length; i++) {
            LevelChunkSection s = sections[i];
            active[i] = s != null && !s.hasOnlyAir() && s.maybeHas(HoleEsp::walkThrough);
        }
        return active;
    }

    private static boolean walkThrough(BlockState state) {
        if (state.isAir()) return true;
        try {
            return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
        } catch (RuntimeException e) {
            return true; // unsure: keep the section
        }
    }

    private static void column(ClientLevel world, List<Shaft> out, MutableBlockPos m, boolean[] active, int x, int z, int bottom, int top, int depth, Shape shape) {
        int run = 0;
        for (int y = bottom; y <= top + 1; y++) {
            if (y <= top && active[y - bottom >> 4] && matches(world, m, x, y, z, shape)) {
                run++;
            } else {
                if (run >= depth) {
                    out.add(new Shaft(x, y - run, z, y, shape));
                }
                run = 0;
            }
        }
    }

    private static boolean matches(ClientLevel w, MutableBlockPos m, int x, int y, int z, Shape shape) {
        return switch (shape) {
            case ONE -> open(w, m, x, y, z) && !open(w, m, x - 1, y, z) && !open(w, m, x + 1, y, z) && !open(w, m, x, y, z - 1) && !open(w, m, x, y, z + 1);
            case THREE_X -> open(w, m, x, y, z)
                && open(w, m, x + 1, y, z)
                && open(w, m, x + 2, y, z)
                && !open(w, m, x - 1, y, z)
                && !open(w, m, x + 3, y, z)
                && !open(w, m, x, y, z - 1)
                && !open(w, m, x, y, z + 1)
                && !open(w, m, x + 1, y, z - 1)
                && !open(w, m, x + 1, y, z + 1)
                && !open(w, m, x + 2, y, z - 1)
                && !open(w, m, x + 2, y, z + 1);
            case THREE_Z -> open(w, m, x, y, z)
                && open(w, m, x, y, z + 1)
                && open(w, m, x, y, z + 2)
                && !open(w, m, x, y, z - 1)
                && !open(w, m, x, y, z + 3)
                && !open(w, m, x - 1, y, z)
                && !open(w, m, x + 1, y, z)
                && !open(w, m, x - 1, y, z + 1)
                && !open(w, m, x + 1, y, z + 1)
                && !open(w, m, x - 1, y, z + 2)
                && !open(w, m, x + 1, y, z + 2);
        };
    }

    private static boolean open(ClientLevel world, MutableBlockPos m, int x, int y, int z) {
        m.set(x, y, z);
        return world.getBlockState(m).getCollisionShape(world, m).isEmpty();
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || this.holes.isEmpty()) return;
        SettingColor sides = this.sideColor.get();
        SettingColor lines = this.lineColor.get();
        ShapeMode mode = this.shapeMode.get();
        ChunkPos here = mc.player.chunkPosition();
        int view = mc.options.getEffectiveRenderDistance();

        for (Map.Entry<Long, List<Shaft>> entry : this.holes.entrySet()) {
            int cx = ChunkPos.getX(entry.getKey());
            int cz = ChunkPos.getZ(entry.getKey());
            if (Math.abs(cx - here.x) > view || Math.abs(cz - here.z) > view) continue;
            for (Shaft s : entry.getValue()) {
                this.espStyle.colours(sides, lines, mc.player.distanceToSqr(s.x() + 0.5, s.minY(), s.z() + 0.5));
                event.renderer.box(
                    s.x(), s.minY(), s.z(), s.x() + s.shape().sizeX, s.maxY(), s.z() + s.shape().sizeZ,
                    this.espStyle.side(), this.espStyle.line(), this.espStyle.mode(mode), 0
                );
            }
        }
    }
}
